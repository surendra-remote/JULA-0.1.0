package com.jula.generator.domain;

public record BranchObjective(
        String id,
        String kind,
        String condition,
        String desiredOutcome,
        int beginLine,
        int endLine,
        String sourceExcerpt) {
}
