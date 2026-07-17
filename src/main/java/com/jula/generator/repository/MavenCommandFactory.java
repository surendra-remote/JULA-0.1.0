package com.jula.generator.repository;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MavenModule;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class MavenCommandFactory {
    private final JulaProperties properties;

    public MavenCommandFactory(JulaProperties properties) {
        this.properties = properties;
    }

    public List<String> baseCommand(MavenModule module, GenerationRequest request) {
        List<String> command = new ArrayList<>();
        command.add(resolveExecutable(module.repositoryRoot()));
        command.add("-B");
        command.add("-ntp");
        if (request.mavenSettings() != null) {
            command.add("-s");
            command.add(request.mavenSettings().toString());
        }
        if (request.localRepository() != null) {
            command.add("-Dmaven.repo.local=" + request.localRepository());
        }
        command.addAll(request.extraMavenArguments());
        if (!module.isRepositoryRootModule()) {
            command.add("-pl");
            command.add(":" + module.artifactId());
            command.add("-am");
        }
        return command;
    }

    private String resolveExecutable(Path repositoryRoot) {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        Path wrapper = repositoryRoot.resolve(windows ? "mvnw.cmd" : "mvnw");
        if (Files.isRegularFile(wrapper)) return wrapper.toAbsolutePath().toString();
        return properties.maven().executable();
    }
}
