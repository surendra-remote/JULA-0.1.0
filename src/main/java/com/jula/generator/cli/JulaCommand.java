package com.jula.generator.cli;

import picocli.CommandLine.Command;
import picocli.CommandLine.Spec;
import picocli.CommandLine.Model.CommandSpec;

@Command(name = "jula", mixinStandardHelpOptions = true, version = "JULA 0.1.0",
        description = "JULA - coverage-guided JUnit AI Library")
public class JulaCommand implements Runnable {
    @Spec
    CommandSpec spec;

    @Override
    public void run() {
        spec.commandLine().usage(System.out);
    }
}
