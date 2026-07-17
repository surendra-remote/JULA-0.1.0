package com.jula.generator.generation;

import com.jula.generator.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CandidateAssemblerTest {
    @Test
    void assemblesMockitoExtensionClassWithOneCutAndCollaborators() {
        String source = new CandidateAssembler().assemble(TestFixtures.sourceClass(), "SampleServiceJulaTest",
                List.of("@Test\nvoid works() { verifyNoInteractions(repository); }"));
        assertTrue(source.contains("@ExtendWith(MockitoExtension.class)"));
        assertTrue(source.contains("@Mock\n    private Repository repository"));
        assertTrue(source.contains("@InjectMocks\n    private SampleService target"));
        assertEquals(1, count(source, "@Test"));
    }

    private int count(String text, String value) {
        return text.split(java.util.regex.Pattern.quote(value), -1).length - 1;
    }
}
