package com.jula.generator.generation;

import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import com.jula.generator.domain.SourceClassModel;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class TestSourceWorkspace {

    public Path testPath(MavenModule module, SourceClassModel target, String testClassName) {
        Path root = module.moduleRoot().resolve("src/test/java");
        Path packagePath = target.packageName().isBlank()
                ? root : root.resolve(target.packageName().replace('.', '/'));
        return packagePath.resolve(testClassName + ".java");
    }

    public Path write(Path path, String source) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, source);
            return path;
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.IO_FAILED, PipelineStage.CANDIDATE_COMPILATION,
                    "Unable to write generated test " + path, ex);
        }
    }

    public void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // Preserve execution evidence if deletion is blocked by the OS.
        }
    }
}
