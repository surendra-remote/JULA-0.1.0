package com.jula.generator.domain;

import java.util.List;
import java.util.Map;

public final class LlmModels {
    private LlmModels() {}

    public record Message(String role, String content) {}

    public record Request(
            List<Message> messages,
            double temperature,
            int maxOutputTokens,
            Map<String, Object> metadata) {
        public Request {
            messages = List.copyOf(messages);
            metadata = Map.copyOf(metadata);
        }
    }

    public record Response(String content, TokenUsage usage, Map<String, Object> raw) {
        public Response {
            raw = raw == null ? Map.of() : Map.copyOf(raw);
        }
    }

    public record TokenUsage(int promptTokens, int completionTokens, int totalTokens) {
        public static TokenUsage empty() { return new TokenUsage(0, 0, 0); }
    }
}
