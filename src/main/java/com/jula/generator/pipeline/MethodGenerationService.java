package com.jula.generator.pipeline;

import com.jula.generator.coverage.CoverageRunner;
import com.jula.generator.coverage.GenerationObjectiveFactory;
import com.jula.generator.coverage.TestBudgetCalculator;
import com.jula.generator.domain.CandidateAttempt;
import com.jula.generator.domain.CandidateTest;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.FocalContext;
import com.jula.generator.domain.GenerationObjective;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.LlmModels;
import com.jula.generator.domain.MethodMetric;
import com.jula.generator.domain.MethodRunReport;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.SourceClassModel;
import com.jula.generator.domain.SourceMethodModel;
import com.jula.generator.domain.TestExecutionResult;
import com.jula.generator.execution.CandidateCompiler;
import com.jula.generator.execution.CandidateTestRunner;
import com.jula.generator.generation.CandidateAssembler;
import com.jula.generator.generation.CandidateMethodExtractor;
import com.jula.generator.generation.CandidateValidator;
import com.jula.generator.generation.TestSourceWorkspace;
import com.jula.generator.llm.LanguageModelGateway;
import com.jula.generator.prompt.GenerationPromptBuilder;
import com.jula.generator.prompt.RepairPromptBuilder;
import com.jula.generator.report.RunArtifactWriter;
import com.jula.generator.source.FocalContextBuilder;
import com.jula.generator.source.ProjectSourceIndex;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.github.javaparser.StaticJavaParser;

@Service
public class MethodGenerationService {
    private final TestBudgetCalculator budgetCalculator;
    private final GenerationObjectiveFactory objectiveFactory;
    private final FocalContextBuilder focalContextBuilder;
    private final GenerationPromptBuilder promptBuilder;
    private final RepairPromptBuilder repairPromptBuilder;
    private final LanguageModelGateway llm;
    private final CandidateMethodExtractor extractor;
    private final CandidateValidator validator;
    private final CandidateAssembler assembler;
    private final TestSourceWorkspace workspace;
    private final CandidateCompiler compiler;
    private final CandidateTestRunner runner;
    private final CoverageRunner coverageRunner;
    private final RunArtifactWriter artifacts;

    public MethodGenerationService(
            TestBudgetCalculator budgetCalculator,
            GenerationObjectiveFactory objectiveFactory,
            FocalContextBuilder focalContextBuilder,
            GenerationPromptBuilder promptBuilder,
            RepairPromptBuilder repairPromptBuilder,
            LanguageModelGateway llm,
            CandidateMethodExtractor extractor,
            CandidateValidator validator,
            CandidateAssembler assembler,
            TestSourceWorkspace workspace,
            CandidateCompiler compiler,
            CandidateTestRunner runner,
            CoverageRunner coverageRunner,
            RunArtifactWriter artifacts) {
        this.budgetCalculator = budgetCalculator;
        this.objectiveFactory = objectiveFactory;
        this.focalContextBuilder = focalContextBuilder;
        this.promptBuilder = promptBuilder;
        this.repairPromptBuilder = repairPromptBuilder;
        this.llm = llm;
        this.extractor = extractor;
        this.validator = validator;
        this.assembler = assembler;
        this.workspace = workspace;
        this.compiler = compiler;
        this.runner = runner;
        this.coverageRunner = coverageRunner;
        this.artifacts = artifacts;
    }

    public Result generate(
            MavenModule module,
            GenerationRequest request,
            SourceClassModel target,
            SourceMethodModel method,
            MethodMetric metric,
            ProjectSourceIndex.Index sourceIndex,
            RunArtifactWriter.RunDirectory run,
            List<String> acceptedMethods,
            CoverageSnapshot startingCoverage,
            String finalTestClassName,
            Path finalTestPath) {
        int budget = budgetCalculator.calculate(metric, request.maxCandidatesPerMethod());
        List<GenerationObjective> objectives = new ArrayList<>(objectiveFactory.initialObjectives(method, budget));
        List<CandidateAttempt> attempts = new ArrayList<>();
        CoverageSnapshot coverage = startingCoverage;
        int attemptNumber = 0;
        int acceptedForMethod = 0;
        int coverageGapSequence = 0;

        while (attemptNumber < budget) {
            GenerationObjective objective;
            if (attemptNumber < objectives.size()) {
                objective = objectives.get(attemptNumber);
            } else {
                objective = objectiveFactory.coverageGap(method, coverage, ++coverageGapSequence);
                if (objective.targetLines().isEmpty()) break;
            }
            attemptNumber++;
            FocalContext context = focalContextBuilder.build(target, method, sourceIndex, metric,
                    coverage, String.join("\n\n", acceptedMethods));
            AttemptResult result = attempt(module, request, target, sourceIndex, context, objective,
                    run, attemptNumber, acceptedMethods, coverage, finalTestClassName, finalTestPath);
            attempts.add(result.attempt());
            if (result.acceptedMethod() != null) {
                acceptedMethods.add(result.acceptedMethod());
                acceptedForMethod++;
                coverage = result.coverage();
            }
            if (request.coverageEnabled() && coverage.linePercentage() >= request.coverageTarget()) break;
        }
        return new Result(new MethodRunReport(method.id(), metric, budget, attemptNumber,
                acceptedForMethod, attempts), coverage);
    }

