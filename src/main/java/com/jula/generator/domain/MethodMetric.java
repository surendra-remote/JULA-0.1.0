package com.jula.generator.domain;

public record MethodMetric(
        String methodName,
        String descriptor,
        int firstLine,
        int lastLine,
        int instructions,
        int branches,
        int complexity,
        int lines,
        int methods) {
}
