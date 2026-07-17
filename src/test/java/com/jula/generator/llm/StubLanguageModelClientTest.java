package com.jula.generator.llm;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.LlmModels;
import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StubLanguageModelClientTest {
    @TempDir Path temp;

    @Test
    void returnsDeterministicResponseFromConfiguredFile() throws Exception {
        Path response = temp.resolve("response.java");
        Files.writeString(response, "@Test void generated() { verifyNoInteractions(repository); }");
        JulaProperties base = TestFixtures.properties();
        JulaProperties properties = new JulaProperties(base.maven(),
                new JulaProperties.Llm("stub", base.llm().baseUrl(), "", "", "model", 1000,
                        0.0, base.llm().timeout(), 0, response), base.generation());
        var result = new StubLanguageModelClient(properties).generate(
                new LlmModels.Request(List.of(new LlmModels.Message("user", "x")), 0.0, 1000, Map.of()));
        assertTrue(result.content().contains("generated"));
        assertEquals("stub", result.raw().get("provider"));
    }
}
