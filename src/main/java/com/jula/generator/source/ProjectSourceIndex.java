package com.jula.generator.source;

import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.SourceClassModel;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Component
public class ProjectSourceIndex {
    private static final Pattern PACKAGE = Pattern.compile("(?m)^\\s*package\\s+([A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)*)\\s*;");

    private final JavaSourceAnalyzer analyzer;

    public ProjectSourceIndex(JavaSourceAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    public Index build(MavenModule module) {
        Map<String, Path> byFqcn = new LinkedHashMap<>();
        Map<String, List<Path>> bySimple = new LinkedHashMap<>();
        for (Path root : module.mainSourceRoots()) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> stream = Files.walk(root)) {
                stream.filter(path -> path.toString().endsWith(".java"))
                        .filter(path -> !path.getFileName().toString().equals("package-info.java"))
                        .forEach(path -> indexPath(path, byFqcn, bySimple));
            } catch (Exception ignored) {
                // A missing optional source root must not block the focal class.
            }
        }
        return new Index(byFqcn, bySimple, new LinkedHashMap<>());
    }

    private void indexPath(Path path, Map<String, Path> byFqcn, Map<String, List<Path>> bySimple) {
        String simple = path.getFileName().toString().replaceFirst("\\.java$", "");
        bySimple.computeIfAbsent(simple, ignored -> new ArrayList<>()).add(path);
        try {
            String prefix = Files.readString(path);
            Matcher matcher = PACKAGE.matcher(prefix);
            String fqcn = matcher.find() ? matcher.group(1) + "." + simple : simple;
            byFqcn.putIfAbsent(fqcn, path);
        } catch (Exception ignored) {
            // The analyzer will report malformed Java when the type is actually requested.
        }
    }

    public final class Index {
        private final Map<String, Path> byFqcn;
        private final Map<String, List<Path>> bySimple;
        private final Map<Path, SourceClassModel> cache;

        private Index(Map<String, Path> byFqcn,
                      Map<String, List<Path>> bySimple,
                      Map<Path, SourceClassModel> cache) {
            this.byFqcn = byFqcn;
            this.bySimple = bySimple;
            this.cache = cache;
        }

        public Optional<SourceClassModel> find(String typeName) {
            String clean = normalize(typeName);
            if (clean.isBlank()) return Optional.empty();
            Path path = clean.contains(".") ? byFqcn.get(clean) : uniqueSimple(clean);
            if (path == null) return Optional.empty();
            if (cache.containsKey(path)) return Optional.ofNullable(cache.get(path));
            try {
                SourceClassModel model = analyzer.analyze(path);
                cache.put(path, model);
                return Optional.of(model);
            } catch (RuntimeException ex) {
                cache.put(path, null);
                return Optional.empty();
            }
        }

        public int indexedTypes() {
            return byFqcn.size();
        }

        private Path uniqueSimple(String simple) {
            List<Path> paths = bySimple.get(simple);
            return paths != null && paths.size() == 1 ? paths.get(0) : null;
        }

        private String normalize(String value) {
            String clean = value == null ? "" : value.trim();
            clean = clean.replace("? extends ", "").replace("? super ", "");
            clean = clean.replaceAll("<.*>", "").replace("[]", "").trim();
            return clean;
        }
    }
}
