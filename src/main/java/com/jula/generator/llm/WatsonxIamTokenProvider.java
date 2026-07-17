package com.jula.generator.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Component
public class WatsonxIamTokenProvider {
    private static final URI IAM_TOKEN_URI = URI.create("https://iam.cloud.ibm.com/identity/token");
    private static final long REFRESH_LEEWAY_SECONDS = 300;

    private final JulaProperties properties;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private volatile String token;
    private volatile Instant expiresAt = Instant.EPOCH;

    public WatsonxIamTokenProvider(JulaProperties properties, HttpClient httpClient, ObjectMapper objectMapper) {
        this.properties = properties;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public synchronized String token() {
        if (token != null && Instant.now().isBefore(expiresAt.minusSeconds(REFRESH_LEEWAY_SECONDS))) {
            return token;
        }
        if (properties.llm().apiKey() == null || properties.llm().apiKey().isBlank()) {
            throw new PipelineException(FailureCode.INVALID_CONFIGURATION, PipelineStage.LLM_GENERATION,
                    "WATSONX_API_KEY is required when jula.llm.provider=watsonx");
        }
        try {
            String form = "grant_type=" + encode("urn:ibm:params:oauth:grant-type:apikey")
                    + "&apikey=" + encode(properties.llm().apiKey());
            HttpRequest request = HttpRequest.newBuilder(IAM_TOKEN_URI)
                    .timeout(properties.llm().timeout())
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("IBM IAM returned HTTP " + response.statusCode()
                        + ": " + truncate(response.body()));
            }
            JsonNode payload = objectMapper.readTree(response.body());
            String accessToken = payload.path("access_token").asText("");
            if (accessToken.isBlank()) {
                throw new IllegalStateException("IAM response did not contain access_token");
            }
            token = accessToken;
            long expiresIn = payload.path("expires_in").asLong(3600);
            expiresAt = Instant.now().plusSeconds(Math.max(60, expiresIn));
            return token;
        } catch (PipelineException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PipelineException(FailureCode.LLM_AUTHENTICATION_FAILED, PipelineStage.LLM_GENERATION,
                    "IBM IAM token acquisition interrupted", ex);
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.LLM_AUTHENTICATION_FAILED, PipelineStage.LLM_GENERATION,
                    "IBM IAM token acquisition failed", ex);
        }
    }

    public synchronized void invalidate() {
        token = null;
        expiresAt = Instant.EPOCH;
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String truncate(String value) {
        if (value == null) return "";
        return value.length() <= 1000 ? value : value.substring(0, 1000) + "...";
    }
}
