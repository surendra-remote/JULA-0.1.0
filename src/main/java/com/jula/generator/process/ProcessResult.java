package com.jula.generator.process;

import java.time.Duration;
import java.util.List;

public record ProcessResult(
        List<String> command,
        int exitCode,
        String stdout,
        String stderr,
        Duration duration,
        boolean timedOut) {

    public ProcessResult {
        command = List.copyOf(command);
    }

    public boolean succeeded() {
        return !timedOut && exitCode == 0;
    }

    public String combinedOutput() {
        if (stderr == null || stderr.isBlank()) return stdout == null ? "" : stdout;
        if (stdout == null || stdout.isBlank()) return stderr;
        return stdout + System.lineSeparator() + stderr;
    }
}
