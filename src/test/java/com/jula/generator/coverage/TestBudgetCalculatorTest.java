package com.jula.generator.coverage;

import com.jula.generator.domain.MethodMetric;
import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestBudgetCalculatorTest {
    private final TestBudgetCalculator calculator = new TestBudgetCalculator(TestFixtures.properties());

    @Test
    void usesJacocoComplexityAsPrimaryCandidateBudget() {
        MethodMetric metric = new MethodMetric("m", "()V", 1, 40, 500, 18, 10, 30, 1);
        assertEquals(11, calculator.calculate(metric, 0));
    }

    @Test
    void honorsExplicitSafetyCap() {
        MethodMetric metric = new MethodMetric("m", "()V", 1, 40, 1000, 30, 25, 80, 1);
        assertEquals(8, calculator.calculate(metric, 8));
    }
}
