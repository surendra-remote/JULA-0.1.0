package com.jula.generator.generation;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class CandidateMethodExtractor {

    public ExtractedMethod extract(String raw) {
        String clean = stripFences(raw == null ? "" : raw).trim();
        if (clean.isBlank()) {
            throw invalid("LLM returned empty Java content");
        }
        List<MethodDeclaration> testMethods = new ArrayList<>();
        try {
            BodyDeclaration<?> body = StaticJavaParser.parseBodyDeclaration(clean);
            if (body.isMethodDeclaration()) {
                MethodDeclaration method = body.asMethodDeclaration();
                if (isTest(method)) testMethods.add(method);
            }
        } catch (Exception ignored) {
            // Try full compilation unit below.
        }
        if (testMethods.isEmpty()) {
            try {
                CompilationUnit unit = StaticJavaParser.parse(clean);
                unit.findAll(MethodDeclaration.class).stream()
                        .filter(this::isTest).forEach(testMethods::add);
            } catch (Exception first) {
                try {
                    CompilationUnit unit = StaticJavaParser.parse("class Generated {\n" + clean + "\n}");
                    unit.findAll(MethodDeclaration.class).stream()
                            .filter(this::isTest).forEach(testMethods::add);
                } catch (Exception second) {
                    throw new PipelineException(FailureCode.LLM_RESPONSE_INVALID,
                            PipelineStage.CANDIDATE_VALIDATION,
                            "Generated content is not a parseable Java @Test method: " + second.getMessage(), second);
                }
            }
        }
        if (testMethods.size() != 1) {
            throw new PipelineException(FailureCode.MULTIPLE_TEST_METHODS_RETURNED,
                    PipelineStage.CANDIDATE_VALIDATION,
                    "Expected exactly one @Test method but found " + testMethods.size());
        }
        MethodDeclaration method = testMethods.get(0);
        return new ExtractedMethod(method.getNameAsString(), method.toString());
    }

    private boolean isTest(MethodDeclaration method) {
        return method.getAnnotations().stream()
                .anyMatch(annotation -> annotation.getName().getIdentifier().equals("Test"));
    }

    private String stripFences(String value) {
        String result = value.strip();
        if (result.startsWith("```")) {
            int firstNewline = result.indexOf('\n');
            if (firstNewline >= 0) result = result.substring(firstNewline + 1);
        }
        if (result.endsWith("```")) result = result.substring(0, result.length() - 3);
        return result.strip();
    }

    private PipelineException invalid(String message) {
        return new PipelineException(FailureCode.LLM_RESPONSE_INVALID,
                PipelineStage.CANDIDATE_VALIDATION, message);
    }

    public record ExtractedMethod(String methodName, String source) {}
}
