package org.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.refactorfirst.report.model.ClassNodeDTO;
import org.refactorfirst.report.model.EdgeDTO;
import org.refactorfirst.report.model.HierarchyDTO;
import org.refactorfirst.report.model.PackageNodeDTO;

/**
 * Pins the {@link NestedDotBuilder} contract: rendering a {@link HierarchyDTO} as nested DOT
 * where class/cycle-map packages become labelled clusters containing the classes as ellipse
 * nodes, and package-map participants render as flat ellipse nodes — never as rectangles
 * under ancestor clusters.
 *
 * <p>Visual contract under test:
 *
 * <ul>
 *   <li>Clusters are declared before edges so every node keeps its cluster scope; edges
 *       reference the pre-resolved node ids and keep the exact attribute format of the
 *       previous emitters.</li>
 *   <li>Classes render as {@code shape=ellipse}; package-map participants as flat
 *       {@code shape=ellipse} nodes.</li>
 *   <li>Classes marked for removal keep {@code color=red style=filled}; packages that need to
 *       be broken up fill pink as clusters ({@code style=filled fillcolor=pink}) in the
 *       class/cycle maps and red ({@code color=red style=filled}) as nodes in the flat
 *       package map.</li>
 *   <li>Every cluster declares an explicit fill — pink when flagged, white otherwise — because
 *       vizdom propagates a styled cluster's fill to its nested cluster rects; the explicit
 *       white keeps child packages of a pink cluster on their normal fill.</li>
 *   <li>Labels are omitted when equal to the node id and escaped with the DOT-quoted rules;
 *       hyperlinks are only emitted when requested, only for classes with a source path, and
 *       only when the repository URL resolves the link to http(s) — appended after the label,
 *       shape, and removal attributes, mirroring the package nodes.</li>
 * </ul>
 */
class NestedDotBuilderTest {

    @ParameterizedTest
    @CsvSource({
        "classMap,classMap/hierarchy",
        "packageMap,packageMap/hierarchy",
        "cycleMap,classCycles/largestCycle/hierarchy"
    })
    void parityFixtureMatchesSharedGoldens(String name, String pointer) throws Exception {
        // Given: the same hierarchy and repository URL used by the JavaScript parity checks.
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var fixture = mapper.readTree(getClass().getResourceAsStream("/parity/junit4-report.json"));
        var hierarchy = mapper.treeToValue(fixture.at("/" + pointer), HierarchyDTO.class);
        String repoUrl = fixture.path("project").path("repoUrl").asText();
        // When: Java renders the corresponding class/cycle or package variant with hyperlinks.
        String dot = name.equals("packageMap")
                ? NestedDotBuilder.buildPackageDot(hierarchy, repoUrl)
                : NestedDotBuilder.buildNestedDot(hierarchy, repoUrl, true);
        // Then: its bytes match the shared golden exactly.
        try (var in = getClass().getResourceAsStream("/golden/hierarchy-dot/" + name + ".dot")) {
            assertNotNull(in);
            org.junit.jupiter.api.Assertions.assertArrayEquals(
                    new String(in.readAllBytes(), StandardCharsets.UTF_8)
                            .replace("\r\n", "\n")
                            .getBytes(StandardCharsets.UTF_8),
                    dot.getBytes(StandardCharsets.UTF_8));
        }
    }

    // ------------------------------------------------------------------
    // fixtures
    // ------------------------------------------------------------------

    private static ClassNodeDTO classNode(String fqn, String id, String label, String path, boolean marked) {
        return ClassNodeDTO.builder()
                .fqn(fqn)
                .id(id)
                .label(label)
                .path(path)
                .markedForRemoval(marked)
                .build();
    }

    private static PackageNodeDTO packageNode(String name, boolean needsBreakUp) {
        return PackageNodeDTO.builder()
                .name(name)
                .id(HierarchyBuilder.clusterId(name))
                .needsBreakUp(needsBreakUp)
                .build();
    }

    // ------------------------------------------------------------------
    // fixture goldens
    // ------------------------------------------------------------------

