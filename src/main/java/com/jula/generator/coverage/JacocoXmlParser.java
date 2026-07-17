package com.jula.generator.coverage;

import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class JacocoXmlParser {

    public CoverageSnapshot parse(Path xml, String fqcn) {
        if (!Files.isRegularFile(xml)) {
            throw new PipelineException(FailureCode.COVERAGE_REPORT_MISSING, PipelineStage.COVERAGE,
                    "JaCoCo XML report was not created: " + xml);
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var document = factory.newDocumentBuilder().parse(xml.toFile());
            String internalName = fqcn.replace('.', '/');
            Element classElement = null;
            NodeList classes = document.getElementsByTagName("class");
            for (int i = 0; i < classes.getLength(); i++) {
                Element candidate = (Element) classes.item(i);
                if (internalName.equals(candidate.getAttribute("name"))) {
                    classElement = candidate;
                    break;
                }
            }
            if (classElement == null) {
                return CoverageSnapshot.empty(fqcn);
            }
            Counter instruction = counter(classElement, "INSTRUCTION");
            Counter branch = counter(classElement, "BRANCH");
            Counter line = counter(classElement, "LINE");
            Counter complexity = counter(classElement, "COMPLEXITY");

            List<Integer> uncoveredLines = new ArrayList<>();
            List<CoverageSnapshot.UncoveredBranchLine> branchLines = new ArrayList<>();
            String sourceName = classElement.getAttribute("sourcefilename");
            Element packageElement = (Element) classElement.getParentNode();
            NodeList sourceFiles = packageElement.getElementsByTagName("sourcefile");
            for (int i = 0; i < sourceFiles.getLength(); i++) {
                Element sourceFile = (Element) sourceFiles.item(i);
                if (!sourceName.equals(sourceFile.getAttribute("name"))) continue;
                NodeList lines = sourceFile.getElementsByTagName("line");
                for (int j = 0; j < lines.getLength(); j++) {
                    Element sourceLine = (Element) lines.item(j);
                    int number = Integer.parseInt(sourceLine.getAttribute("nr"));
                    int missedInstructions = integer(sourceLine, "mi");
                    int coveredInstructions = integer(sourceLine, "ci");
                    int missedBranches = integer(sourceLine, "mb");
                    int coveredBranches = integer(sourceLine, "cb");
                    if (missedInstructions > 0 && coveredInstructions == 0) uncoveredLines.add(number);
                    if (missedBranches > 0) {
                        branchLines.add(new CoverageSnapshot.UncoveredBranchLine(number, missedBranches, coveredBranches));
                    }
                }
            }
            return new CoverageSnapshot(fqcn,
                    instruction.covered, instruction.missed,
                    branch.covered, branch.missed,
                    line.covered, line.missed,
                    complexity.covered, complexity.missed,
                    uncoveredLines, branchLines);
        } catch (PipelineException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.COVERAGE_REPORT_MISSING, PipelineStage.COVERAGE,
                    "Unable to parse JaCoCo XML " + xml, ex);
        }
    }

    private Counter counter(Element classElement, String type) {
        NodeList counters = classElement.getChildNodes();
        for (int i = 0; i < counters.getLength(); i++) {
            Node node = counters.item(i);
            if (node instanceof Element element && element.getTagName().equals("counter")
                    && type.equals(element.getAttribute("type"))) {
                return new Counter(integer(element, "missed"), integer(element, "covered"));
            }
        }
        return new Counter(0, 0);
    }

    private int integer(Element element, String attribute) {
        String value = element.getAttribute(attribute);
        return value == null || value.isBlank() ? 0 : Integer.parseInt(value);
    }

    private record Counter(int missed, int covered) {}
}
