package com.jula.generator.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoverageSnapshotTest {
    @Test
    void reportsPercentagesAndCoverageImprovement() {
        var before = new CoverageSnapshot("x", 10, 10, 1, 3, 5, 5, 1, 2, List.of(), List.of());
        var after = new CoverageSnapshot("x", 12, 8, 2, 2, 6, 4, 2, 1, List.of(), List.of());
        assertEquals(50.0, before.linePercentage());
        assertEquals(25.0, before.branchPercentage());
        assertTrue(after.improvesOn(before));
    }
}
