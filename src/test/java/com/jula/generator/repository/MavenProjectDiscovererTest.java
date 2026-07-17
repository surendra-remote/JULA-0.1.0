package com.jula.generator.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MavenProjectDiscovererTest {
    @TempDir Path temp;

    @Test
    void selectsDeepestModuleAndUsesProjectArtifactIdNotParentArtifactId() throws Exception {
        Files.writeString(temp.resolve("pom.xml"), "<project><artifactId>parent</artifactId></project>");
        Path module = temp.resolve("service");
        Files.createDirectories(module.resolve("src/main/java/example"));
        Files.writeString(module.resolve("pom.xml"), """
                <project><parent><artifactId>parent</artifactId></parent><artifactId>real-service</artifactId></project>
                """);
        Path target = module.resolve("src/main/java/example/Service.java");
        Files.writeString(target, "package example; class Service {}");
        var result = new MavenProjectDiscoverer().discover(temp, target, null);
        assertEquals("real-service", result.artifactId());
        assertEquals(module.toAbsolutePath().normalize(), result.moduleRoot());
    }
}
