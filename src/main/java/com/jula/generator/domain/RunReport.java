package com.jula.generator.domain;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

public record RunReport(
        String runId,
        Instant startedAt,
        Instant completedAt,
        String status,
        Path repositoryPath,
        Path targetSource,
        String targetFqcn,
        String module,
        Path generatedTestPath,
        CoverageSnapshot finalCoverage,
        int acceptedTests,
        int totalCandidates,
        int totalTokens,
        List<MethodRunReport> methods,
        List<String> notes,
        List<FailureRecord> failures) {

    public RunReport {
        methods = List.copyOf(methods);
        notes = List.copyOf(notes);
        failures = List.copyOf(failures);
    }

    public record FailureRecord(
            FailureCode code,
            PipelineStage stage,
            String methodId,
            String objectiveId,
            String message) {}
}
