package com.jula.generator.cli;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;
import picocli.CommandLine;

@Component
public class JulaCliRunner implements ApplicationRunner, ExitCodeGenerator {
    private final JulaCommand rootCommand;
    private final GenerateCommand generateCommand;
    private volatile int exitCode;

    public JulaCliRunner(JulaCommand rootCommand, GenerateCommand generateCommand) {
        this.rootCommand = rootCommand;
        this.generateCommand = generateCommand;
    }

    @Override
    public void run(ApplicationArguments args) {
        CommandLine commandLine = new CommandLine(rootCommand);
        commandLine.addSubcommand("generate", generateCommand);
        exitCode = commandLine.execute(args.getSourceArgs());
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
