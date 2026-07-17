package com.jula.generator.generation;

import com.jula.generator.domain.FieldModel;
import com.jula.generator.domain.SourceClassModel;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class CandidateAssembler {

    public String assemble(SourceClassModel target, String testClassName, List<String> testMethods) {
        StringBuilder out = new StringBuilder();
        if (!target.packageName().isBlank()) {
            out.append("package ").append(target.packageName()).append(";\n\n");
        }
        Set<String> imports = new LinkedHashSet<>();
        imports.add("import org.junit.jupiter.api.Test;");
        imports.add("import org.junit.jupiter.api.BeforeEach;");
        imports.add("import org.junit.jupiter.api.extension.ExtendWith;");
        imports.add("import org.mockito.ArgumentCaptor;");
        imports.add("import org.mockito.InjectMocks;");
        imports.add("import org.mockito.Mock;");
        imports.add("import org.mockito.junit.jupiter.MockitoExtension;");
        if (target.fields().stream().anyMatch(FieldModel::configurationValue)) {
            imports.add("import org.springframework.test.util.ReflectionTestUtils;");
        }
        imports.add("import java.io.*;");
        imports.add("import java.math.*;");
        imports.add("import java.nio.file.*;");
        imports.add("import java.time.*;");
        imports.add("import java.util.*;");
        imports.add("import static org.junit.jupiter.api.Assertions.*;");
        imports.add("import static org.mockito.ArgumentMatchers.*;");
        imports.add("import static org.mockito.Mockito.*;");
        target.imports().stream()
                .filter(value -> !value.contains("org.springframework.stereotype"))
                .filter(value -> !value.contains("lombok."))
                .map(value -> value.endsWith(";") ? value : value + ";")
                .forEach(imports::add);
        imports.forEach(value -> out.append(value).append('\n'));
        out.append("\n@ExtendWith(MockitoExtension.class)\n")
                .append("class ").append(testClassName).append(" {\n\n");
        for (FieldModel field : target.collaborators()) {
            out.append("    @Mock\n    private ").append(field.type()).append(' ')
                    .append(field.name()).append(";\n\n");
        }
        out.append("    @InjectMocks\n    private ").append(target.className()).append(" target;\n\n");
        for (String method : testMethods) {
            out.append(indent(method, 4)).append("\n\n");
        }
        out.append("}\n");
        return out.toString();
    }

    private String indent(String value, int spaces) {
        String prefix = " ".repeat(spaces);
        return value.lines().map(line -> prefix + line).reduce((a, b) -> a + "\n" + b).orElse("");
    }
}
