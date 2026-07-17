package com.jula.generator.domain;

import java.util.List;
import java.util.Set;

public record SourceMethodModel(
        String id,
        String name,
        String signature,
        String returnType,
        List<MethodParameterModel> parameters,
        Set<String> modifiers,
        List<String> annotations,
        int beginLine,
        int endLine,
        String source,
        Set<String> calledMethodNames,
        Set<String> referencedTypeNames,
        List<BranchObjective> branchObjectives) {

    public SourceMethodModel {
        parameters = List.copyOf(parameters);
        modifiers = Set.copyOf(modifiers);
        annotations = List.copyOf(annotations);
        calledMethodNames = Set.copyOf(calledMethodNames);
        referencedTypeNames = Set.copyOf(referencedTypeNames);
        branchObjectives = List.copyOf(branchObjectives);
    }

    public boolean isPublic() { return modifiers.contains("public"); }
    public boolean isStatic() { return modifiers.contains("static"); }
}
