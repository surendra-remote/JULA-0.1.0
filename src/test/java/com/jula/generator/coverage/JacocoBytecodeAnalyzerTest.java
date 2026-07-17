package com.jula.generator.coverage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JacocoBytecodeAnalyzerTest {
    @TempDir Path temp;

    @Test
    void readsInstructionBranchAndComplexityTotalsFromCompiledBytecode() throws Exception {
        Path source = temp.resolve("Example.java");
        Files.writeString(source, """
                public class Example {
                    public int classify(int value) {
                        if (value > 0) return 1;
                        return 0;
                    }
                }
                """);
        int exit = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-g", "-d", temp.toString(), source.toString());
        assertEquals(0, exit);
        var metrics = new JacocoBytecodeAnalyzer().analyze(temp.resolve("Example.class"));
        var classify = metrics.stream().filter(m -> m.methodName().equals("classify")).findFirst().orElseThrow();
        assertTrue(classify.instructions() > 0);
        assertEquals(2, classify.branches());
        assertEquals(2, classify.complexity());
    }
}
