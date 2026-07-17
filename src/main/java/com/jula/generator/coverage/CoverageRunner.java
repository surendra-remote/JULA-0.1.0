package com.jula.generator.coverage;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import com.jula.generator.process.ProcessExecutor;
import com.jula.generator.process.ProcessResult;
import com.jula.generator.repository.MavenCommandFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Component
public class CoverageRunner {
    private final ProcessExecutor processExecutor;
    private final MavenCommandFactory commandFactory;
    private final JulaProperties properties;
    private final JacocoXmlParser parser;

    public CoverageRunner(ProcessExecutor processExecutor, MavenCommandFactory commandFactory,
                          JulaProperties properties, JacocoXmlParser parser) {
        this.processExecutor = processExecutor;
        this.commandFactory = commandFactory;
        this.properties = properties;
        this.parser = parser;
    }

    public CoverageSnapshot measure(MavenModule module, GenerationRequest request,
                                    String testFqcn, String targetFqcn) {
        cleanupOldCoverage(module.moduleRoot().resolve("target"));
        List<String> command = new ArrayList<>(commandFactory.baseCommand(module, request));
        command.add("-Dtest=" + testFqcn);
        command.add("-DfailIfNoTests=false");
        command.add("org.jacoco:jacoco-maven-plugin:" + properties.generation().jacocoVersion() + ":prepare-agent");
        command.add("test");
        command.add("org.jacoco:jacoco-maven-plugin:" + properties.generation().jacocoVersion() + ":report");
        ProcessResult result = processExecutor.execute(command, module.repositoryRoot(), properties.maven().timeout());
        if (!result.succeeded()) {
            throw new PipelineException(FailureCode.COVERAGE_EXECUTION_FAILED, PipelineStage.COVERAGE,
                    "JaCoCo coverage execution failed", null,
                    Map.of("output", tail(result.combinedOutput(), 12000)));
        }
        Path xml = findReport(module.moduleRoot().resolve("target"));
        return parser.parse(xml, targetFqcn);
    }

    private Path findReport(Path target) {
        List<Path> candidates = List.of(
                target.resolve("site/jacoco/jacoco.xml"),
                target.resolve("site/jacoco-aggregate/jacoco.xml"));
        for (Path candidate : candidates) if (Files.isRegularFile(candidate)) return candidate;
        try (Stream<Path> stream = Files.walk(target)) {
            return stream.filter(path -> path.getFileName().toString().equals("jacoco.xml"))
                    .max(Comparator.comparingLong(path -> path.toFile().lastModified()))
                    .orElseThrow(() -> new PipelineException(FailureCode.COVERAGE_REPORT_MISSING,
                            PipelineStage.COVERAGE, "No jacoco.xml found under " + target));
        } catch (PipelineException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.COVERAGE_REPORT_MISSING, PipelineStage.COVERAGE,
                    "Unable to locate JaCoCo XML", ex);
        }
    }

    private void cleanupOldCoverage(Path target) {
        try {
            Files.deleteIfExists(target.resolve("jacoco.exec"));
            Files.deleteIfExists(target.resolve("site/jacoco/jacoco.xml"));
        } catch (Exception ignored) {
            // Stale-file cleanup is best effort; report timestamp selection remains deterministic.
        }
    }

    private String tail(String value, int max) {
        if (value == null || value.length() <= max) return value == null ? "" : value;
        return value.substring(value.length() - max);
    }
}
