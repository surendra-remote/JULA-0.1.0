package com.jula.generator.coverage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JacocoXmlParserTest {
    @TempDir Path temp;

    @Test
    void parsesClassCountersAndUncoveredLineDetails() throws Exception {
        Path xml = temp.resolve("jacoco.xml");
        Files.writeString(xml, """
                <report name="x"><package name="example"><class name="example/SampleService" sourcefilename="SampleService.java">
                  <counter type="INSTRUCTION" missed="8" covered="12"/>
                  <counter type="BRANCH" missed="2" covered="4"/>
                  <counter type="LINE" missed="2" covered="3"/>
                  <counter type="COMPLEXITY" missed="2" covered="2"/>
                </class><sourcefile name="SampleService.java">
                  <line nr="11" mi="4" ci="0" mb="1" cb="1"/>
                  <line nr="12" mi="0" ci="3" mb="0" cb="0"/>
                </sourcefile></package></report>
                """);
        var result = new JacocoXmlParser().parse(xml, "example.SampleService");
        assertEquals(12, result.instructionCovered());
        assertEquals(2, result.branchMissed());
        assertEquals(List.of(11), result.uncoveredLines());
        assertEquals(1, result.uncoveredBranchLines().size());
    }
}
