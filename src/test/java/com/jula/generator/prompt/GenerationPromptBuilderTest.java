package com.jula.generator.prompt;

import com.jula.generator.domain.GenerationObjective;
import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GenerationPromptBuilderTest {
    @Test
    void producesOneTestContractWithJacocoAndFocalContext() {
        var builder = new GenerationPromptBuilder(TestFixtures.properties());
        var request = builder.build(TestFixtures.focalContext(),
                new GenerationObjective("x", GenerationObjective.ObjectiveKind.BASELINE,
                        "happy path", List.of(10, 11), "source"));
        assertEquals(2, request.messages().size());
        assertTrue(request.messages().get(0).content().contains("exactly ONE JUnit Jupiter @Test method"));
        assertTrue(request.messages().get(1).content().contains("BYTECODE INVENTORY FROM JACOCO"));
        assertTrue(request.messages().get(1).content().contains("SampleService"));
    }
}
