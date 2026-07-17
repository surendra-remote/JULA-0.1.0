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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class ClasspathResolver {
    private final ProcessExecutor processExecutor;
    private final MavenCommandFactory commandFactory;
    private final JulaProperties properties;

    public ClasspathResolver(ProcessExecutor processExecutor, MavenCommandFactory commandFactory, JulaProperties properties) {
        this.processExecutor = processExecutor;
        this.commandFactory = commandFactory;
        this.properties = properties;
    }

    public List<Path> resolve(MavenModule module, GenerationRequest request, Path runDirectory) {
        Path output = runDirectory.resolve("classpath.txt").toAbsolutePath();
        List<String> command = new ArrayList<>(commandFactory.baseCommand(module, request));
        command.add("dependency:build-classpath");
        command.add("-DincludeScope=test");
        command.add("-Dmdep.outputAbsoluteArtifactFilename=true");
        command.add("-Dmdep.outputFile=" + output);
        ProcessResult result = processExecutor.execute(command, module.repositoryRoot(), properties.maven().timeout());
        if (!result.succeeded() || !Files.isRegularFile(output)) {
            throw new PipelineException(FailureCode.CLASSPATH_RESOLUTION_FAILED,
                    PipelineStage.COMPILE_GATE,
                    "Maven test classpath resolution failed: " + result.combinedOutput());
        }
        try {
            Set<Path> entries = new LinkedHashSet<>();
            entries.add(module.mainClassesDirectory());
            entries.add(module.testClassesDirectory());
            String text = Files.readString(output).trim();
            if (!text.isEmpty()) {
                for (String item : text.split(java.util.regex.Pattern.quote(System.getProperty("path.separator")))) {
                    if (!item.isBlank()) entries.add(Path.of(item.trim()));
                }
            }
            return List.copyOf(entries);
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.CLASSPATH_RESOLUTION_FAILED,
                    PipelineStage.COMPILE_GATE, "Unable to read Maven classpath", ex);
        }
    }
}
