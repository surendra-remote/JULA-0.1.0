package com.jula.generator.domain;

import java.util.List;

public record FocalContext(
        SourceClassModel targetClass,
        SourceMethodModel focalMethod,
        List<SourceMethodModel> helperMethods,
        List<FieldModel> collaborators,
        List<TypeSummary> relatedTypes,
        MethodMetric bytecodeMetric,
        CoverageSnapshot coverage,
        String existingAcceptedTests) {

    public FocalContext {
        helperMethods = List.copyOf(helperMethods);
        collaborators = List.copyOf(collaborators);
        relatedTypes = List.copyOf(relatedTypes);
        existingAcceptedTests = existingAcceptedTests == null ? "" : existingAcceptedTests;
    }

    public record TypeSummary(
            String fqcn,
            String kind,
            List<String> constructors,
            List<String> publicMethods,
            List<String> fields) {
        public TypeSummary {
            constructors = List.copyOf(constructors);
            publicMethods = List.copyOf(publicMethods);
            fields = List.copyOf(fields);
        }
    }
}
