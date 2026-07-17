package com.jula.generator.execution;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.process.ProcessExecutor;
import com.jula.generator.process.ProcessResult;
import com.jula.generator.repository.MavenCommandFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class CandidateCompiler {
    private final ProcessExecutor processExecutor;
    private final MavenCommandFactory commandFactory;
    private final JulaProperties properties;

    public CandidateCompiler(ProcessExecutor processExecutor, MavenCommandFactory commandFactory,
                             JulaProperties properties) {
        this.processExecutor = processExecutor;
        this.commandFactory = commandFactory;
        this.properties = properties;
    }

    public CompilationResult compile(MavenModule module, GenerationRequest request) {
        List<String> command = new ArrayList<>(commandFactory.baseCommand(module, request));
        command.add("-DskipTests");
        command.add("test-compile");
        ProcessResult result = processExecutor.execute(command, module.repositoryRoot(), properties.maven().timeout());
        return new CompilationResult(result.succeeded(), parseErrors(result.combinedOutput()), result);
    }

    private List<String> parseErrors(String output) {
        if (output == null || output.isBlank()) return List.of();
        List<String> lines = output.lines().filter(line ->
                line.contains("[ERROR]") || line.matches(".*\\.java:\\[?\\d+.*")
                        || line.contains("cannot find symbol") || line.contains("incompatible types")
                        || line.contains("reference to") && line.contains("is ambiguous"))
                .limit(80).toList();
        if (lines.isEmpty()) {
            return output.lines().skip(Math.max(0, output.lines().count() - 60)).toList();
        }
        return lines;
    }

    public record CompilationResult(boolean succeeded, List<String> errors, ProcessResult process) {
        public CompilationResult { errors = List.copyOf(errors); }
    }
}
