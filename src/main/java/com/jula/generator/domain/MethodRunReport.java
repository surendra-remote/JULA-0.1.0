package com.jula.generator.domain;

import java.util.List;

public record MethodRunReport(
        String methodId,
        MethodMetric metric,
        int candidateBudget,
        int candidatesAttempted,
        int acceptedTests,
        List<CandidateAttempt> attempts) {
    public MethodRunReport { attempts = List.copyOf(attempts); }
}
