package com.jula.generator.prompt;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.CandidateTest;
import com.jula.generator.domain.FocalContext;
import com.jula.generator.domain.GenerationObjective;
import com.jula.generator.domain.LlmModels;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class RepairPromptBuilder {
    private final JulaProperties properties;
    private final GenerationPromptBuilder generationPromptBuilder;

    public RepairPromptBuilder(JulaProperties properties, GenerationPromptBuilder generationPromptBuilder) {
        this.properties = properties;
        this.generationPromptBuilder = generationPromptBuilder;
    }

    public LlmModels.Request compileRepair(FocalContext context, GenerationObjective objective,
                                           CandidateTest candidate, List<String> compilerErrors) {
        return repair(context, objective, candidate,
                "COMPILER DIAGNOSTICS\n" + String.join("\n", compilerErrors));
    }

    public LlmModels.Request runtimeRepair(FocalContext context, GenerationObjective objective,
                                           CandidateTest candidate, List<String> failures) {
        return repair(context, objective, candidate,
                "JUNIT/MOCKITO FAILURE DIAGNOSTICS\n" + String.join("\n", failures));
    }

    private LlmModels.Request repair(FocalContext context, GenerationObjective objective,
                                     CandidateTest candidate, String diagnostics) {
        LlmModels.Request base = generationPromptBuilder.build(context, objective);
        String repair = """
                Repair the same single test method. Preserve the requested scenario and meaningful assertions.
                Correct only the defects proven by diagnostics. Remove unused stubs. Do not append another test.
                Return exactly one raw @Test method and no other text.

                CURRENT TEST METHOD
                %s

                %s
                """.formatted(candidate.methodSource(), diagnostics);
        return new LlmModels.Request(
                List.of(base.messages().get(0), new LlmModels.Message("user",
                        base.messages().get(1).content() + "\n\n" + repair)),
                0.0, properties.llm().maxOutputTokens(),
                Map.of("repair", true, "methodId", context.focalMethod().id(),
                        "objectiveId", objective.id()));
    }
}
