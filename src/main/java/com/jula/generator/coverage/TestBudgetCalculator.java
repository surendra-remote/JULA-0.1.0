package com.jula.generator.coverage;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.MethodMetric;
import org.springframework.stereotype.Component;

@Component
public class TestBudgetCalculator {
    private final JulaProperties properties;

    public TestBudgetCalculator(JulaProperties properties) {
        this.properties = properties;
    }

    /**
     * JaCoCo complexity is the independent-path baseline. Instruction volume adds a small
     * allowance for long straight-line methods; branch count ensures branch-bearing methods
     * never receive a one-candidate budget. This is a candidate-attempt budget, not a promise
     * that the method requires exactly this many retained tests.
     */
    public int calculate(MethodMetric metric, int requestOverride) {
        int cap = requestOverride > 0 ? requestOverride : properties.generation().maxCandidatesPerMethod();
        int complexityBasis = Math.max(1, metric.complexity());
        int branchFloor = metric.branches() > 0 ? 2 : 1;
        int instructionAllowance = Math.min(3, Math.max(0, (metric.instructions() - 1) / 250));
        return Math.min(cap, Math.max(branchFloor, complexityBasis + instructionAllowance));
    }
}
