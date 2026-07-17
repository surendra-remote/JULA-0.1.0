package com.jula.generator.source;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.FocalContext;
import com.jula.generator.domain.MethodMetric;
import com.jula.generator.domain.SourceClassModel;
import com.jula.generator.domain.SourceMethodModel;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class FocalContextBuilder {
    private static final Set<String> PLATFORM_TYPES = Set.of(
            "void", "String", "Boolean", "Byte", "Short", "Integer", "Long", "Float", "Double",
            "Character", "Object", "Class", "BigDecimal", "BigInteger", "LocalDate", "LocalDateTime",
            "Instant", "Date", "List", "Set", "Map", "Collection", "Optional", "Stream", "Path", "File");

    private final JulaProperties properties;

    public FocalContextBuilder(JulaProperties properties) {
        this.properties = properties;
    }

    public FocalContext build(
            SourceClassModel target,
            SourceMethodModel method,
            ProjectSourceIndex.Index sourceIndex,
            MethodMetric metric,
            CoverageSnapshot coverage,
            String acceptedTests) {
        List<SourceMethodModel> helpers = helperClosure(target, method, properties.generation().helperDepth());
        Set<String> relatedTypeNames = new LinkedHashSet<>();
        addMethodTypes(relatedTypeNames, method);
        helpers.forEach(helper -> addMethodTypes(relatedTypeNames, helper));
        target.collaborators().forEach(field -> relatedTypeNames.add(field.type()));

        Map<String, String> imported = target.imports().stream()
                .map(value -> value.replace("import ", "").replace(";", "").strip())
                .filter(value -> !value.endsWith(".*"))
                .collect(Collectors.toMap(this::simpleName, Function.identity(), (a, b) -> a));

        List<FocalContext.TypeSummary> summaries = new ArrayList<>();
        Set<String> resolved = new LinkedHashSet<>();
        for (String raw : relatedTypeNames) {
            if (summaries.size() >= properties.generation().maxRelatedTypes()) break;
            String simple = simpleName(raw);
            if (simple.isBlank() || PLATFORM_TYPES.contains(simple) || !resolved.add(simple)) continue;
            String lookup = imported.getOrDefault(simple, raw);
            Optional<SourceClassModel> model = sourceIndex.find(lookup);
            if (model.isEmpty() && !lookup.equals(simple)) model = sourceIndex.find(simple);
            model.ifPresent(value -> summaries.add(summary(value)));
        }
        return new FocalContext(target, method, helpers, target.collaborators(), summaries,
                metric, coverage, acceptedTests);
    }

    private void addMethodTypes(Set<String> values, SourceMethodModel method) {
        values.add(method.returnType());
        method.parameters().forEach(parameter -> values.add(parameter.type()));
        values.addAll(method.referencedTypeNames());
    }

    private List<SourceMethodModel> helperClosure(SourceClassModel target, SourceMethodModel focal, int maxDepth) {
        List<SourceMethodModel> out = new ArrayList<>();
        Set<String> visited = new LinkedHashSet<>();
        ArrayDeque<Entry> queue = new ArrayDeque<>();
        queue.add(new Entry(focal, 0));
        while (!queue.isEmpty()) {
            Entry entry = queue.removeFirst();
            if (entry.depth >= maxDepth) continue;
            for (String called : entry.method.calledMethodNames()) {
                target.methods().stream().filter(method -> method.name().equals(called))
                        .filter(method -> !method.id().equals(focal.id()))
                        .forEach(method -> {
                            if (visited.add(method.id())) {
                                out.add(method);
                                queue.addLast(new Entry(method, entry.depth + 1));
                            }
                        });
            }
        }
        return out;
    }

    private FocalContext.TypeSummary summary(SourceClassModel model) {
        return new FocalContext.TypeSummary(
                model.fqcn(), model.kind(), model.constructors(),
                publicMethodContracts(model),
                model.fields().stream().map(field -> field.type() + " " + field.name()
                        + (field.initializer().isBlank() ? "" : " = " + field.initializer())).toList());
    }

    private List<String> publicMethodContracts(SourceClassModel model) {
        Set<String> methods = new LinkedHashSet<>();
        model.methods().stream().filter(SourceMethodModel::isPublic)
                .map(SourceMethodModel::signature).forEach(methods::add);
        boolean classGetter = hasAny(model.annotations(), "Data", "Getter", "Value");
        boolean classSetter = hasAny(model.annotations(), "Data", "Setter");
        for (var field : model.fields()) {
            if (field.modifiers().contains("static")) continue;
            String suffix = Character.toUpperCase(field.name().charAt(0)) + field.name().substring(1);
            if (classGetter || field.annotations().contains("Getter")) {
                String prefix = isBoolean(field.type()) ? "is" : "get";
                methods.add("public " + field.type() + " " + prefix + suffix + "() [Lombok-generated]");
            }
            if ((classSetter || field.annotations().contains("Setter")) && !field.modifiers().contains("final")) {
                methods.add("public void set" + suffix + "(" + field.type() + " " + field.name()
                        + ") [Lombok-generated]");
            }
        }
        if (model.kind().equals("record")) {
            model.fields().stream().filter(field -> !field.modifiers().contains("static"))
                    .forEach(field -> methods.add("public " + field.type() + " " + field.name()
                            + "() [record accessor]"));
        }
        if (model.annotations().contains("Builder")) {
            methods.add("public static " + model.className() + "Builder builder() [Lombok-generated]");
            model.fields().stream().filter(field -> !field.modifiers().contains("static"))
                    .forEach(field -> methods.add(model.className() + "Builder " + field.name()
                            + "(" + field.type() + ") [Lombok-generated]"));
            methods.add("public " + model.className() + " build() [Lombok-generated builder]");
        }
        return List.copyOf(methods);
    }

    private boolean hasAny(List<String> values, String... candidates) {
        for (String candidate : candidates) if (values.contains(candidate)) return true;
        return false;
    }

    private boolean isBoolean(String type) {
        return type.equals("boolean") || type.equals("Boolean") || type.equals("java.lang.Boolean");
    }

    private String simpleName(String value) {
        String clean = value == null ? "" : value.replaceAll("<.*>", "").replace("[]", "").trim();
        int dot = clean.lastIndexOf('.');
        return dot >= 0 ? clean.substring(dot + 1) : clean;
    }

    private record Entry(SourceMethodModel method, int depth) { }
}
