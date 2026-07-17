package com.jula.generator.repository;

import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Component
public class MavenProjectDiscoverer {

    public MavenModule discover(Path repositoryRoot, Path targetSource, String requestedModule) {
        Path root = repositoryRoot.toAbsolutePath().normalize();
        Path target = targetSource.isAbsolute()
                ? targetSource.toAbsolutePath().normalize()
                : root.resolve(targetSource).normalize();
        if (!Files.isRegularFile(target)) {
            throw new PipelineException(FailureCode.TARGET_NOT_FOUND, PipelineStage.DISCOVERY,
                    "Target Java source does not exist: " + target);
        }
        List<Path> poms = findPoms(root);
        if (poms.isEmpty()) {
            throw new PipelineException(FailureCode.MAVEN_MODULE_NOT_FOUND, PipelineStage.DISCOVERY,
                    "No pom.xml was found under " + root);
        }
        Path repositoryPom = root.resolve("pom.xml");
        Path aggregatorRoot = Files.isRegularFile(repositoryPom) ? root : poms.get(0).getParent();

        Optional<Path> selected = poms.stream()
                .filter(pom -> target.startsWith(pom.getParent().toAbsolutePath().normalize()))
                .filter(pom -> requestedModule == null || requestedModule.isBlank()
                        || artifactId(pom).equals(requestedModule)
                        || pom.getParent().getFileName().toString().equals(requestedModule))
                .max(Comparator.comparingInt(pom -> pom.getParent().getNameCount()));

        Path pom = selected.orElseThrow(() -> new PipelineException(
                FailureCode.MAVEN_MODULE_NOT_FOUND,
                PipelineStage.DISCOVERY,
                "No Maven module contains target source " + target));
        Path moduleRoot = pom.getParent().toAbsolutePath().normalize();
        return new MavenModule(
                artifactId(pom),
                aggregatorRoot,
                moduleRoot,
                pom,
                existingRoots(moduleRoot, "src/main/java", "target/generated-sources/annotations"),
                existingRoots(moduleRoot, "src/test/java", "target/generated-test-sources/test-annotations"),
                moduleRoot.resolve("target/classes"),
                moduleRoot.resolve("target/test-classes"));
    }

    private List<Path> findPoms(Path root) {
        try (Stream<Path> stream = Files.walk(root)) {
            return stream.filter(path -> path.getFileName().toString().equals("pom.xml"))
                    .filter(path -> !containsIgnoredSegment(root.relativize(path)))
                    .sorted().toList();
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.IO_FAILED, PipelineStage.DISCOVERY,
                    "Unable to scan Maven project", ex);
        }
    }

    private boolean containsIgnoredSegment(Path relative) {
        for (Path segment : relative) {
            String name = segment.toString();
            if (name.equals("target") || name.equals(".git") || name.equals("node_modules")) return true;
        }
        return false;
    }

    private List<Path> existingRoots(Path moduleRoot, String... relativePaths) {
        List<Path> roots = new ArrayList<>();
        for (String relative : relativePaths) {
            Path path = moduleRoot.resolve(relative);
            if (Files.isDirectory(path)) roots.add(path);
        }
        return roots;
    }

    private String artifactId(Path pom) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document document = factory.newDocumentBuilder().parse(pom.toFile());
            Element project = document.getDocumentElement();
            for (int i = 0; i < project.getChildNodes().getLength(); i++) {
                var node = project.getChildNodes().item(i);
                if (node instanceof Element element && element.getTagName().equals("artifactId")) {
                    return element.getTextContent().trim();
                }
            }
        } catch (Exception ignored) {
            // Fall back to folder name. The compile gate will expose a malformed POM.
        }
        return pom.getParent().getFileName().toString();
    }
}
