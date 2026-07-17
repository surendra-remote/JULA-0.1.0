package com.jula.generator.process;

import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Component
public class ProcessExecutor {

    public ProcessResult execute(List<String> command, Path workingDirectory, Duration timeout) {
        Instant start = Instant.now();
        ProcessBuilder builder = new ProcessBuilder(new ArrayList<>(command));
        builder.directory(workingDirectory.toFile());
        builder.redirectErrorStream(false);
        try {
            Process process = builder.start();
            CompletableFuture<String> stdout = CompletableFuture.supplyAsync(
                    () -> read(process.getInputStream()));
            CompletableFuture<String> stderr = CompletableFuture.supplyAsync(
                    () -> read(process.getErrorStream()));
            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor(10, TimeUnit.SECONDS);
            }
            String out = stdout.get(30, TimeUnit.SECONDS);
            String err = stderr.get(30, TimeUnit.SECONDS);
            return new ProcessResult(command, finished ? process.exitValue() : -1,
                    out, err, Duration.between(start, Instant.now()), !finished);
        } catch (Exception ex) {
            throw new PipelineException(
                    FailureCode.IO_FAILED,
                    PipelineStage.INITIALIZATION,
                    "Unable to execute process: " + String.join(" ", command),
                    ex,
                    Map.of("workingDirectory", workingDirectory.toString()));
        }
    }

    private String read(java.io.InputStream stream) {
        try (stream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "<stream read failed: " + ex.getMessage() + ">";
        }
    }
}
