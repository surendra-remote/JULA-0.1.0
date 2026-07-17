package com.jula.generator.domain;

import java.util.List;

public record GenerationObjective(
        String id,
        ObjectiveKind kind,
        String description,
        List<Integer> targetLines,
        String sourceExcerpt) {

    public GenerationObjective {
        targetLines = List.copyOf(targetLines);
        sourceExcerpt = sourceExcerpt == null ? "" : sourceExcerpt;
    }

    public enum ObjectiveKind {
        BASELINE,
        BRANCH_TRUE,
        BRANCH_FALSE,
        LOOP_BODY,
        SWITCH_ARM,
        EXCEPTION_PATH,
        COVERAGE_GAP
    }
}
