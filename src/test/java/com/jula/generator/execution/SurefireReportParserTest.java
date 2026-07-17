package com.jula.generator.execution;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SurefireReportParserTest {
    @TempDir Path temp;

    @Test
    void parsesExactTestCountsAndFailureMessages() throws Exception {
        Path report = temp.resolve("TEST-example.SampleServiceJulaTest.xml");
        Files.writeString(report, """
                <testsuite tests="1" failures="1" errors="0" skipped="0">
                  <testcase name="fails"><failure message="expected true but was false">stack</failure></testcase>
                </testsuite>
                """);
        var result = new SurefireReportParser().parse(temp, "example.SampleServiceJulaTest", false, "out", "err");
        assertEquals(1, result.tests());
        assertEquals(1, result.failures());
        assertTrue(result.failureMessages().get(0).contains("expected true"));
        assertFalse(result.exactlyOnePassingTest());
    }
}
