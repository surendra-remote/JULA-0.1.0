package com.jula.generator.repository;

import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MavenCommandFactoryTest {
    @TempDir Path temp;

    @Test
    void prefersRepositoryWrapperAndScopesNestedModule() throws Exception {
        Path wrapper = temp.resolve(System.getProperty("os.name").toLowerCase().contains("win") ? "mvnw.cmd" : "mvnw");
        Files.writeString(wrapper, "");
        Path moduleRoot = temp.resolve("service");
        Files.createDirectories(moduleRoot);
        MavenModule module = new MavenModule("service-artifact", temp, moduleRoot, moduleRoot.resolve("pom.xml"),
                List.of(), List.of(), moduleRoot.resolve("target/classes"), moduleRoot.resolve("target/test-classes"));
        GenerationRequest request = new GenerationRequest(temp, Path.of("A.java"), null, null, 50, 0, 1,
                temp.resolve("runs"), null, null, List.of("-DskipITs"), true, false, true);
        var command = new MavenCommandFactory(TestFixtures.properties()).baseCommand(module, request);
        assertEquals(wrapper.toAbsolutePath().toString(), command.get(0));
        assertTrue(command.contains("-pl"));
        assertTrue(command.contains(":service-artifact"));
        assertTrue(command.contains("-DskipITs"));
    }
}
