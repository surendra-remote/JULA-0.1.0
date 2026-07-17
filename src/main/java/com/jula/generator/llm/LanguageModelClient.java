package com.jula.generator.llm;

import com.jula.generator.domain.LlmModels;

public interface LanguageModelClient {
    LlmModels.Response generate(LlmModels.Request request);
    String providerName();
}
