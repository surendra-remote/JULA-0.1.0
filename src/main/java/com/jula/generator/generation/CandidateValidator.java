package com.jula.generator.generation;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ClassExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.jula.generator.domain.FieldModel;
import com.jula.generator.domain.SourceClassModel;
import com.jula.generator.domain.SourceMethodModel;
import com.jula.generator.source.ProjectSourceIndex;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class CandidateValidator {
    private static final Set<String> REPOSITORY_METHODS = Set.of(
            "findById", "save", "saveAll", "findAll", "existsById", "count", "deleteById",
            "delete", "deleteAll", "flush", "saveAndFlush", "getReferenceById");

    private final TestSmellDetector smellDetector;

    public CandidateValidator(TestSmellDetector smellDetector) {
        this.smellDetector = smellDetector;
    }

    public List<String> validate(String methodSource, SourceClassModel target, ProjectSourceIndex.Index index) {
        List<String> violations = new ArrayList<>(smellDetector.detect(methodSource));
        MethodDeclaration method;
        try {
            method = StaticJavaParser.parseMethodDeclaration(methodSource);
        } catch (Exception ex) {
            violations.add("Candidate Java is not parseable: " + ex.getMessage());
            return violations;
        }
        Set<String> publicTargetMethods = new HashSet<>();
        target.publicInstanceMethods().forEach(value -> publicTargetMethods.add(value.name()));
        Set<String> privateTargetMethods = new HashSet<>();
        target.methods().stream().filter(value -> !value.isPublic())
                .forEach(value -> privateTargetMethods.add(value.name()));

        Map<String, String> variableTypes = new HashMap<>();
        variableTypes.put("target", target.className());
        for (FieldModel collaborator : target.collaborators()) {
            variableTypes.put(collaborator.name(), collaborator.type());
        }
        method.findAll(VariableDeclarator.class).forEach(variable ->
                variableTypes.put(variable.getNameAsString(), variable.getTypeAsString()));

        for (MethodCallExpr call : method.findAll(MethodCallExpr.class)) {
            if (call.getNameAsString().equals("mock") && !call.getArguments().isEmpty()
                    && call.getArgument(0) instanceof ClassExpr classExpr) {
                String mockedType = classExpr.getType().asString();
                index.find(mockedType).filter(model -> !model.kind().equals("interface"))
                        .ifPresent(model -> violations.add(
                                "Concrete project DTO/entity/value types must be real objects, not mocks: "
                                        + model.fqcn()));
            }
            Optional<String> scopeName = call.getScope()
                    .filter(scope -> scope instanceof NameExpr)
                    .map(scope -> scope.asNameExpr().getNameAsString());
            if (scopeName.isEmpty()) continue;
            String variable = scopeName.get();
            String called = call.getNameAsString();
            if (variable.equals("target")) {
                if (privateTargetMethods.contains(called)) {
                    violations.add("Private target method called directly: " + called);
                } else if (!publicTargetMethods.contains(called)) {
                    violations.add("Unknown target method called: " + called);
                }
                continue;
            }
            String type = variableTypes.get(variable);
            if (type == null) continue;
            Optional<SourceClassModel> model = index.find(type);
            if (model.isEmpty()) continue;
            Set<String> allowed = new HashSet<>();
            model.get().methods().forEach(value -> allowed.add(value.name()));
            if (!allowed.contains(called) && !REPOSITORY_METHODS.contains(called)
                    && !isObjectMethod(called) && isProjectSensitiveCall(called)) {
                violations.add("Method `" + called + "` is not declared on project type " + type);
            }
        }
        return violations.stream().distinct().toList();
    }

    private boolean isProjectSensitiveCall(String method) {
        return method.startsWith("get") || method.startsWith("set") || method.startsWith("is")
                || Character.isLowerCase(method.charAt(0));
    }

    private boolean isObjectMethod(String method) {
        return Set.of("equals", "hashCode", "toString", "getClass").contains(method);
    }
}
