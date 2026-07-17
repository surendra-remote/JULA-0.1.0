package com.jula.generator.domain;

import java.nio.file.Path;
import java.util.List;

public record GenerationRequest(
        Path repositoryPath,
        Path targetSource,
        String module,
        String methodFilter,
        double coverageTarget,
        int maxCandidatesPerMethod,
        int maxRepairs,
        Path reportDirectory,
        Path mavenSettings,
        Path localRepository,
        List<String> extraMavenArguments,
        boolean dryRun,
        boolean coverageEnabled,
        boolean overwrite) {

    public GenerationRequest {
        extraMavenArguments = List.copyOf(extraMavenArguments);
    }
}
