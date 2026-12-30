package org.hjug.graphbuilder.graphbuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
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
            assertNull(
                    jarFile.getJarEntry("META-INF/versions/9/module-info.class"),
                    "Shaded dependencies must not replace this artifact's automatic module identity");
            assertNull(
                    jarFile.getJarEntry(
                            "META-INF/services/org.jetbrains.kotlin.com.intellij.platform.eel.EelSharedSecrets$PlatformUtilAccessor"),
                    "Do not retain a Kotlin service entry whose provider is not packaged");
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
            assertNotNull(jarFile.getJarEntry("org/jetbrains/kotlin/cli/jvm/K2JVMCompiler.class"));
            assertNotNull(jarFile.getJarEntry("kotlin/reflect/full/KClasses.class"));
            assertNotNull(jarFile.getJarEntry("kotlin/collections/CollectionsKt.class"));
            assertNotNull(jarFile.getJarEntry("org/jetbrains/kotlin/buildtools/api/CompilationService.class"));
            assertNotNull(jarFile.getJarEntry("org/jetbrains/kotlin/daemon/CompileServiceImpl.class"));
            assertNotNull(jarFile.getJarEntry("io/moderne/jsonrpc/JsonRpc.class"));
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
                dependencyCoordinates.stream().noneMatch(coordinate -> coordinate.startsWith("org.jetbrains.kotlin:")),
                "Private Kotlin artifacts must be shaded instead of published: " + dependencyCoordinates);
        assertTrue(
                !dependencyCoordinates.contains("io.moderne:jsonrpc"),
                "The private JSON-RPC artifact must be shaded instead of published: " + dependencyCoordinates);
    }

    @DisplayName("Every published runtime dependency exists in Maven Central")
    @Test
    void everyPublishedRuntimeDependencyExistsInMavenCentral() throws Exception {
        Path dependencyTree = generateConsumerDependencyTree();

        JsonNode root = new ObjectMapper().readTree(dependencyTree.toFile());
        Map<String, MavenArtifact> artifacts = new LinkedHashMap<>();
        collectArtifacts(root.path("children"), artifacts);
        assertTrue(!artifacts.isEmpty(), "The runtime dependency tree must contain dependencies");

        HttpClient client =
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        Map<MavenArtifact, CompletableFuture<HttpResponse<Void>>> checks = new LinkedHashMap<>();
        for (MavenArtifact artifact : artifacts.values()) {
            HttpRequest request = HttpRequest.newBuilder(artifact.centralUri())
                    .timeout(Duration.ofSeconds(20))
                    .method("HEAD", HttpRequest.BodyPublishers.noBody())
                    .build();
            checks.put(artifact, client.sendAsync(request, HttpResponse.BodyHandlers.discarding()));
        }

        List<String> unavailable = new ArrayList<>();
        List<String> failedRequests = new ArrayList<>();
        for (Map.Entry<MavenArtifact, CompletableFuture<HttpResponse<Void>>> check : checks.entrySet()) {
            try {
                int status = check.getValue().get().statusCode();
                if (status == 404) {
                    unavailable.add(check.getKey() + " (404)");
                } else if (status < 200 || status >= 300) {
                    failedRequests.add(check.getKey() + " (HTTP " + status + ")");
                }
            } catch (ExecutionException e) {
                failedRequests.add(check.getKey() + " (" + e.getCause() + ")");
            }
        }

        assertTrue(failedRequests.isEmpty(), "Could not verify Maven Central availability: " + failedRequests);
        assertTrue(unavailable.isEmpty(), "Resolved runtime dependencies missing from Maven Central: " + unavailable);
    }

    private static Path generateConsumerDependencyTree() throws Exception {
        Path moduleDirectory = targetDirectory().getParent();
        Path reducedPom = moduleDirectory.resolve("dependency-reduced-pom.xml");
        assertTrue(
                Files.isRegularFile(reducedPom), "Shade's reduced POM must be generated before the integration tests");

        Path treeFile = targetDirectory().resolve("consumer-dependency-tree.json");
        Path logFile = targetDirectory().resolve("consumer-dependency-tree.log");
        Files.deleteIfExists(treeFile);

        List<String> mavenArguments = List.of(
                "-B",
                "-q",
                "-f",
                "dependency-reduced-pom.xml",
                "org.apache.maven.plugins:maven-dependency-plugin:3.7.0:tree",
                "-Dscope=runtime",
                "-DoutputType=json",
                "-DoutputFile=target/consumer-dependency-tree.json");
        List<String> command;
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) {
            String mavenCommand = "mvn " + String.join(" ", mavenArguments);
            command = List.of(System.getenv().getOrDefault("ComSpec", "cmd.exe"), "/d", "/c", mavenCommand);
        } else {
            List<String> unixCommand = new ArrayList<>();
            unixCommand.add("mvn");
            unixCommand.addAll(mavenArguments);
            command = unixCommand;
        }

        Process process = new ProcessBuilder(command)
                .directory(moduleDirectory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(logFile.toFile())
                .start();
        if (!process.waitFor(2, TimeUnit.MINUTES)) {
            process.destroyForcibly();
            throw new IllegalStateException("Timed out generating the dependency tree from Shade's reduced POM");
        }
        String output = Files.readString(logFile);
        assertEquals(0, process.exitValue(), "Could not generate the reduced-POM dependency tree:\n" + output);
        assertTrue(Files.isRegularFile(treeFile), "Maven must write the reduced-POM runtime dependency tree");
        return treeFile;
    }

    private static void collectArtifacts(JsonNode nodes, Map<String, MavenArtifact> artifacts) {
        for (JsonNode node : nodes) {
            MavenArtifact artifact = new MavenArtifact(
                    node.path("groupId").asText(),
                    node.path("artifactId").asText(),
                    node.path("version").asText(),
                    node.path("type").asText(),
                    node.path("classifier").asText());
            artifacts.putIfAbsent(artifact.toString(), artifact);
            collectArtifacts(node.path("children"), artifacts);
        }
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

    private record MavenArtifact(String groupId, String artifactId, String version, String type, String classifier) {

        private URI centralUri() {
            String extension =
                    switch (type) {
                        case "jar", "pom" -> type;
                        case "test-jar", "maven-plugin" -> "jar";
                        default -> throw new IllegalArgumentException("Unsupported dependency type in tree: " + type);
                    };
            String fileName =
                    artifactId + "-" + version + (classifier.isBlank() ? "" : "-" + classifier) + "." + extension;
            String path = groupId.replace('.', '/') + "/" + artifactId + "/" + version + "/" + fileName;
            return URI.create("https://repo.maven.apache.org/maven2/" + path);
        }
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
