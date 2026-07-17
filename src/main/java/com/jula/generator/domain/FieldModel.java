package com.jula.generator.domain;

import java.util.List;
import java.util.Set;

public record FieldModel(
        String name,
        String type,
        Set<String> modifiers,
        List<String> annotations,
        boolean collaborator,
        boolean configurationValue,
        boolean productionInitialized,
        String initializer) {
    public FieldModel {
        modifiers = Set.copyOf(modifiers);
        annotations = List.copyOf(annotations);
        initializer = initializer == null ? "" : initializer;
    }
}
