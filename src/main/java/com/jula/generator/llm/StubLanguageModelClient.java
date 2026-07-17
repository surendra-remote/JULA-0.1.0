package com.jula.generator.llm;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.LlmModels;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@Component
public class StubLanguageModelClient implements LanguageModelClient {
    private final JulaProperties properties;

    public StubLanguageModelClient(JulaProperties properties) {
        this.properties = properties;
    }

    @Override
    public LlmModels.Response generate(LlmModels.Request request) {
        Path file = properties.llm().stubResponseFile();
        if (file == null || !Files.isRegularFile(file)) {
            throw new PipelineException(FailureCode.INVALID_CONFIGURATION, PipelineStage.LLM_GENERATION,
                    "JULA_STUB_RESPONSE_FILE must point to a generated @Test method when provider=stub");
        }
        try {
            return new LlmModels.Response(Files.readString(file), LlmModels.TokenUsage.empty(),
                    Map.of("provider", "stub", "file", file.toString()));
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.IO_FAILED, PipelineStage.LLM_GENERATION,
                    "Unable to read stub response file " + file, ex);
        }
    }

    @Override
    public String providerName() {
        return "stub";
    }
}
