package com.jula.generator.source;

import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.MethodMetric;
import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FocalContextBuilderTest {
    @TempDir Path temp;

    @Test
    void includesReachableHelpersAndReferencedProjectTypes() throws Exception {
        Path src = temp.resolve("src/main/java/example");
        Files.createDirectories(src);
        Path service = src.resolve("Service.java");
        Files.writeString(service, """
                package example;
                public class Service {
                    private final Repository repository;
                    public Service(Repository repository) { this.repository = repository; }
                    public Response process(Request request) { return helper(request); }
                    private Response helper(Request request) { return new Response(); }
                }
                """);
        Files.writeString(src.resolve("Request.java"), "package example; public class Request { public String getId(){return null;} }");
        Files.writeString(src.resolve("Response.java"), "package example; public class Response { public String getCode(){return null;} }");
        Files.writeString(src.resolve("Repository.java"), "package example; public interface Repository { Response find(String id); }");
        var analyzer = new JavaSourceAnalyzer(new BranchObjectiveExtractor());
        var target = analyzer.analyze(service);
        var module = new MavenModule("x", temp, temp, temp.resolve("pom.xml"),
                List.of(temp.resolve("src/main/java")), List.of(), temp.resolve("target/classes"), temp.resolve("target/test-classes"));
        var index = new ProjectSourceIndex(analyzer).build(module);
        var method = target.publicInstanceMethods().get(0);
        var context = new FocalContextBuilder(TestFixtures.properties()).build(target, method, index,
                new MethodMetric("process", "", 1, 1, 5, 0, 1, 1, 1),
                CoverageSnapshot.empty(target.fqcn()), "");
        assertTrue(context.helperMethods().stream().anyMatch(m -> m.name().equals("helper")));
        assertTrue(context.relatedTypes().stream().anyMatch(t -> t.fqcn().equals("example.Request")));
        assertTrue(context.relatedTypes().stream().anyMatch(t -> t.fqcn().equals("example.Response")));
        assertTrue(context.relatedTypes().stream().anyMatch(t -> t.fqcn().equals("example.Repository")));
    }
    @Test
    void synthesizesLombokAccessorsAndBuilderContracts() throws Exception {
        Path src = temp.resolve("src/main/java/example2");
        Files.createDirectories(src);
        Path dto = src.resolve("Response.java");
        Files.writeString(dto, """
                package example2;
                @Data @Builder @NoArgsConstructor
                public class Response { private String code; private boolean success; }
                """);
        var analyzer = new JavaSourceAnalyzer(new BranchObjectiveExtractor());
        var model = analyzer.analyze(dto);
        var module = new MavenModule("x", temp, temp, temp.resolve("pom.xml"),
                List.of(temp.resolve("src/main/java")), List.of(), temp.resolve("target/classes"), temp.resolve("target/test-classes"));
        var index = new ProjectSourceIndex(analyzer).build(module);
        var methods = new java.util.LinkedHashSet<String>();
        // Exercise the public context contract through a small consumer class.
        Path service = src.resolve("Service.java");
        Files.writeString(service, "package example2; public class Service { public Response run(){ return Response.builder().code(\"OK\").build(); } }");
        var target = analyzer.analyze(service);
        var context = new FocalContextBuilder(TestFixtures.properties()).build(target,
                target.publicInstanceMethods().get(0), index,
                new MethodMetric("run", "", 1, 1, 5, 0, 1, 1, 1), CoverageSnapshot.empty(target.fqcn()), "");
        var summary = context.relatedTypes().stream().filter(t -> t.fqcn().equals("example2.Response")).findFirst().orElseThrow();
        assertTrue(summary.publicMethods().stream().anyMatch(v -> v.contains("getCode")));
        assertTrue(summary.publicMethods().stream().anyMatch(v -> v.contains("isSuccess")));
        assertTrue(summary.publicMethods().stream().anyMatch(v -> v.contains("builder")));
        assertTrue(model.constructors().stream().anyMatch(v -> v.contains("Response()")));
    }

}
