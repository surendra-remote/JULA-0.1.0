package com.jula.generator.process;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProcessExecutorTest {

    private static final String FIXTURE_MAIN_CLASS = ProcessTestFixture.class.getName();

    @TempDir
    Path temp;

    @Test
    void capturesOutputAndExitCode() throws URISyntaxException {
        ProcessResult result = new ProcessExecutor().execute(
                fixtureCommand("print"), temp, Duration.ofSeconds(5));

        assertTrue(result.succeeded());
        assertEquals("hello", result.stdout());
        assertFalse(result.timedOut());
    }

    @Test
    void marksTimeout() throws URISyntaxException {
        ProcessResult result = new ProcessExecutor().execute(
                fixtureCommand("sleep"), temp, Duration.ofMillis(100));

        assertTrue(result.timedOut());
        assertEquals(-1, result.exitCode());
    }

    private List<String> fixtureCommand(String mode) throws URISyntaxException {
        return List.of(
                javaExecutable().toString(),
                "-cp",
                testClassesDirectory().toString(),
                FIXTURE_MAIN_CLASS,
                mode);
    }

    private Path javaExecutable() {
        boolean windows = System.getProperty("os.name", "")
                .toLowerCase()
                .contains("win");
        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java");
    }

    private Path testClassesDirectory() throws URISyntaxException {
        return Path.of(ProcessExecutorTest.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
    }
}
