package com.jula.generator.domain;

import java.nio.file.Path;
import java.util.List;

public record MavenModule(
        String artifactId,
        Path repositoryRoot,
        Path moduleRoot,
        Path pomFile,
        List<Path> mainSourceRoots,
        List<Path> testSourceRoots,
        Path mainClassesDirectory,
        Path testClassesDirectory) {

    public MavenModule {
        mainSourceRoots = List.copyOf(mainSourceRoots);
        testSourceRoots = List.copyOf(testSourceRoots);
    }

    public boolean isRepositoryRootModule() {
        return repositoryRoot.toAbsolutePath().normalize()
                .equals(moduleRoot.toAbsolutePath().normalize());
    }
}
