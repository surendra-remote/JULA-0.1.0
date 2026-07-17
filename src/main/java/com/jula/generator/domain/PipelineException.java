package com.jula.generator.domain;

import java.util.Map;

@SuppressWarnings("serial")
public final class PipelineException extends RuntimeException {
    private final FailureCode code;
    private final PipelineStage stage;
    private final Map<String, Object> details;

    public PipelineException(FailureCode code, PipelineStage stage, String message) {
        this(code, stage, message, null, Map.of());
    }

    public PipelineException(FailureCode code, PipelineStage stage, String message, Throwable cause) {
        this(code, stage, message, cause, Map.of());
    }

    public PipelineException(
            FailureCode code,
            PipelineStage stage,
            String message,
            Throwable cause,
            Map<String, Object> details) {
        super("[" + code + "] stage=" + stage + ": " + message, cause);
        this.code = code;
        this.stage = stage;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public FailureCode code() { return code; }
    public PipelineStage stage() { return stage; }
    public Map<String, Object> details() { return details; }
}
