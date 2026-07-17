package com.jula.generator.llm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.LlmModels;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WatsonxLanguageModelClient implements LanguageModelClient {
    private static final String API_VERSION = "2024-10-10";

    private final JulaProperties properties;
    private final WatsonxIamTokenProvider tokenProvider;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public WatsonxLanguageModelClient(JulaProperties properties,
                                      WatsonxIamTokenProvider tokenProvider,
                                      HttpClient httpClient,
                                      ObjectMapper objectMapper) {
        this.properties = properties;
        this.tokenProvider = tokenProvider;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmModels.Response generate(LlmModels.Request request) {
        validateConfiguration();
        Exception last = null;
        int attempts = Math.max(1, properties.llm().maxRetries() + 1);
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return invoke(request);
            } catch (UnauthorizedException ex) {
                tokenProvider.invalidate();
                last = ex;
            } catch (Exception ex) {
                last = ex;
            }
            if (attempt < attempts) {
                sleep(Duration.ofSeconds(Math.min(8, 1L << Math.min(3, attempt - 1))));
            }
        }
        throw new PipelineException(FailureCode.LLM_REQUEST_FAILED, PipelineStage.LLM_GENERATION,
                "Watsonx request failed after " + attempts + " attempt(s)", last);
    }

    private LlmModels.Response invoke(LlmModels.Request request) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model_id", properties.llm().modelId());
        body.put("project_id", properties.llm().projectId());
        body.put("messages", request.messages().stream()
                .map(message -> Map.of("role", message.role(), "content", message.content())).toList());
        body.put("temperature", request.temperature());
        body.put("max_tokens", request.maxOutputTokens());

        URI endpoint = URI.create(trimTrailingSlash(properties.llm().baseUrl())
                + "/ml/v1/text/chat?version="
                + URLEncoder.encode(API_VERSION, StandardCharsets.UTF_8));
        String json = objectMapper.writeValueAsString(body);
        HttpRequest httpRequest = HttpRequest.newBuilder(endpoint)
                .timeout(properties.llm().timeout())
                .header("Authorization", "Bearer " + tokenProvider.token())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401) {
            throw new UnauthorizedException("Watsonx returned HTTP 401");
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Watsonx returned HTTP " + response.statusCode()
                    + ": " + truncate(response.body()));
        }
        JsonNode raw = objectMapper.readTree(response.body());
        JsonNode choices = raw.path("choices");
        String content = choices.isArray() && !choices.isEmpty()
                ? choices.get(0).path("message").path("content").asText("") : "";
        if (content.isBlank()) {
            throw new PipelineException(FailureCode.LLM_RESPONSE_INVALID, PipelineStage.LLM_GENERATION,
                    "Watsonx response contains no generated content");
        }
        JsonNode usage = raw.path("usage");
        LlmModels.TokenUsage tokenUsage = new LlmModels.TokenUsage(
                usage.path("prompt_tokens").asInt(0),
                usage.path("completion_tokens").asInt(0),
                usage.path("total_tokens").asInt(0));
        Map<String, Object> rawMap = objectMapper.convertValue(raw, new TypeReference<>() { });
        return new LlmModels.Response(content, tokenUsage, rawMap);
    }

    private void validateConfiguration() {
        if (properties.llm().projectId() == null || properties.llm().projectId().isBlank()) {
            throw new PipelineException(FailureCode.INVALID_CONFIGURATION, PipelineStage.LLM_GENERATION,
                    "WATSONX_PROJECT_ID is required when jula.llm.provider=watsonx");
        }
        if (properties.llm().baseUrl() == null || properties.llm().baseUrl().isBlank()) {
            throw new PipelineException(FailureCode.INVALID_CONFIGURATION, PipelineStage.LLM_GENERATION,
                    "WATSONX_BASE_URL is required when jula.llm.provider=watsonx");
        }
    }

    private void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PipelineException(FailureCode.LLM_REQUEST_FAILED, PipelineStage.LLM_GENERATION,
                    "Watsonx retry interrupted", ex);
        }
    }

    private String trimTrailingSlash(String value) {
        String result = value;
        while (result.endsWith("/")) result = result.substring(0, result.length() - 1);
        return result;
    }

    private String truncate(String value) {
        if (value == null) return "";
        return value.length() <= 2000 ? value : value.substring(0, 2000) + "...";
    }

    @Override
    public String providerName() {
        return "watsonx";
    }

    @SuppressWarnings("serial")
    private static final class UnauthorizedException extends RuntimeException {
        private UnauthorizedException(String message) {
            super(message);
        }
    }
}
