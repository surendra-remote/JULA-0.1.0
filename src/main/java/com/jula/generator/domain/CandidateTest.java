package com.jula.generator.domain;

public record CandidateTest(
        String scenarioId,
        String methodName,
        String methodSource,
        String assembledClassName,
        String assembledSource,
        int generationAttempt,
        int repairAttempt) {
}
