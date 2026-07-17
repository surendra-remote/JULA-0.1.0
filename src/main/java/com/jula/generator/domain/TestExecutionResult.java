package com.jula.generator.domain;

import java.nio.file.Path;
import java.util.List;

public record TestExecutionResult(
        boolean commandSucceeded,
        int tests,
        int failures,
        int errors,
        int skipped,
        List<String> failureMessages,
        String stdout,
        String stderr,
        Path reportFile) {

    public TestExecutionResult {
        failureMessages = List.copyOf(failureMessages);
    }

    public boolean exactlyOnePassingTest() {
        return commandSucceeded && tests == 1 && failures == 0 && errors == 0 && skipped == 0;
    }
}
