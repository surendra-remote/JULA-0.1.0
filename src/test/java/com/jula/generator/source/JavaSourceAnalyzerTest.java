package com.jula.generator.source;

import com.jula.generator.domain.SourceClassModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JavaSourceAnalyzerTest {
    @TempDir Path temp;

    @Test
    void extractsThinFocalFactsWithoutCreatingRegistryObligations() throws Exception {
        Path source = temp.resolve("PremiumService.java");
        Files.writeString(source, """
                package sample;
                import java.util.List;
                class PremiumService {
                    private final PremiumClient client;
                    private final Formatter formatter = new Formatter();
                    private static final Logger LOGGER = null;
                    PremiumService(PremiumClient client) { this.client = client; }
                    public GetPremiumResponse getPremiumResponse(PremiumRequest request) {
                        RatingParam param = buildRatingRequest(request);
                        if (request == null) return null;
                        for (Item item : request.getItems()) { client.rate(item); }
                        return GetPremiumResponse.builder().build();
                    }
                    private RatingParam buildRatingRequest(PremiumRequest request) { return new RatingParam(); }
                }
                """);
        JavaSourceAnalyzer analyzer = new JavaSourceAnalyzer(new BranchObjectiveExtractor());
        SourceClassModel model = analyzer.analyze(source);

        assertEquals("sample.PremiumService", model.fqcn());
        assertEquals(1, model.collaborators().size());
        assertEquals("client", model.collaborators().get(0).name());
        assertTrue(model.fields().stream().filter(f -> f.name().equals("formatter")).findFirst().orElseThrow().productionInitialized());
        var method = model.publicInstanceMethods().get(0);
        assertTrue(method.referencedTypeNames().contains("GetPremiumResponse"));
        assertTrue(method.referencedTypeNames().contains("RatingParam"));
        assertTrue(method.branchObjectives().stream().anyMatch(b -> b.kind().equals("IF")));
        assertTrue(method.branchObjectives().stream().anyMatch(b -> b.kind().equals("FOREACH") && b.desiredOutcome().equals("BODY")));
        assertTrue(method.branchObjectives().stream().anyMatch(b -> b.kind().equals("FOREACH") && b.desiredOutcome().equals("SKIP")));
    }
}
