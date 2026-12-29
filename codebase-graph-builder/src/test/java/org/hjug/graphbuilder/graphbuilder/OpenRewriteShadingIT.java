package org.hjug.graphbuilder.graphbuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

class OpenRewriteShadingIT {

    @DisplayName("Packaged jar contains classes from direct and nested OpenRewrite artifacts")
    @Test
    void packagedJarContainsDirectAndNestedOpenRewriteClasses() throws Exception {
        Path jar = packagedJar();
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            assertNotNull(jarFile.getManifest());
            assertTrue(
                    "true"
                            .equalsIgnoreCase(
                                    jarFile.getManifest().getMainAttributes().getValue("Multi-Release")),
                    "Shaded jar must retain Multi-Release: true");
            assertNotNull(jarFile.getJarEntry("org/openrewrite/java/JavaParser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/java/Java17Parser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/java/Java21Parser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/java/Java25Parser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/java/lombok/AllArgsConstructorHandler.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/ExecutionContext.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/jgit/api/AddCommand.class"));
            assertNotNull(jarFile.getJarEntry("de/danielbechler/diff/ObjectDiffer.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/yaml/YamlParser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/properties/PropertiesParser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/xml/XmlParser.class"));
            assertNotNull(jarFile.getJarEntry("org/openrewrite/kotlin/KotlinParser.class"));
            var packageInfoEntry = jarFile.getJarEntry("org/openrewrite/java/isolated/package-info.class");
            assertNotNull(packageInfoEntry);
            byte[] packageInfo;
            try (InputStream input = jarFile.getInputStream(packageInfoEntry)) {
                packageInfo = input.readAllBytes();
            }
            int packageInfoVersion = ((packageInfo[6] & 0xFF) << 8) | (packageInfo[7] & 0xFF);
            assertEquals(61, packageInfoVersion, "The duplicate package metadata must remain Java 17 compatible");
            assertNull(
                    jarFile.getJarEntry("META-INF/rewrite/recipes.csv"),
                    "Parser packaging must not retain an incomplete cross-module recipe catalog");
        }
    }

    @DisplayName("Reduced POM omits OpenRewrite artifacts and promotes required external dependencies")
    @Test
    void reducedPomOmitsOpenRewriteAndPromotesExternalDependencies() throws Exception {
        Path reducedPom = targetDirectory().getParent().resolve("dependency-reduced-pom.xml");
        assertTrue(Files.isRegularFile(reducedPom), "Shade's reduced POM must be generated");

        DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
        documentBuilderFactory.setNamespaceAware(true);
        Document document = documentBuilderFactory.newDocumentBuilder().parse(reducedPom.toFile());
        NodeList allDependencies = document.getElementsByTagNameNS("*", "dependency");
        for (int i = 0; i < allDependencies.getLength(); i++) {
            Element dependency = (Element) allDependencies.item(i);
            Element groupId = directChild(dependency, "groupId");
            assertTrue(
                    groupId == null || !groupId.getTextContent().startsWith("org.openrewrite"),
                    "The generated reduced POM must not declare dependencies from org.openrewrite groups: "
                            + (groupId == null ? "<missing groupId>" : groupId.getTextContent()));
        }
        Element dependencies = directChild(document.getDocumentElement(), "dependencies");
        assertNotNull(dependencies, "Reduced POM must contain the module dependencies");

        List<String> dependencyCoordinates = directChildren(dependencies, "dependency").stream()
                .map(dependency -> directChild(dependency, "groupId").getTextContent()
                        + ":"
                        + directChild(dependency, "artifactId").getTextContent())
                .toList();

        assertEquals(
                dependencyCoordinates.size(),
                new HashSet<>(dependencyCoordinates).size(),
                "The reduced POM must not duplicate dependencies");
        assertTrue(
                dependencyCoordinates.stream().noneMatch(coordinate -> coordinate.startsWith("org.openrewrite:")),
                "OpenRewrite dependencies must not be published: " + dependencyCoordinates);
        assertTrue(
                dependencyCoordinates.stream().noneMatch(coordinate -> coordinate.startsWith("org.openrewrite.tools:")),
                "OpenRewrite tools dependencies must not be published: " + dependencyCoordinates);
        assertTrue(
                dependencyCoordinates.contains("org.antlr:antlr4-runtime"),
                "A non-OpenRewrite runtime dependency of the shaded artifacts must be promoted");
        assertTrue(
                dependencyCoordinates.contains("org.jetbrains.kotlin:kotlin-compiler-embeddable"),
                "The Kotlin compiler must remain a consumer runtime dependency");
    }

    private static Path packagedJar() throws Exception {
        try (Stream<Path> files = Files.list(targetDirectory())) {
            return files.filter(path -> {
                        String name = path.getFileName().toString();
                        return name.startsWith("codebase-graph-builder-")
                                && name.endsWith(".jar")
                                && !name.contains("-sources")
                                && !name.contains("-javadoc");
                    })
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "Packaged codebase-graph-builder jar not found; run Failsafe after package"));
        }
    }

    private static Path targetDirectory() throws Exception {
        return Paths.get(OpenRewriteShadingIT.class
                        .getProtectionDomain()
                        .getCodeSource()
                        .getLocation()
                        .toURI())
                .getParent();
    }

    private static Element directChild(Element parent, String name) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element element && name.equals(element.getLocalName())) {
                return element;
            }
        }
        return null;
    }

    private static List<Element> directChildren(Element parent, String name) {
        NodeList children = parent.getChildNodes();
        return java.util.stream.IntStream.range(0, children.getLength())
                .mapToObj(children::item)
                .filter(Element.class::isInstance)
                .map(Element.class::cast)
                .filter(element -> name.equals(element.getLocalName()))
                .toList();
    }
}
