package com.jula.generator.support;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.BranchObjective;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.FieldModel;
import com.jula.generator.domain.FocalContext;
import com.jula.generator.domain.MethodMetric;
import com.jula.generator.domain.MethodParameterModel;
import com.jula.generator.domain.SourceClassModel;
import com.jula.generator.domain.SourceMethodModel;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TestFixtures {
    private TestFixtures() { }

    public static JulaProperties properties() {
        return new JulaProperties(
                new JulaProperties.Maven("mvn", Duration.ofMinutes(2)),
                new JulaProperties.Llm("stub", "https://example.invalid", "", "", "model",
                        4000, 0.0, Duration.ofSeconds(30), 1, null),
                new JulaProperties.Generation(50.0, 20, 2, 3, 30,
                        60000, "0.8.13", true));
    }

    public static SourceMethodModel method() {
        return new SourceMethodModel(
                "process(String)", "process", "public Response process(String id)", "Response",
                List.of(new MethodParameterModel("id", "String")), Set.of("public"), List.of(),
                10, 20,
                "public Response process(String id) { if (id == null) return null; return new Response(id); }",
                Set.of(), Set.of("Response", "String"),
                List.of(new BranchObjective("IF-1", "IF", "id == null", "TRUE", 11, 11, "return null;"),
                        new BranchObjective("IF-2", "IF", "id == null", "FALSE", 11, 11, "if (id == null)")));
    }

    public static SourceClassModel sourceClass() {
        SourceMethodModel method = method();
        return new SourceClassModel(Path.of("SampleService.java"), "example", "SampleService",
                "example.SampleService", "class", Set.of("public"), List.of("Service"),
                List.of("import example.Response;", "import example.Repository;"),
                List.of(new FieldModel("repository", "Repository", Set.of("private", "final"),
                        List.of(), true, false, false, "")),
                List.of(method), List.of("public SampleService(Repository repository)"),
                "class SampleService {}", Map.of(method.id(), method));
    }

    public static FocalContext focalContext() {
        SourceClassModel target = sourceClass();
        return new FocalContext(target, method(), List.of(), target.collaborators(),
                List.of(new FocalContext.TypeSummary("example.Response", "class", List.of("Response(String id)"),
                        List.of("public String getId()"), List.of("String id"))),
                new MethodMetric("process", "(Ljava/lang/String;)Lexample/Response;", 10, 20,
                        25, 2, 2, 8, 1), CoverageSnapshot.empty(target.fqcn()), "");
    }
}
