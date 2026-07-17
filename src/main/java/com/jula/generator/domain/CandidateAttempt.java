package com.jula.generator.domain;

import java.nio.file.Path;
import java.util.List;

public record CandidateAttempt(
        String methodId,
        String objectiveId,
        int attempt,
        CandidateStatus status,
        String generatedMethodName,
        Path candidateFile,
        List<String> validationViolations,
        List<String> compileErrors,
        TestExecutionResult execution,
        CoverageSnapshot coverageBefore,
        CoverageSnapshot coverageAfter,
        LlmModels.TokenUsage tokenUsage,
        String note) {

    public CandidateAttempt {
        validationViolations = List.copyOf(validationViolations);
        compileErrors = List.copyOf(compileErrors);
    }

    public enum CandidateStatus {
        GENERATED,
        INVALID_RESPONSE,
        VALIDATION_REJECTED,
        COMPILE_FAILED,
        RUNTIME_FAILED,
        COVERAGE_NEUTRAL,
        ACCEPTED
    }
}
