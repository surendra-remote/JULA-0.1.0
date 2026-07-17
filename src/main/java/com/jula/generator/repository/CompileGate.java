package com.jula.generator.repository;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import com.jula.generator.process.ProcessExecutor;
import com.jula.generator.process.ProcessResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class CompileGate {
    private final ProcessExecutor processExecutor;
    private final MavenCommandFactory commandFactory;
    private final JulaProperties properties;

    public CompileGate(ProcessExecutor processExecutor, MavenCommandFactory commandFactory, JulaProperties properties) {
        this.processExecutor = processExecutor;
        this.commandFactory = commandFactory;
        this.properties = properties;
    }

    public ProcessResult verify(MavenModule module, GenerationRequest request) {
        List<String> command = new ArrayList<>(commandFactory.baseCommand(module, request));
        command.add("-DskipTests");
        command.add("test-compile");
        ProcessResult result = processExecutor.execute(command, module.repositoryRoot(), properties.maven().timeout());
        if (!result.succeeded()) {
            throw new PipelineException(
                    FailureCode.REPOSITORY_COMPILE_FAILED,
                    PipelineStage.COMPILE_GATE,
                    "The target repository must compile before JULA generates tests",
                    null,
                    Map.of("exitCode", result.exitCode(), "output", tail(result.combinedOutput(), 12000)));
        }
        return result;
    }

    private String tail(String value, int max) {
        if (value == null || value.length() <= max) return value == null ? "" : value;
        return value.substring(value.length() - max);
    }
}
