package com.jula.generator.prompt;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.FieldModel;
import com.jula.generator.domain.FocalContext;
import com.jula.generator.domain.GenerationObjective;
import com.jula.generator.domain.LlmModels;
import com.jula.generator.domain.SourceMethodModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class GenerationPromptBuilder {
    private final JulaProperties properties;

    public GenerationPromptBuilder(JulaProperties properties) {
        this.properties = properties;
    }

    public LlmModels.Request build(FocalContext context, GenerationObjective objective) {
        String system = systemPrompt();
        String user = userPrompt(context, objective);
        return new LlmModels.Request(
                List.of(new LlmModels.Message("system", system), new LlmModels.Message("user", user)),
                properties.llm().temperature(),
                properties.llm().maxOutputTokens(),
                Map.of("methodId", context.focalMethod().id(), "objectiveId", objective.id()));
    }

    private String systemPrompt() {
        return """
                You are the code-rendering stage of JULA, a deterministic Java unit-test pipeline.
                Generate exactly ONE JUnit Jupiter @Test method, not a class and not helper methods.
                Output raw Java only: no Markdown fences, prose, package, imports, or class declaration.
                Use Java 17, JUnit 5, MockitoExtension, @Mock and @InjectMocks conventions.
                Never start a Spring context. Never use @SpringBootTest, @WebMvcTest, @MockBean,
                @MockitoBean, @Autowired, lenient(), Thread.sleep, randomness, or private-method reflection.
                Never mock or stub the class under test. Cover private helpers only through a public method.
                Use only constructors, accessors, methods, constants, and enum values listed in the context.
                Do not invent methods or accessors. Do not mix raw arguments and Mockito matchers.
                Stub only collaborators reached by the requested path. Do not add irrelevant stubs.
                Assertions must be grounded in source behavior or values arranged in this test.
                A test containing only assertNotNull is unacceptable. Include meaningful state and/or
                interaction assertions. Do not assert default null/zero/false fields unless the source path
                intentionally assigns that outcome. Use exact exception types, never Exception.class.
                Name the CUT variable `target`. Return exactly one independently executable @Test method.
                """;
    }

    private String userPrompt(FocalContext context, GenerationObjective objective) {
        StringBuilder out = new StringBuilder();
        out.append("TARGET CLASS\n").append(context.targetClass().fqcn()).append("\n\n");
        out.append("FOCAL METHOD\n").append(context.focalMethod().signature()).append("\n")
                .append(context.focalMethod().source()).append("\n\n");
        out.append("TEST OBJECTIVE\n").append(objective.description()).append("\n")
                .append("Target source lines: ").append(objective.targetLines()).append("\n")
                .append(objective.sourceExcerpt()).append("\n\n");
        out.append("BYTECODE INVENTORY FROM JACOCO\n")
                .append("instructions=").append(context.bytecodeMetric().instructions())
                .append(", branches=").append(context.bytecodeMetric().branches())
                .append(", complexity=").append(context.bytecodeMetric().complexity())
                .append(", executableLines=").append(context.bytecodeMetric().lines()).append("\n\n");
        out.append("COLLABORATORS AVAILABLE AS @Mock FIELDS\n");
        for (FieldModel field : context.collaborators()) {
            out.append("- ").append(field.type()).append(" ").append(field.name()).append("\n");
        }
        out.append("\nTARGET FIELDS AND CONFIGURATION INPUTS\n");
        context.targetClass().fields().forEach(field -> out.append("- ")
                .append(field.type()).append(" ").append(field.name())
                .append(" annotations=").append(field.annotations()).append("\n"));
        out.append("\nTARGET CONSTRUCTORS\n");
        context.targetClass().constructors().forEach(value -> out.append("- ").append(value).append("\n"));
        out.append("\nPUBLIC TARGET METHODS\n");
        context.targetClass().publicInstanceMethods().forEach(method -> out.append("- ")
                .append(method.signature()).append("\n"));
        out.append("\nREACHABLE SAME-CLASS HELPERS\n");
        for (SourceMethodModel helper : context.helperMethods()) {
            out.append("--- ").append(helper.signature()).append(" ---\n")
                    .append(helper.source()).append("\n");
        }
        out.append("\nRELATED PROJECT TYPES (AUTHORITATIVE MEMBERS)\n");
        context.relatedTypes().forEach(type -> {
            out.append("TYPE ").append(type.fqcn()).append(" kind=").append(type.kind()).append("\n")
                    .append("constructors=").append(type.constructors()).append("\n")
                    .append("publicMethods=").append(type.publicMethods()).append("\n")
                    .append("fields=").append(type.fields()).append("\n");
        });
        if (!context.existingAcceptedTests().isBlank()) {
            out.append("\nALREADY ACCEPTED TEST METHODS - DO NOT DUPLICATE\n")
                    .append(context.existingAcceptedTests()).append("\n");
        }
        if (!context.coverage().uncoveredLines().isEmpty()) {
            out.append("\nCURRENT MISSED LINES\n").append(context.coverage().uncoveredLines()).append("\n")
                    .append("CURRENT MISSED BRANCH LINES\n")
                    .append(context.coverage().uncoveredBranchLines()).append("\n");
        }
        out.append("\nFINAL CONTRACT: output one raw @Test method only. Do not add any ungrounded assertion.\n");
        return truncate(out.toString(), properties.generation().maxContextCharacters());
    }

    private String truncate(String value, int max) {
        if (value.length() <= max) return value;
        int head = (int) (max * 0.7);
        int tail = max - head;
        return value.substring(0, head) + "\n... <JULA CONTEXT TRUNCATED> ...\n"
                + value.substring(value.length() - tail);
    }
}
