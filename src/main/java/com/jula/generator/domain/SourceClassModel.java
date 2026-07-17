package com.jula.generator.domain;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record SourceClassModel(
        Path sourcePath,
        String packageName,
        String className,
        String fqcn,
        String kind,
        Set<String> modifiers,
        List<String> annotations,
        List<String> imports,
        List<FieldModel> fields,
        List<SourceMethodModel> methods,
        List<String> constructors,
        String source,
        Map<String, SourceMethodModel> methodsById) {

    public SourceClassModel {
        modifiers = Set.copyOf(modifiers);
        annotations = List.copyOf(annotations);
        imports = List.copyOf(imports);
        fields = List.copyOf(fields);
        methods = List.copyOf(methods);
        constructors = List.copyOf(constructors);
        methodsById = Map.copyOf(methodsById);
    }

    public List<SourceMethodModel> publicInstanceMethods() {
        return methods.stream().filter(SourceMethodModel::isPublic)
                .filter(method -> !method.isStatic()).toList();
    }

    public List<FieldModel> collaborators() {
        return fields.stream().filter(FieldModel::collaborator).toList();
    }
}
