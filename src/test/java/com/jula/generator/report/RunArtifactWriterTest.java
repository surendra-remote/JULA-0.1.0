package com.jula.generator.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.RunReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RunArtifactWriterTest {
    @TempDir Path temp;

    @Test
    void writesLosslessJsonAndReadableSummary() throws Exception {
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        RunArtifactWriter writer = new RunArtifactWriter(mapper);
        var run = writer.create(temp);
        RunReport report = new RunReport(run.id(), Instant.now(), Instant.now(), "SUCCESS", temp,
                Path.of("Service.java"), "example.Service", "service", Path.of("ServiceJulaTest.java"),
                CoverageSnapshot.empty("example.Service"), 1, 1, 10, List.of(), List.of("ok"), List.of());
        writer.writeReport(run, report);
        assertTrue(Files.isRegularFile(run.root().resolve("reports/run-report.json")));
        String summary = Files.readString(run.root().resolve("reports/run-summary.md"));
        assertTrue(summary.contains("Status: **SUCCESS**"));
        assertTrue(summary.contains("Accepted tests: **1**"));
    }
}
