package com.jula.generator.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;
import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "jula")
public record JulaProperties(
        @Valid Maven maven,
        @Valid Llm llm,
        @Valid Generation generation) {

    public record Maven(
            @NotBlank String executable,
            Duration timeout) {
    }

    public record Llm(
            @NotBlank String provider,
            @NotBlank String baseUrl,
            String apiKey,
            String projectId,
            @NotBlank String modelId,
            @Min(256) int maxOutputTokens,
            @Min(0) @Max(2) double temperature,
            Duration timeout,
            @Min(0) int maxRetries,
            Path stubResponseFile) {
    }

    public record Generation(
            @Min(0) @Max(100) double defaultCoverageTarget,
            @Min(1) int maxCandidatesPerMethod,
            @Min(0) int maxRepairs,
            @Min(0) int helperDepth,
            @Min(1) int maxRelatedTypes,
            @Min(1000) int maxContextCharacters,
            @NotBlank String jacocoVersion,
            boolean keepFailedCandidates) {
    }
}