    /**
     * Loads a fixture DOT golden from {@code src/test/resources/golden/dot/<name>} — the single
     * source of truth for the fixture-graph DOT in both the Java and the Node test suites (the
     * cross-language golden contract, plan T1.4/T7.1). A single trailing line terminator is
     * tolerated so goldens may be authored with a final newline.
     */
    private String golden(String fileName) {
        try (InputStream in = getClass().getResourceAsStream("/golden/dot/" + fileName)) {
            assertNotNull(in, "Missing DOT golden resource: /golden/dot/" + fileName);
            String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            // The working tree uses CRLF line endings (see .gitattributes eol=crlf); the emitted
            // DOT uses LF, and a single trailing line terminator is tolerated so goldens may end
            // with one.
            String normalized = content.replace("\r\n", "\n");
            return normalized.endsWith("\n") ? normalized.substring(0, normalized.length() - 1) : normalized;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------
    // class map nesting
    // ------------------------------------------------------------------

    @DisplayName("class map nests ellipse class nodes inside labelled package clusters")
    @Test
    void buildNestedDot_nestsClassesInPackageClusters() {
        // Given: a branching package tree with two packages, one class whose label equals its
        // id and one whose label differs
        PackageNodeDTO orgA = PackageNodeDTO.builder()
                .name("org.a")
                .id(HierarchyBuilder.clusterId("org.a"))
                .classes(List.of(classNode("org.a.Alpha", "Alpha", "Alpha", "", false)))
                .build();
        PackageNodeDTO orgB = PackageNodeDTO.builder()
                .name("org.b")
                .id(HierarchyBuilder.clusterId("org.b"))
                .classes(List.of(
                        classNode("org.b.Beta", "Beta", "Beta", "", false),
                        classNode("org.b.Gamma", "Gamma", "Gamma Label", "", false)))
                .build();
        PackageNodeDTO org = PackageNodeDTO.builder()
                .name("org")
                .id(HierarchyBuilder.clusterId("org"))
                .children(List.of(orgA, orgB))
                .build();
        HierarchyDTO hierarchy = HierarchyDTO.builder()
                .packages(List.of(org))
                .edges(List.of(EdgeDTO.builder()
                        .source("Alpha")
                        .target("Beta")
                        .weight(3)
                        .markedForRemoval(false)
                        .build()))
                .build();

        // When: the hierarchy is rendered as nested DOT
        String dot = NestedDotBuilder.buildNestedDot(hierarchy, "https://github.com/x/y/blob", true);

        // Then: clusters come first, classes are ellipses with labels omitted when equal to
        // the id, and edges follow the clusters with the previous emitters' attribute format
        assertEquals(golden("nested-class-map.dot"), dot);
    }

    @DisplayName("marked classes stay red and break-up package clusters fill pink")
    @Test
    void buildNestedDot_flagsRemovalTargets() {
        // Given: a package flagged for breakup containing a marked and an unmarked class
        PackageNodeDTO pA = PackageNodeDTO.builder()
                .name("p.a")
                .id(HierarchyBuilder.clusterId("p.a"))
                .needsBreakUp(true)
                .classes(List.of(classNode("p.a.A", "A", "A", "", true), classNode("p.a.B", "B", "B", "", false)))
                .build();
        PackageNodeDTO root = PackageNodeDTO.builder()
                .name("p")
                .id(HierarchyBuilder.clusterId("p"))
                .children(List.of(pA, packageNode("p.b", false)))
                .build();

        // When: the hierarchy is rendered as nested DOT
        String dot = NestedDotBuilder.buildNestedDot(
                HierarchyDTO.builder().packages(List.of(root)).edges(List.of()).build(), "", true);

        // Then: the cluster fills pink while the class removal keeps the red fill
        assertEquals(golden("removal-flags.dot"), dot);
    }

    // ------------------------------------------------------------------
    // package graph (flat ellipse nodes + relationship edges, vizdom-rendered)
    // ------------------------------------------------------------------

    @DisplayName("package graph renders one ellipse per package with only the relationship edges")
    @Test
    void buildPackageDot_rendersFlatEllipseNodesAndEdges() {
        // Given: a parent package participating in a relationship with two child
        // packages, one flagged for breakup, and two relationships
        String hjugNodeId = HtmlReport.renderSafePackageNodeId("org.refactorfirst");
        String cbcNodeId = HtmlReport.renderSafePackageNodeId("org.refactorfirst.cbc");
        String dsmNodeId = HtmlReport.renderSafePackageNodeId("org.refactorfirst.dsm");
        PackageNodeDTO hjug = PackageNodeDTO.builder()
                .name("org.refactorfirst")
                .id(HierarchyBuilder.clusterId("org.refactorfirst"))
                .nodeId(hjugNodeId)
                .path("src/main/java/org/refactorfirst/")
                .renderAsNode(false)
                .children(List.of(
                        PackageNodeDTO.builder()
                                .name("org.refactorfirst.cbc")
                                .id(HierarchyBuilder.clusterId("org.refactorfirst.cbc"))
                                .nodeId(cbcNodeId)
                                .path("src/main/java/org/refactorfirst/cbc/")
                                .needsBreakUp(true)
                                .build(),
                        PackageNodeDTO.builder()
                                .name("org.refactorfirst.dsm")
                                .id(HierarchyBuilder.clusterId("org.refactorfirst.dsm"))
                                .nodeId(dsmNodeId)
                                .path("src/main/java/org/refactorfirst/dsm/")
                                .build()))
                .build();
        HierarchyDTO hierarchy = HierarchyDTO.builder()
                .packages(List.of(hjug))
                .edges(List.of(
                        EdgeDTO.builder()
                                .source(hjugNodeId)
                                .target(cbcNodeId)
                                .weight(1)
                                .markedForRemoval(false)
                                .build(),
                        EdgeDTO.builder()
                                .source(cbcNodeId)
                                .target(dsmNodeId)
                                .weight(2)
                                .markedForRemoval(true)
                                .build()))
                .build();

        // When: the package graph DOT is built
        String dot = NestedDotBuilder.buildPackageDot(hierarchy, "");

        // Then: the graph is flat — every participating package renders once as an
        // ellipse (no subgraphs, clusters, or anchors), break-up packages fill red,
        // and the edges carry only the relationship weights with removals in red
        assertEquals(golden("package-map-flat.dot"), dot);
    }

    @DisplayName("package graph hyperlinks nodes with a source path when the repository URL resolves to http(s)")
    @Test
    void buildPackageDot_hyperlinksPackagesWithPaths() {
        // Given: two participating packages, one with a source path and one without
        String cbcNodeId = HtmlReport.renderSafePackageNodeId("org.refactorfirst.cbc");
        String dsmNodeId = HtmlReport.renderSafePackageNodeId("org.refactorfirst.dsm");
        PackageNodeDTO hjug = PackageNodeDTO.builder()
                .name("org.refactorfirst")
                .id(HierarchyBuilder.clusterId("org.refactorfirst"))
                .renderAsNode(false)
                .children(List.of(
                        PackageNodeDTO.builder()
                                .name("org.refactorfirst.cbc")
                                .id(HierarchyBuilder.clusterId("org.refactorfirst.cbc"))
                                .nodeId(cbcNodeId)
                                .path("src/main/java/org/refactorfirst/cbc/")
                                .build(),
                        PackageNodeDTO.builder()
                                .name("org.refactorfirst.dsm")
                                .id(HierarchyBuilder.clusterId("org.refactorfirst.dsm"))
                                .nodeId(dsmNodeId)
                                .path("")
                                .build()))
                .build();
        HierarchyDTO hierarchy = HierarchyDTO.builder()
                .packages(List.of(hjug))
                .edges(List.of(EdgeDTO.builder()
                        .source(cbcNodeId)
                        .target(dsmNodeId)
                        .weight(1)
                        .markedForRemoval(false)
                        .build()))
                .build();

        // When: rendered with a valid repository URL
        String withRepoUrl = NestedDotBuilder.buildPackageDot(hierarchy, "https://github.com/x/y/blob/main/");

        // Then: the package with a path is hyperlinked in a new tab; the pathless one is not
        assertTrue(withRepoUrl.contains(
                "URL=\"https://github.com/x/y/blob/main/src/main/java/org/refactorfirst/cbc/\" target=\"_blank\""));
        assertFalse(
                withRepoUrl.contains("URL=\"https://github.com/x/y/blob/main/\""), "pathless packages carry no link");

        // And When: rendered without a repository URL or with a non-http(s) scheme
        String noRepoUrl = NestedDotBuilder.buildPackageDot(hierarchy, "");
        assertFalse(noRepoUrl.contains("URL="), "no hyperlink without a repository URL");
        String javascriptUrl = NestedDotBuilder.buildPackageDot(hierarchy, "javascript:alert(1)/");
        assertFalse(javascriptUrl.contains("URL="), "non-http(s) repository URLs must not become links");
    }

    @DisplayName("package graph renders packages without edges and empty/null hierarchies as the bare skeleton")
    @Test
    void buildPackageDot_rendersEmptyHierarchyAsBareSkeleton() {
        // Given: an empty and a null hierarchy
        assertEquals(
                golden("empty-hierarchy.dot"),
                NestedDotBuilder.buildPackageDot(
                        HierarchyDTO.builder()
                                .packages(List.of())
                                .edges(List.of())
                                .build(),
                        ""));
        assertEquals(golden("empty-hierarchy.dot"), NestedDotBuilder.buildPackageDot(null, ""));
    }

    @ParameterizedTest
    @CsvSource({
        "https://example.com/repo/,src/My Class.java,true",
        "HTTP://example.com/repo/,src/A.java,true",
        "hTtPs://example.com/repo/,src/A.java,true",
        "http:/repo/,src/A.java,false",
        "https:///repo/,src/A.java,false",
        "http:repo/,src/A.java,false",
        "https://bad host/,src/A.java,false",
        "https://example.com/,src/Bad%zz.java,false",
        "https://[broken/,src/A.java,false",
        "javascript:alert(1)/,src/A.java,false",
        "ftp://example.com/,src/A.java,false"
    })
    void hyperlinksRequireHttpHostAndAllowSpacesAndMixedCaseSchemes(String repoUrl, String path, boolean accepted) {
        // Given: class and package nodes sharing the same source path and repository prefix.
        PackageNodeDTO pkg = packageNode("p", false);
        pkg.setNodeId(HtmlReport.renderSafePackageNodeId("p"));
        pkg.setPath(path);
        pkg.setClasses(List.of(classNode("p.A", "A", "A", path, false)));
        HierarchyDTO hierarchy =
                HierarchyDTO.builder().packages(List.of(pkg)).edges(List.of()).build();

        // When: both DOT modes decide whether to emit a hyperlink.
        String classDot = NestedDotBuilder.buildNestedDot(hierarchy, repoUrl, true);
        String packageDot = NestedDotBuilder.buildPackageDot(hierarchy, repoUrl);

        // Then: only HTTP(S) URLs with a parsed host are linked; spaces are preserved for emission.
        assertEquals(accepted, classDot.contains("URL="), classDot);
        assertEquals(accepted, packageDot.contains("URL="), packageDot);
        if (accepted) {
            String attribute = "URL=\"" + repoUrl + path + "\" target=\"_blank\"";
            assertTrue(classDot.contains(attribute));
            assertTrue(packageDot.contains(attribute));
        }
    }

    // hyperlinks
    // ------------------------------------------------------------------

    @DisplayName("hyperlinks are emitted only when requested, only for classes with a path, and only over http(s)")
    @Test
    void buildNestedDot_emitsHyperlinksOnlyWhenRequestedAndPathPresent() {
        // Given: two classes in the default package, one with a source path and one without
        PackageNodeDTO defaultPkg = PackageNodeDTO.builder()
                .name(HierarchyBuilder.DEFAULT_PACKAGE)
                .id(HierarchyBuilder.clusterId(HierarchyBuilder.DEFAULT_PACKAGE))
                .classes(List.of(
                        classNode("A", "A", "A", "/src/main/java/A.java", false), classNode("B", "B", "B", "", false)))
                .build();
        HierarchyDTO hierarchy = HierarchyDTO.builder()
                .packages(List.of(defaultPkg))
                .edges(List.of())
                .build();

        // When: rendered with hyperlinks enabled
        String withLinks = NestedDotBuilder.buildNestedDot(hierarchy, "https://github.com/x/y/blob", true);

        // Then: only the class with a path carries the URL attribute, appended after the
        // shape and removal attributes like the package nodes
        assertEquals(golden("class-map-hyperlinks.dot"), withLinks);

        // And When: rendered with hyperlinks disabled
        String withoutLinks = NestedDotBuilder.buildNestedDot(hierarchy, "https://github.com/x/y/blob", false);

        // Then: no class carries a URL attribute
        assertEquals(
                "strict digraph G {\n"
                        + "subgraph "
                        + HierarchyBuilder.clusterId(HierarchyBuilder.DEFAULT_PACKAGE)
                        + " {\n"
                        + "label=\"(default package)\";\n"
                        + "style=filled fillcolor=white;\n"
                        + "A [ shape=ellipse];\n"
                        + "B [ shape=ellipse];\n"
                        + "}\n"
                        + "}",
                withoutLinks);

        // And When: rendered with a non-http(s) repository URL
        String javascriptUrl = NestedDotBuilder.buildNestedDot(hierarchy, "javascript:alert(1)/", true);

        // Then: the class carries no hyperlink — only http(s) URLs may become links,
        // the same gate the package hyperlinks apply
        assertFalse(javascriptUrl.contains("URL="), "non-http(s) repository URLs must not become class links");
    }

    // ------------------------------------------------------------------
    // escaping and edge format
    // ------------------------------------------------------------------

    @DisplayName("package names and class labels are DOT-quoted; $ stays literal")
    @Test
    void buildNestedDot_escapesLabelsAndPackageNames() {
        // Given: a package name with quotes and a backslash plus labels carrying a $-separator
        // and a real line break
        PackageNodeDTO pkg = PackageNodeDTO.builder()
                .name("com.\"weird\"\\name")
                .id(HierarchyBuilder.clusterId("com.\"weird\"\\name"))
                .classes(List.of(
                        classNode("Widget.<anonymous>", "Widget_anonymous", "Widget$anonymous", "", false),
                        classNode("Anon", "Anon", "line1\nline2", "", false)))
                .build();

        // When: the hierarchy is rendered as nested DOT
        String dot = NestedDotBuilder.buildNestedDot(
                HierarchyDTO.builder().packages(List.of(pkg)).edges(List.of()).build(), "", true);

        // Then: quotes and backslashes are escaped, line breaks become \n, and $ stays literal
        assertEquals(golden("class-map-escaping.dot"), dot);
    }

    @DisplayName("edges keep the emitters' exact format, red only when marked for removal")
    @Test
    void buildNestedDot_rendersEdgesWithWeightsAndRedForRemovals() {
        // Given: a marked and an unmarked edge between two default-package classes
        PackageNodeDTO defaultPkg = PackageNodeDTO.builder()
                .name(HierarchyBuilder.DEFAULT_PACKAGE)
                .id(HierarchyBuilder.clusterId(HierarchyBuilder.DEFAULT_PACKAGE))
                .classes(List.of(classNode("A", "A", "A", "", false), classNode("B", "B", "B", "", false)))
                .build();
        HierarchyDTO hierarchy = HierarchyDTO.builder()
                .packages(List.of(defaultPkg))
                .edges(List.of(
                        EdgeDTO.builder()
                                .source("A")
                                .target("B")
                                .weight(2)
                                .markedForRemoval(true)
                                .build(),
                        EdgeDTO.builder()
                                .source("B")
                                .target("A")
                                .weight(1)
                                .markedForRemoval(false)
                                .build()))
                .build();

        // When: the hierarchy is rendered as nested DOT
        String dot = NestedDotBuilder.buildNestedDot(hierarchy, "", true);

        // Then: the marked edge is red and the unmarked edge is not
        assertEquals(golden("class-map-edges-red.dot"), dot);
    }

    @DisplayName("child clusters declare an explicit white fill inside a pink parent cluster")
    @Test
    void buildNestedDot_fillsChildClustersWhiteInsidePinkParents() {
        // Given: vizdom propagates a styled cluster's fill to its nested cluster rects, so a
        // break-up package's children would otherwise inherit the pink; the hierarchy mirrors
        // the reported shape — org.refactorfirst.graphbuilder flagged with three child packages
        PackageNodeDTO metrics = PackageNodeDTO.builder()
                .name("org.refactorfirst.graphbuilder.metrics")
                .id(HierarchyBuilder.clusterId("org.refactorfirst.graphbuilder.metrics"))
                .classes(List.of(classNode(
                        "org.refactorfirst.graphbuilder.metrics.DisharmonyDetector",
                        "DisharmonyDetector",
                        "DisharmonyDetector",
                        "",
                        false)))
                .build();
        PackageNodeDTO visitor = PackageNodeDTO.builder()
                .name("org.refactorfirst.graphbuilder.visitor")
                .id(HierarchyBuilder.clusterId("org.refactorfirst.graphbuilder.visitor"))
                .classes(List.of(classNode(
                        "org.refactorfirst.graphbuilder.visitor.GraphVisitor",
                        "GraphVisitor",
                        "GraphVisitor",
                        "",
                        false)))
                .build();
        PackageNodeDTO graphbuilder = PackageNodeDTO.builder()
                .name("org.refactorfirst.graphbuilder")
                .id(HierarchyBuilder.clusterId("org.refactorfirst.graphbuilder"))
                .needsBreakUp(true)
                .children(List.of(metrics, visitor))
                .build();

        // When: the hierarchy is rendered as nested DOT
        String dot = NestedDotBuilder.buildNestedDot(
                HierarchyDTO.builder()
                        .packages(List.of(PackageNodeDTO.builder()
                                .name("org.refactorfirst")
                                .id(HierarchyBuilder.clusterId("org.refactorfirst"))
                                .children(List.of(graphbuilder))
                                .build()))
                        .edges(List.of(EdgeDTO.builder()
                                .source("DisharmonyDetector")
                                .target("GraphVisitor")
                                .weight(1)
                                .markedForRemoval(false)
                                .build()))
                        .build(),
                "",
                true);

        // Then: the flagged cluster fills pink while its child clusters (and the neutral
        // ancestors) declare an explicit white fill that overrides the inheritance
        List<String> lines = List.of(dot.split("\n"));
        int pink = 0;
        int white = 0;
        for (String line : lines) {
            if (line.equals("style=filled fillcolor=pink;")) pink++;
            if (line.equals("style=filled fillcolor=white;")) white++;
        }
        assertEquals(1, pink, "only the flagged package cluster fills pink");
        assertEquals(3, white, "the two children and the neutral ancestor fill white");
        assertEquals("style=filled fillcolor=white;", lines.get(lines.indexOf("label=\"org.refactorfirst\";") + 1));
        assertEquals(
                "style=filled fillcolor=pink;",
                lines.get(lines.indexOf("label=\"org.refactorfirst.graphbuilder\";") + 1));
        assertEquals(
                "style=filled fillcolor=white;",
                lines.get(lines.indexOf("label=\"org.refactorfirst.graphbuilder.metrics\";") + 1));
        assertEquals(
                "style=filled fillcolor=white;",
                lines.get(lines.indexOf("label=\"org.refactorfirst.graphbuilder.visitor\";") + 1));
    }

    // ------------------------------------------------------------------
    // degenerate hierarchies
    // ------------------------------------------------------------------

    @DisplayName("empty and null hierarchies render a bare digraph header and footer")
    @Test
    void buildNestedDot_rendersEmptyHierarchyAsBareDigraph() {
        // Given: an empty hierarchy and a null hierarchy
        HierarchyDTO empty =
                HierarchyDTO.builder().packages(List.of()).edges(List.of()).build();

        // When: both are rendered
        String emptyDot = NestedDotBuilder.buildNestedDot(empty, "", true);
        String nullDot = NestedDotBuilder.buildNestedDot(null, "", true);

        // Then: both produce the bare digraph skeleton
        assertEquals(golden("empty-hierarchy.dot"), emptyDot);
        assertEquals(golden("empty-hierarchy.dot"), nullDot);
    }
}
