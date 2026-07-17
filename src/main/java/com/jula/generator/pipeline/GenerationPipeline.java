package com.jula.generator.pipeline;

import com.jula.generator.coverage.JacocoBytecodeAnalyzer;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MethodMetric;
import com.jula.generator.domain.MethodRunReport;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.RunReport;
import com.jula.generator.domain.SourceClassModel;
import com.jula.generator.domain.SourceMethodModel;
import com.jula.generator.domain.TestExecutionResult;
import com.jula.generator.execution.CandidateTestRunner;
import com.jula.generator.generation.TestSourceWorkspace;
import com.jula.generator.report.RunArtifactWriter;
import com.jula.generator.repository.ClasspathResolver;
import com.jula.generator.repository.CompileGate;
import com.jula.generator.repository.MavenProjectDiscoverer;
import com.jula.generator.source.JavaSourceAnalyzer;
import com.jula.generator.source.ProjectSourceIndex;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class GenerationPipeline {
    private final MavenProjectDiscoverer projectDiscoverer;
    private final CompileGate compileGate;
    private final ClasspathResolver classpathResolver;
    private final JavaSourceAnalyzer sourceAnalyzer;
    private final ProjectSourceIndex projectSourceIndex;
    private final JacocoBytecodeAnalyzer bytecodeAnalyzer;
    private final MethodGenerationService methodGenerationService;
    private final TestSourceWorkspace workspace;
    private final CandidateTestRunner testRunner;
    private final RunArtifactWriter artifacts;

    public GenerationPipeline(MavenProjectDiscoverer projectDiscoverer,
                              CompileGate compileGate,
                              ClasspathResolver classpathResolver,
                              JavaSourceAnalyzer sourceAnalyzer,
                              ProjectSourceIndex projectSourceIndex,
                              JacocoBytecodeAnalyzer bytecodeAnalyzer,
                              MethodGenerationService methodGenerationService,
                              TestSourceWorkspace workspace,
                              CandidateTestRunner testRunner,
                              RunArtifactWriter artifacts) {
        this.projectDiscoverer = projectDiscoverer;
        this.compileGate = compileGate;
        this.classpathResolver = classpathResolver;
        this.sourceAnalyzer = sourceAnalyzer;
        this.projectSourceIndex = projectSourceIndex;
        this.bytecodeAnalyzer = bytecodeAnalyzer;
        this.methodGenerationService = methodGenerationService;
        this.workspace = workspace;
        this.testRunner = testRunner;
        this.artifacts = artifacts;
    }

    public RunReport run(GenerationRequest request) {
        Instant started = Instant.now();
        RunArtifactWriter.RunDirectory run = artifacts.create(request.reportDirectory());
        List<RunReport.FailureRecord> failures = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        try {
            MavenModule module = projectDiscoverer.discover(request.repositoryPath(), request.targetSource(), request.module());
            compileGate.verify(module, request);
            List<Path> classpath = classpathResolver.resolve(module, request, run.root());
            artifacts.writeJson(run.root().resolve("context/classpath.json"), classpath);

            Path targetPath = request.targetSource().isAbsolute() ? request.targetSource()
                    : request.repositoryPath().resolve(request.targetSource()).normalize();
            SourceClassModel target = sourceAnalyzer.analyze(targetPath);
            artifacts.writeJson(run.root().resolve("source/target-model.json"), target);
            Path classFile = module.mainClassesDirectory().resolve(target.fqcn().replace('.', '/') + ".class");
            List<MethodMetric> metrics = bytecodeAnalyzer.analyze(classFile);
            artifacts.writeJson(run.root().resolve("coverage/bytecode-inventory.json"), metrics);

            ProjectSourceIndex.Index sourceIndex = projectSourceIndex.build(module);
            List<SourceMethodModel> methods = selectMethods(target, request.methodFilter());
            Map<String, MethodMetric> metricByMethod = mapMetrics(methods, metrics);
            String finalTestClassName = target.className() + "JulaTest";
            Path finalTestPath = workspace.testPath(module, target, finalTestClassName);
            if (Files.exists(finalTestPath) && !request.overwrite()) {
                throw new PipelineException(FailureCode.INVALID_CONFIGURATION,
                        com.jula.generator.domain.PipelineStage.INITIALIZATION,
                        "JULA test already exists and overwrite is disabled: " + finalTestPath);
            }
            workspace.delete(finalTestPath);

            if (request.dryRun()) {
                notes.add("Dry run: repository compiled and source/bytecode inventory completed");
                List<MethodRunReport> dryMethods = methods.stream().map(method ->
                        new MethodRunReport(method.id(), metricByMethod.get(method.id()), 0, 0, 0, List.of())).toList();
                RunReport report = new RunReport(run.id(), started, Instant.now(), "DRY_RUN",
                        request.repositoryPath(), targetPath, target.fqcn(), module.artifactId(), null,
                        CoverageSnapshot.empty(target.fqcn()), 0, 0, 0, dryMethods, notes, failures);
                artifacts.writeReport(run, report);
                return report;
            }

            List<String> acceptedMethods = new ArrayList<>();
            List<MethodRunReport> methodReports = new ArrayList<>();
            CoverageSnapshot coverage = CoverageSnapshot.empty(target.fqcn());
            for (SourceMethodModel method : methods) {
                MethodMetric metric = metricByMethod.get(method.id());
                MethodGenerationService.Result result = methodGenerationService.generate(
                        module, request, target, method, metric, sourceIndex, run,
                        acceptedMethods, coverage, finalTestClassName, finalTestPath);
                methodReports.add(result.report());
                coverage = result.coverage();
                if (request.coverageEnabled() && coverage.linePercentage() >= request.coverageTarget()) break;
            }

            int totalCandidates = methodReports.stream().mapToInt(MethodRunReport::candidatesAttempted).sum();
            int totalTokens = methodReports.stream().flatMap(report -> report.attempts().stream())
                    .mapToInt(attempt -> attempt.tokenUsage().totalTokens()).sum();
            String finalFqcn = target.packageName().isBlank() ? finalTestClassName
                    : target.packageName() + "." + finalTestClassName;
            String status;
            if (acceptedMethods.isEmpty()) {
                status = "GENERATION_FAILED";
                notes.add("No candidate passed validation, compilation, runtime, and coverage gates");
            } else {
                TestExecutionResult finalExecution = testRunner.runSuite(module, request, finalFqcn);
                artifacts.writeText(run.root().resolve("runtime/final-suite.log"),
                        finalExecution.stdout() + "\n" + finalExecution.stderr() + "\n" + finalExecution.failureMessages());
                if (finalExecution.failures() != 0 || finalExecution.errors() != 0 || finalExecution.skipped() != 0
                        || finalExecution.tests() != acceptedMethods.size()) {
                    status = "FINAL_SUITE_FAILED";
                    failures.add(new RunReport.FailureRecord(FailureCode.FINAL_SUITE_FAILED,
                            com.jula.generator.domain.PipelineStage.FINALIZATION, "", "",
                            "Final suite result: tests=" + finalExecution.tests() + ", failures="
                                    + finalExecution.failures() + ", errors=" + finalExecution.errors()
                                    + ", skipped=" + finalExecution.skipped()));
                } else if (!request.coverageEnabled() || coverage.linePercentage() >= request.coverageTarget()) {
                    status = "SUCCESS";
                } else {
                    status = "TARGET_NOT_REACHED";
                    notes.add("Generated tests are clean and passing, but requested line coverage target was not reached");
                }
            }
            RunReport report = new RunReport(run.id(), started, Instant.now(), status,
                    request.repositoryPath(), targetPath, target.fqcn(), module.artifactId(),
                    acceptedMethods.isEmpty() ? null : finalTestPath,
                    coverage, acceptedMethods.size(), totalCandidates, totalTokens,
                    methodReports, notes, failures);
            artifacts.writeReport(run, report);
            return report;
        } catch (PipelineException ex) {
            failures.add(new RunReport.FailureRecord(ex.code(), ex.stage(), "", "", ex.getMessage()));
            RunReport report = new RunReport(run.id(), started, Instant.now(), "FAILED",
                    request.repositoryPath(), request.targetSource(), "", request.module(), null,
                    CoverageSnapshot.empty(""), 0, 0, 0, List.of(), notes, failures);
            artifacts.writeReport(run, report);
            return report;
        } catch (Exception ex) {
            failures.add(new RunReport.FailureRecord(FailureCode.INTERNAL_ERROR,
                    com.jula.generator.domain.PipelineStage.FINALIZATION, "", "", ex.toString()));
            RunReport report = new RunReport(run.id(), started, Instant.now(), "FAILED",
                    request.repositoryPath(), request.targetSource(), "", request.module(), null,
                    CoverageSnapshot.empty(""), 0, 0, 0, List.of(), notes, failures);
            artifacts.writeReport(run, report);
            return report;
        }
    }

    private List<SourceMethodModel> selectMethods(SourceClassModel target, String methodFilter) {
        List<SourceMethodModel> methods = target.publicInstanceMethods();
        if (methodFilter != null && !methodFilter.isBlank()) {
            methods = methods.stream().filter(method -> method.name().equals(methodFilter)
                    || method.id().equals(methodFilter)).toList();
        }
        if (methods.isEmpty()) {
            throw new PipelineException(FailureCode.SOURCE_PARSE_FAILED,
                    com.jula.generator.domain.PipelineStage.SOURCE_ANALYSIS,
                    "No public instance method matched target selection");
        }
        return methods;
    }

    private Map<String, MethodMetric> mapMetrics(List<SourceMethodModel> methods, List<MethodMetric> metrics) {
        Map<String, MethodMetric> result = new HashMap<>();
        for (SourceMethodModel method : methods) {
            Optional<MethodMetric> match = metrics.stream()
                    .filter(metric -> metric.methodName().equals(method.name()))
                    .filter(metric -> overlaps(method.beginLine(), method.endLine(), metric.firstLine(), metric.lastLine()))
                    .max(Comparator.comparingInt(MethodMetric::instructions));
            MethodMetric metric = match.orElseGet(() -> new MethodMetric(method.name(), "",
                    method.beginLine(), method.endLine(),
                    Math.max(1, method.source().length() / 8),
                    method.branchObjectives().size(),
                    Math.max(1, method.branchObjectives().size() / 2 + 1),
                    Math.max(1, method.endLine() - method.beginLine() + 1), 1));
            result.put(method.id(), metric);
        }
        return result;
    }

    private boolean overlaps(int aStart, int aEnd, int bStart, int bEnd) {
        return bStart < 0 || aStart < 0 || (aStart <= bEnd && bStart <= aEnd);
    }
}
