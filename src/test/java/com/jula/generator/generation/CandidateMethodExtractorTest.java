package com.jula.generator.generation;

import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.PipelineException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CandidateMethodExtractorTest {
    private final CandidateMethodExtractor extractor = new CandidateMethodExtractor();

    @Test
    void extractsOneRawTestMethodFromMarkdownFence() {
        var result = extractor.extract("""
                ```java
                @Test
                void works() { assertTrue(true); }
                ```
                """);
        assertEquals("works", result.methodName());
        assertTrue(result.source().contains("@Test"));
    }

    @Test
    void rejectsMultipleTestMethodsForOneScenario() {
        PipelineException ex = assertThrows(PipelineException.class, () -> extractor.extract("""
                class X {
                    @Test void one() {}
                    @Test void two() {}
                }
                """));
        assertEquals(FailureCode.MULTIPLE_TEST_METHODS_RETURNED, ex.code());
    }
}
