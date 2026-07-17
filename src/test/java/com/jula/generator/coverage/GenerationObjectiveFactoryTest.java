package com.jula.generator.coverage;

import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.GenerationObjective;
import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GenerationObjectiveFactoryTest {
    private final GenerationObjectiveFactory factory = new GenerationObjectiveFactory();

    @Test
    void createsBaselineThenBranchObjectivesWithinBudget() {
        var objectives = factory.initialObjectives(TestFixtures.method(), 3);
        assertEquals(3, objectives.size());
        assertEquals(GenerationObjective.ObjectiveKind.BASELINE, objectives.get(0).kind());
        assertTrue(objectives.stream().anyMatch(o -> o.kind() == GenerationObjective.ObjectiveKind.BRANCH_TRUE));
        assertTrue(objectives.stream().anyMatch(o -> o.kind() == GenerationObjective.ObjectiveKind.BRANCH_FALSE));
    }

    @Test
    void createsCoverageGapFromMissedLinesInMethodRange() {
        CoverageSnapshot snapshot = new CoverageSnapshot("example.SampleService", 1, 5, 0, 2, 1, 5, 0, 2,
                List.of(2, 12, 18, 99), List.of(new CoverageSnapshot.UncoveredBranchLine(11, 1, 1)));
        var objective = factory.coverageGap(TestFixtures.method(), snapshot, 1);
        assertTrue(objective.targetLines().contains(11));
        assertTrue(objective.targetLines().contains(12));
        assertFalse(objective.targetLines().contains(99));
    }
}
