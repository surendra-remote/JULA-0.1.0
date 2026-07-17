package com.jula.generator.generation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestSmellDetectorTest {
    private final TestSmellDetector detector = new TestSmellDetector();

    @Test
    void acceptsMeaningfulStateAndInteractionAssertions() {
        var violations = detector.detect("""
                @Test
                void returnsFailure() {
                    Response result = target.process("A");
                    assertFalse(result.isSuccess());
                    verify(repository).find("A");
                }
                """);
        assertTrue(violations.isEmpty(), violations.toString());
    }

    @Test
    void rejectsKnownTestSmells() {
        var violations = detector.detect("""
                @Test
                void smells() throws Exception {
                    lenient().when(repository.find(any())).thenReturn(null);
                    Thread.sleep(1);
                    assertNotNull(target.process("A"));
                }
                """);
        assertTrue(violations.stream().anyMatch(v -> v.contains("lenient")));
        assertTrue(violations.stream().anyMatch(v -> v.contains("Thread.sleep")));
        assertTrue(violations.stream().anyMatch(v -> v.contains("assertNotNull/assertDoesNotThrow-only")));
    }
}
