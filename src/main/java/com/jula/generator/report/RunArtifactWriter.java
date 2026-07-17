package com.jula.generator.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import com.jula.generator.domain.RunReport;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class RunArtifactWriter {
    private static final DateTimeFormatter ID_FORMAT = DateTimeFormatter
            .ofPattern("yyyyMMdd'T'HHmmss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final ObjectMapper mapper;

    public RunArtifactWriter(ObjectMapper objectMapper) {
        this.mapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
    }

    public RunDirectory create(Path configuredRoot) {
        String id = "jula-0.1.0-" + ID_FORMAT.format(Instant.now());
        Path root = configuredRoot.resolve(id).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
            for (String child : new String[]{"source", "context", "prompts", "llm", "candidates",
                    "compile", "runtime", "coverage", "reports"}) {
                Files.createDirectories(root.resolve(child));
            }
            return new RunDirectory(id, root);
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.IO_FAILED, PipelineStage.INITIALIZATION,
                    "Unable to create JULA run directory " + root, ex);
        }
    }

    public void writeJson(Path path, Object value) {
        try {
            Files.createDirectories(path.getParent());
            mapper.writeValue(path.toFile(), value);
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.IO_FAILED, PipelineStage.REPORTING,
                    "Unable to write JSON artifact " + path, ex);
        }
    }

    public void writeText(Path path, String value) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, value == null ? "" : value);
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.IO_FAILED, PipelineStage.REPORTING,
                    "Unable to write text artifact " + path, ex);
        }
    }

    public void writeReport(RunDirectory run, RunReport report) {
        writeJson(run.root().resolve("reports/run-report.json"), report);
        writeText(run.root().resolve("reports/run-summary.md"), markdown(report));
    }

    private String markdown(RunReport report) {
        return """
                # JULA Run Summary

                - Run: `%s`
                - Status: **%s**
                - Target: `%s`
                - Module: `%s`
                - Accepted tests: **%d**
                - Candidate attempts: **%d**
                - Line coverage: **%.2f%%**
                - Branch coverage: **%.2f%%**
                - Tokens: **%d**
                - Generated test: `%s`

                ## Notes

                %s

                ## Failures

                %s
                """.formatted(report.runId(), report.status(), report.targetFqcn(), report.module(),
                report.acceptedTests(), report.totalCandidates(), report.finalCoverage().linePercentage(),
                report.finalCoverage().branchPercentage(), report.totalTokens(), report.generatedTestPath(),
                report.notes().stream().map(value -> "- " + value).reduce((a, b) -> a + "\n" + b).orElse("- none"),
                report.failures().stream().map(value -> "- `" + value.code() + "` " + value.message())
                        .reduce((a, b) -> a + "\n" + b).orElse("- none"));
    }

    public record RunDirectory(String id, Path root) {}
}
