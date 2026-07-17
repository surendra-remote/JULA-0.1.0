package com.jula.generator.generation;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.BooleanLiteralExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class TestSmellDetector {
    private static final Set<String> ASSERTIONS = Set.of(
            "assertEquals", "assertNotEquals", "assertTrue", "assertFalse", "assertNull",
            "assertNotNull", "assertSame", "assertNotSame", "assertArrayEquals", "assertIterableEquals",
            "assertThrows", "assertDoesNotThrow", "assertAll", "fail");

    public List<String> detect(String methodSource) {
        List<String> violations = new ArrayList<>();
        MethodDeclaration method;
        try {
            method = StaticJavaParser.parseMethodDeclaration(methodSource);
        } catch (Exception ex) {
            violations.add("Generated test method is not parseable: " + ex.getMessage());
            return violations;
        }
        String text = method.toString();
        checkText(text, violations);
        List<MethodCallExpr> calls = method.findAll(MethodCallExpr.class);
        boolean hasAssertion = calls.stream().anyMatch(call -> ASSERTIONS.contains(call.getNameAsString()));
        boolean hasVerification = calls.stream().anyMatch(this::isMockitoVerification);
        if (!hasAssertion && !hasVerification) {
            violations.add("Test contains neither a JUnit assertion nor a Mockito verification");
        }
        long meaningfulAssertions = calls.stream().filter(call -> ASSERTIONS.contains(call.getNameAsString()))
                .filter(call -> !call.getNameAsString().equals("assertNotNull"))
                .filter(call -> !call.getNameAsString().equals("assertDoesNotThrow"))
                .count();
        if (hasAssertion && meaningfulAssertions == 0 && !hasVerification) {
            violations.add("assertNotNull/assertDoesNotThrow-only test is not a sufficient behavioral test");
        }
        calls.stream().filter(call -> call.getNameAsString().equals("assertThrows"))
                .filter(call -> !call.getArguments().isEmpty())
                .filter(call -> {
                    String type = call.getArgument(0).toString();
                    return type.equals("Exception.class") || type.equals("Throwable.class")
                            || type.equals("RuntimeException.class");
                }).forEach(call -> violations.add("Broad assertThrows type is forbidden: " + call));
        calls.stream().filter(call -> call.getNameAsString().equals("assertTrue")
                        || call.getNameAsString().equals("assertFalse"))
                .filter(call -> call.getArguments().size() == 1)
                .filter(call -> call.getArgument(0) instanceof BooleanLiteralExpr)
                .forEach(call -> violations.add("Constant boolean assertion is forbidden: " + call));
        calls.stream().filter(call -> call.getNameAsString().equals("assertEquals"))
                .filter(call -> call.getArguments().size() >= 2)
                .filter(call -> call.getArgument(0).toString().equals(call.getArgument(1).toString()))
                .forEach(call -> violations.add("Self-equality assertion is forbidden: " + call));
        method.findAll(ObjectCreationExpr.class).stream()
                .filter(expr -> expr.getType().getNameAsString().equals("Random"))
                .forEach(expr -> violations.add("Random test data is forbidden"));
        calls.stream().filter(call -> call.getNameAsString().equals("randomUUID")
                        || call.getNameAsString().equals("random"))
                .forEach(call -> violations.add("Random test data is forbidden: " + call));
        method.findAll(CatchClause.class).stream()
                .filter(catchClause -> catchClause.getBody().getStatements().isEmpty())
                .forEach(catchClause -> violations.add("Empty catch block is forbidden"));
        return violations.stream().distinct().toList();
    }

    private boolean isMockitoVerification(MethodCallExpr call) {
        String name = call.getNameAsString();
        return name.equals("verify") || name.equals("verifyNoInteractions")
                || name.equals("verifyNoMoreInteractions") || name.equals("never") || name.equals("times");
    }

    private void checkText(String text, List<String> violations) {
        if (text.contains("lenient()")) violations.add("Mockito lenient() is forbidden");
        if (text.contains("RETURNS_DEEP_STUBS")) violations.add("Mockito deep stubs are forbidden");
        if (text.contains("Thread.sleep")) violations.add("Thread.sleep is forbidden");
        if (text.contains("System.out.print") || text.contains("System.err.print")) {
            violations.add("Console output is forbidden in generated tests");
        }
        if (text.contains("ReflectionTestUtils.invokeMethod") || text.contains("getDeclaredMethod(")) {
            violations.add("Private-method reflection is forbidden");
        }
        if (text.contains("@SpringBootTest") || text.contains("@WebMvcTest")
                || text.contains("@MockBean") || text.contains("@MockitoBean")) {
            violations.add("Spring context/slice annotations are forbidden for ServiceImpl unit tests");
        }
        if (text.contains("when(target.") || (text.contains("doReturn(") && text.contains(".when(target)"))
                || text.contains("spy(target)")) {
            violations.add("The class under test must not be stubbed or spied");
        }
        if (text.contains("verifyNoMoreInteractions(")) {
            violations.add("verifyNoMoreInteractions is brittle and forbidden");
        }
        if (text.contains("@Disabled") || text.contains("@Ignore")) {
            violations.add("Disabled generated tests are forbidden");
        }
    }
}
