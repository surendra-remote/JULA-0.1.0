package com.jula.generator.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.RunReport;
import com.jula.generator.pipeline.GenerationPipeline;
import org.springframework.stereotype.Component;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

@Component
@Command(name = "generate", mixinStandardHelpOptions = true,
        description = "Generate passing, coverage-improving JUnit 5 tests for one Java class")
public class GenerateCommand implements Callable<Integer> {
    private final GenerationPipeline pipeline;
    private final JulaProperties properties;
    private final ObjectMapper objectMapper;

    @Option(names = "--repo-path", required = true, description = "Maven repository root")
    Path repositoryPath;

    @Option(names = "--target", required = true,
            description = "Target Java source path, absolute or relative to repository root")
    Path targetSource;

    @Option(names = "--module", description = "Optional Maven artifactId/folder name")
    String module;

    @Option(names = "--method", description = "Optional public method name or method id")
    String method;

    @Option(names = "--coverage-target", defaultValue = "-1",
            description = "Requested target-class line coverage percentage")
    double coverageTarget;

    @Option(names = "--max-candidates-per-method", defaultValue = "0",
            description = "Override JaCoCo-based candidate budget cap")
    int maxCandidatesPerMethod;

    @Option(names = "--max-repairs", defaultValue = "-1",
            description = "Compile/runtime repair attempts per candidate")
    int maxRepairs;

    @Option(names = "--report-dir", defaultValue = ".jula/runs",
            description = "Run artifact directory, relative to repository root unless absolute")
    Path reportDirectory;

    @Option(names = "--settings", description = "Maven settings.xml")
    Path mavenSettings;

    @Option(names = "--local-repo", description = "Maven local repository")
    Path localRepository;

    @Option(names = "--mvn-arg", description = "Additional Maven argument; repeat as required")
    List<String> extraMavenArguments = new ArrayList<>();

    @Option(names = "--dry-run", description = "Compile, parse and inspect without LLM generation")
    boolean dryRun;

    @Option(names = "--no-coverage", description = "Disable candidate coverage-contribution gating")
    boolean noCoverage;

    @Option(names = "--preserve-jula-test",
            description = "Fail rather than replace an existing *JulaTest.java")
    boolean preserveJulaTest;

    public GenerateCommand(GenerationPipeline pipeline, JulaProperties properties, ObjectMapper objectMapper) {
        this.pipeline = pipeline;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public Integer call() throws Exception {
        Path repo = repositoryPath.toAbsolutePath().normalize();
        Path reports = reportDirectory.isAbsolute() ? reportDirectory : repo.resolve(reportDirectory).normalize();
        GenerationRequest request = new GenerationRequest(
                repo,
                targetSource,
                module,
                method,
                coverageTarget < 0 ? properties.generation().defaultCoverageTarget() : coverageTarget,
                maxCandidatesPerMethod,
                maxRepairs < 0 ? properties.generation().maxRepairs() : maxRepairs,
                reports,
                mavenSettings,
                localRepository,
                extraMavenArguments == null ? List.of() : extraMavenArguments,
                dryRun,
                !noCoverage,
                !preserveJulaTest);
        RunReport report = pipeline.run(request);
        System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        return switch (report.status()) {
            case "SUCCESS", "DRY_RUN" -> 0;
            case "TARGET_NOT_REACHED" -> 4;
            case "GENERATION_FAILED" -> 5;
            case "FINAL_SUITE_FAILED" -> 6;
            default -> 1;
        };
    }
}
