package com.jula.generator.execution;

import com.jula.generator.domain.TestExecutionResult;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Component
public class SurefireReportParser {

    public TestExecutionResult parse(Path reportsDirectory, String testFqcn,
                                     boolean commandSucceeded, String stdout, String stderr) {
        Optional<Path> report = findReport(reportsDirectory, testFqcn);
        if (report.isEmpty()) {
            return new TestExecutionResult(commandSucceeded, 0,
                    commandSucceeded ? 0 : 1, 0, 0,
                    List.of("Surefire XML report not found for " + testFqcn), stdout, stderr, null);
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var document = factory.newDocumentBuilder().parse(report.get().toFile());
            Element suite = document.getDocumentElement();
            int tests = integer(suite, "tests");
            int failures = integer(suite, "failures");
            int errors = integer(suite, "errors");
            int skipped = integer(suite, "skipped");
            List<String> messages = new ArrayList<>();
            NodeList cases = suite.getElementsByTagName("testcase");
            for (int i = 0; i < cases.getLength(); i++) {
                Element testCase = (Element) cases.item(i);
                collect(testCase, "failure", messages);
                collect(testCase, "error", messages);
                collect(testCase, "skipped", messages);
            }
            return new TestExecutionResult(commandSucceeded, tests, failures, errors, skipped,
                    messages, stdout, stderr, report.get());
        } catch (Exception ex) {
            return new TestExecutionResult(false, 0, 0, 1, 0,
                    List.of("Unable to parse Surefire report: " + ex.getMessage()),
                    stdout, stderr, report.get());
        }
    }

    private Optional<Path> findReport(Path directory, String fqcn) {
        if (!Files.isDirectory(directory)) return Optional.empty();
        Path exact = directory.resolve("TEST-" + fqcn + ".xml");
        if (Files.isRegularFile(exact)) return Optional.of(exact);
        String simple = fqcn.substring(fqcn.lastIndexOf('.') + 1);
        try (Stream<Path> stream = Files.list(directory)) {
            return stream.filter(path -> path.getFileName().toString().startsWith("TEST-"))
                    .filter(path -> path.getFileName().toString().contains(simple))
                    .max(Comparator.comparingLong(path -> path.toFile().lastModified()));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private void collect(Element testCase, String tag, List<String> messages) {
        NodeList nodes = testCase.getElementsByTagName(tag);
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            String name = testCase.getAttribute("name");
            String message = element.getAttribute("message");
            String body = element.getTextContent();
            String detail = name + ": " + (message == null || message.isBlank() ? body : message);
            messages.add(trim(detail, 8000));
        }
    }

    private int integer(Element element, String attribute) {
        String value = element.getAttribute(attribute);
        return value == null || value.isBlank() ? 0 : Integer.parseInt(value);
    }

    private String trim(String value, int max) {
        if (value == null || value.length() <= max) return value == null ? "" : value;
        return value.substring(0, max) + "...";
    }
}
