package com.jula.generator.generation;

import com.jula.generator.domain.MavenModule;
import com.jula.generator.source.BranchObjectiveExtractor;
import com.jula.generator.source.JavaSourceAnalyzer;
import com.jula.generator.source.ProjectSourceIndex;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CandidateValidatorTest {
    @TempDir Path temp;

    @Test
    void rejectsPrivateTargetCallsInventedAccessorsAndConcreteDtoMocks() throws Exception {
        Path root = temp;
        Path src = root.resolve("src/main/java/example");
        Files.createDirectories(src);
        Path targetPath = src.resolve("Service.java");
        Files.writeString(targetPath, """
                package example;
                public class Service {
                    public Response process(String id) { return helper(id); }
                    private Response helper(String id) { return new Response(); }
                }
                """);
        Files.writeString(src.resolve("Response.java"), """
                package example;
                public class Response { public String getCode() { return "X"; } }
                """);
        var analyzer = new JavaSourceAnalyzer(new BranchObjectiveExtractor());
        var target = analyzer.analyze(targetPath);
        var module = new MavenModule("x", root, root, root.resolve("pom.xml"),
                List.of(root.resolve("src/main/java")), List.of(),
                root.resolve("target/classes"), root.resolve("target/test-classes"));
        ProjectSourceIndex.Index index = new ProjectSourceIndex(analyzer).build(module);
        var validator = new CandidateValidator(new TestSmellDetector());

        var violations = validator.validate("""
                @Test
                void invalid() {
                    Response response = mock(Response.class);
                    target.helper("A");
                    assertEquals("X", response.getMissing());
                }
                """, target, index);
        assertTrue(violations.stream().anyMatch(v -> v.contains("Private target method")), violations.toString());
        assertTrue(violations.stream().anyMatch(v -> v.contains("not declared")), violations.toString());
        assertTrue(violations.stream().anyMatch(v -> v.contains("real objects")), violations.toString());
    }
}
