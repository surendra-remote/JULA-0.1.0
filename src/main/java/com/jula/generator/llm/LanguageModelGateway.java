package com.jula.generator.llm;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.LlmModels;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;

@Component
public class LanguageModelGateway {
    private final JulaProperties properties;
    private final WatsonxLanguageModelClient watsonx;
    private final StubLanguageModelClient stub;

    public LanguageModelGateway(JulaProperties properties,
                                WatsonxLanguageModelClient watsonx,
                                StubLanguageModelClient stub) {
        this.properties = properties;
        this.watsonx = watsonx;
        this.stub = stub;
    }

    public LlmModels.Response generate(LlmModels.Request request) {
        return client().generate(request);
    }

    public String providerName() {
        return client().providerName();
    }

    private LanguageModelClient client() {
        return switch (properties.llm().provider().toLowerCase()) {
            case "watsonx" -> watsonx;
            case "stub" -> stub;
            default -> throw new PipelineException(FailureCode.INVALID_CONFIGURATION,
                    PipelineStage.INITIALIZATION,
                    "Unsupported LLM provider: " + properties.llm().provider());
        };
    }
}
