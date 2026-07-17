package com.jula.generator.domain;

import java.util.List;

public record CoverageSnapshot(
        String fqcn,
        int instructionCovered,
        int instructionMissed,
        int branchCovered,
        int branchMissed,
        int lineCovered,
        int lineMissed,
        int complexityCovered,
        int complexityMissed,
        List<Integer> uncoveredLines,
        List<UncoveredBranchLine> uncoveredBranchLines) {

    public CoverageSnapshot {
        uncoveredLines = List.copyOf(uncoveredLines);
        uncoveredBranchLines = List.copyOf(uncoveredBranchLines);
    }

    public static CoverageSnapshot empty(String fqcn) {
        return new CoverageSnapshot(fqcn, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of());
    }

    public double linePercentage() {
        int total = lineCovered + lineMissed;
        return total == 0 ? 0.0 : (100.0 * lineCovered / total);
    }

    public double branchPercentage() {
        int total = branchCovered + branchMissed;
        return total == 0 ? 0.0 : (100.0 * branchCovered / total);
    }

    public int coverageScore() {
        return instructionCovered + branchCovered * 10 + complexityCovered * 5;
    }

    public boolean improvesOn(CoverageSnapshot previous) {
        return coverageScore() > previous.coverageScore();
    }

    public record UncoveredBranchLine(int line, int missed, int covered) {}
}