    private AttemptResult attempt(
            MavenModule module,
            GenerationRequest request,
            SourceClassModel target,
            ProjectSourceIndex.Index sourceIndex,
            FocalContext context,
            GenerationObjective objective,
            RunArtifactWriter.RunDirectory run,
            int attemptNumber,
            List<String> acceptedMethods,
            CoverageSnapshot coverageBefore,
            String finalTestClassName,
            Path finalTestPath) {
        String safeId = safe(context.focalMethod().name() + "-" + objective.id() + "-" + attemptNumber);
        LlmModels.Request prompt = promptBuilder.build(context, objective);
        artifacts.writeJson(run.root().resolve("prompts/" + safeId + ".json"), prompt);
        LlmModels.Response response = llm.generate(prompt);
        artifacts.writeJson(run.root().resolve("llm/" + safeId + ".json"), response.raw());
        artifacts.writeText(run.root().resolve("llm/" + safeId + ".txt"), response.content());

        CandidateMethodExtractor.ExtractedMethod extracted;
        try {
            extracted = extractor.extract(response.content());
        } catch (RuntimeException ex) {
            CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                    attemptNumber, CandidateAttempt.CandidateStatus.INVALID_RESPONSE, "", null,
                    List.of(ex.getMessage()), List.of(), null, coverageBefore, coverageBefore,
                    response.usage(), ex.getMessage());
            return new AttemptResult(attempt, null, coverageBefore);
        }
        List<String> violations = new ArrayList<>(validator.validate(extracted.source(), target, sourceIndex));
        if (acceptedMethods.stream().map(this::methodName).anyMatch(extracted.methodName()::equals)) {
            violations.add("Duplicate generated test method name: " + extracted.methodName());
        }
        if (!violations.isEmpty()) {
            CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                    attemptNumber, CandidateAttempt.CandidateStatus.VALIDATION_REJECTED,
                    extracted.methodName(), null, violations, List.of(), null,
                    coverageBefore, coverageBefore, response.usage(), "Candidate rejected before compilation");
            return new AttemptResult(attempt, null, coverageBefore);
        }

        String candidateClassName = target.className() + "JulaCandidateTest";
        Path candidatePath = workspace.testPath(module, target, candidateClassName);
        CandidateTest candidate = candidate(target, objective, extracted, candidateClassName,
                attemptNumber, 0, candidatePath);
        LlmModels.TokenUsage totalUsage = response.usage();
        int repair = 0;

        while (true) {
            workspace.write(candidatePath, candidate.assembledSource());
            artifacts.writeText(run.root().resolve("candidates/" + safeId + "-r" + repair + ".java"),
                    candidate.assembledSource());
            CandidateCompiler.CompilationResult compilation = compiler.compile(module, request);
            artifacts.writeText(run.root().resolve("compile/" + safeId + "-r" + repair + ".log"),
                    compilation.process().combinedOutput());
            if (!compilation.succeeded()) {
                if (repair >= request.maxRepairs()) {
                    workspace.delete(candidatePath);
                    CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                            attemptNumber, CandidateAttempt.CandidateStatus.COMPILE_FAILED,
                            candidate.methodName(), candidatePath, List.of(), compilation.errors(), null,
                            coverageBefore, coverageBefore, totalUsage, "Compile repairs exhausted");
                    return new AttemptResult(attempt, null, coverageBefore);
                }
                LlmModels.Response repaired = llm.generate(repairPromptBuilder.compileRepair(
                        context, objective, candidate, compilation.errors()));
                totalUsage = add(totalUsage, repaired.usage());
                CandidateMethodExtractor.ExtractedMethod repairedMethod = extractor.extract(repaired.content());
                List<String> repairViolations = validator.validate(repairedMethod.source(), target, sourceIndex);
                if (!repairViolations.isEmpty()) {
                    workspace.delete(candidatePath);
                    CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                            attemptNumber, CandidateAttempt.CandidateStatus.VALIDATION_REJECTED,
                            repairedMethod.methodName(), candidatePath, repairViolations, compilation.errors(), null,
                            coverageBefore, coverageBefore, totalUsage, "Compile repair violated JULA gates");
                    return new AttemptResult(attempt, null, coverageBefore);
                }
                repair++;
                candidate = candidate(target, objective, repairedMethod, candidateClassName,
                        attemptNumber, repair, candidatePath);
                continue;
            }

            String candidateFqcn = target.packageName().isBlank() ? candidateClassName
                    : target.packageName() + "." + candidateClassName;
            TestExecutionResult execution = runner.run(module, request, candidateFqcn, candidate.methodName());
            artifacts.writeText(run.root().resolve("runtime/" + safeId + "-r" + repair + ".log"),
                    execution.stdout() + "\n" + execution.stderr() + "\n" + execution.failureMessages());
            if (!execution.exactlyOnePassingTest()) {
                if (repair >= request.maxRepairs()) {
                    workspace.delete(candidatePath);
                    CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                            attemptNumber, CandidateAttempt.CandidateStatus.RUNTIME_FAILED,
                            candidate.methodName(), candidatePath, List.of(), List.of(), execution,
                            coverageBefore, coverageBefore, totalUsage, "Runtime repairs exhausted");
                    return new AttemptResult(attempt, null, coverageBefore);
                }
                LlmModels.Response repaired = llm.generate(repairPromptBuilder.runtimeRepair(
                        context, objective, candidate, execution.failureMessages()));
                totalUsage = add(totalUsage, repaired.usage());
                CandidateMethodExtractor.ExtractedMethod repairedMethod = extractor.extract(repaired.content());
                List<String> repairViolations = validator.validate(repairedMethod.source(), target, sourceIndex);
                if (!repairViolations.isEmpty()) {
                    workspace.delete(candidatePath);
                    CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                            attemptNumber, CandidateAttempt.CandidateStatus.VALIDATION_REJECTED,
                            repairedMethod.methodName(), candidatePath, repairViolations, List.of(), execution,
                            coverageBefore, coverageBefore, totalUsage, "Runtime repair violated JULA gates");
                    return new AttemptResult(attempt, null, coverageBefore);
                }
                repair++;
                candidate = candidate(target, objective, repairedMethod, candidateClassName,
                        attemptNumber, repair, candidatePath);
                continue;
            }

            List<String> tentative = new ArrayList<>(acceptedMethods);
            tentative.add(candidate.methodSource());
            String finalSource = assembler.assemble(target, finalTestClassName, tentative);
            workspace.write(finalTestPath, finalSource);
            CoverageSnapshot coverageAfter = request.coverageEnabled()
                    ? coverageRunner.measure(module, request, testFqcn(target, finalTestClassName), target.fqcn())
                    : coverageBefore;
            if (request.coverageEnabled() && !coverageAfter.improvesOn(coverageBefore)) {
                restoreFinal(target, acceptedMethods, finalTestClassName, finalTestPath);
                workspace.delete(candidatePath);
                CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                        attemptNumber, CandidateAttempt.CandidateStatus.COVERAGE_NEUTRAL,
                        candidate.methodName(), candidatePath, List.of(), List.of(), execution,
                        coverageBefore, coverageAfter, totalUsage,
                        "Passing candidate did not improve target instruction/branch/complexity coverage");
                return new AttemptResult(attempt, null, coverageBefore);
            }
            workspace.delete(candidatePath);
            CandidateAttempt attempt = new CandidateAttempt(context.focalMethod().id(), objective.id(),
                    attemptNumber, CandidateAttempt.CandidateStatus.ACCEPTED,
                    candidate.methodName(), finalTestPath, List.of(), List.of(), execution,
                    coverageBefore, coverageAfter, totalUsage, "Accepted: compile-pass, runtime-pass, smell-pass"
                    + (request.coverageEnabled() ? ", coverage-improving" : ""));
            return new AttemptResult(attempt, candidate.methodSource(), coverageAfter);
        }
    }

    private CandidateTest candidate(SourceClassModel target, GenerationObjective objective,
                                    CandidateMethodExtractor.ExtractedMethod method,
                                    String className, int attempt, int repair, Path path) {
        String assembled = assembler.assemble(target, className, List.of(method.source()));
        return new CandidateTest(objective.id(), method.methodName(), method.source(), className,
                assembled, attempt, repair);
    }

    private void restoreFinal(SourceClassModel target, List<String> acceptedMethods,
                              String finalTestClassName, Path finalTestPath) {
        if (acceptedMethods.isEmpty()) {
            workspace.delete(finalTestPath);
        } else {
            workspace.write(finalTestPath, assembler.assemble(target, finalTestClassName, acceptedMethods));
        }
    }

    private String testFqcn(SourceClassModel target, String className) {
        return target.packageName().isBlank() ? className : target.packageName() + "." + className;
    }

    private LlmModels.TokenUsage add(LlmModels.TokenUsage a, LlmModels.TokenUsage b) {
        return new LlmModels.TokenUsage(a.promptTokens() + b.promptTokens(),
                a.completionTokens() + b.completionTokens(), a.totalTokens() + b.totalTokens());
    }

    private String safe(String value) {
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private String methodName(String methodSource) {
        try {
            return StaticJavaParser.parseMethodDeclaration(methodSource).getNameAsString();
        } catch (RuntimeException ex) {
            return "";
        }
    }

    public record Result(MethodRunReport report, CoverageSnapshot coverage) {}
    private record AttemptResult(CandidateAttempt attempt, String acceptedMethod, CoverageSnapshot coverage) {}
}
