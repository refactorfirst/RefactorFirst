package org.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultDirectedWeightedGraph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.refactorfirst.cbc.CycleNode;
import org.refactorfirst.cbc.RankedCycle;
import org.refactorfirst.graphbuilder.CodebaseGraphDTO;
import org.refactorfirst.graphbuilder.VertexInfo;

/**
 * Reporting smoke test for Kotlin source files.
 *
 * <p>This Kotlin case is added to
 * {@code HtmlReportTest} (the existing {@link #buildClassCycleDot} Java test
 * only), with the expectation that {@link HtmlReport} / {@link SimpleHtmlReport}
 * require no production change — the report renders the
 * {@link CodebaseGraphDTO#getClassToSourceFilePathMapping()} entries verbatim
 * into {@code URL="..."} links, so a Kotlin class whose mapping entry ends in
 * {@code .kt} simply renders an {@code .kt} source-path link in the DOT
 * output without any code path branching on the file extension.
 *
 * <p>This test pins that behaviour:
 *
 * <ol>
 *   <li>Build a synthetic class graph + {@link RankedCycle} mirroring
 *       {@link HtmlReportTest#buildClassCycleDot}'s Java triangle, but with
 *       Kotlin-style FQNs ({@code com.kotlin.cycles.KotlinCycleA/B/C}).</li>
 *   <li>Populate the {@code classToSourceFilePathMapping} mock with paths
 *       ending in {@code .kt} (mirroring what the source-path mapping
 *       on a Kotlin-enabled run).</li>
 *   <li>Assert {@link HtmlReport#buildClassCycleDot} produces DOT with the
 *       exact {@code .kt} URLs — proving no report-side change is needed
 *       and no character of the output differs in shape between Java and
 *       Kotlin source paths.</li>
 * </ol>
 *
 * <p>This is the full Kotlin reporting smoke test — a test against the
 * report renderer's class-cycle DOT path. There is intentionally no
 * end-to-end test invoking {@link SimpleHtmlReport#execute} here because
 * that path requires a real git repo plus CSS/JS rendering machinery
 * already covered by {@link HtmlReportTest}'s existing Java case — adding
 * a Kotlin twin would duplicate the Kotlin cycle-round-trip coverage
 * without exercising any additional report-side code.
 */
class HtmlReportKotlinTest {

    /** Verifies cycle DOT preserves Kotlin source links and edge weights while omitting redundant labels. */
    @DisplayName("HtmlReport.buildClassCycleDot emits .kt URLs from Kotlin source-path mapping")
    @Test
    void buildClassCycleDot_kotlinSourcePaths() {
        Graph<VertexInfo, DefaultWeightedEdge> classGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        // Ids encode full class names; labels keep their original simple names.
        String a = "com.kotlin.cycles.KotlinCycleA";
        String b = "com.kotlin.cycles.KotlinCycleB";
        String c = "com.kotlin.cycles.KotlinCycleC";
        classGraph.addVertex(VertexInfo.forName(a));
        classGraph.addVertex(VertexInfo.forName(b));
        classGraph.addVertex(VertexInfo.forName(c));
        classGraph.addEdge(VertexInfo.forName(a), VertexInfo.forName(b));
        classGraph.addEdge(VertexInfo.forName(b), VertexInfo.forName(c));
        classGraph.addEdge(VertexInfo.forName(c), VertexInfo.forName(a));
        classGraph.setEdgeWeight(VertexInfo.forName(a), VertexInfo.forName(b), 2);

        List<CycleNode> cycleNodes = new ArrayList<>();
        RankedCycle rankedCycle = new RankedCycle(
                "KotlinCycle",
                classGraph.vertexSet().stream()
                        .map(VertexInfo::getName)
                        .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new)),
                classGraph.edgeSet(),
                cycleNodes);

        HtmlReport htmlReport = new HtmlReport();
        CodebaseGraphDTO dto = mock(CodebaseGraphDTO.class);
        HashMap<String, String> map = new HashMap<>();
        // Mirror the existing Java case: paths in the mapping are absolute
        // (start with "/") so the renderer's `repoUrl + path` produces a
        // well-formed URL.
        map.put(a, "/src/main/kotlin/com/kotlin/cycles/KotlinCycleA.kt");
        map.put(b, "/src/main/kotlin/com/kotlin/cycles/KotlinCycleB.kt");
        map.put(c, "/src/main/kotlin/com/kotlin/cycles/KotlinCycleC.kt");
        when(dto.getClassToSourceFilePathMapping()).thenReturn(map);

        String repoUrl = "https://github.com/refactorfirst/RefactorFirst/blob";
        String dot = htmlReport.buildRawClassCycleDot(classGraph, rankedCycle, repoUrl, dto);

        // The single-child chain com -> com.kotlin -> com.kotlin.cycles collapses into one
        // cluster labelled with the deepest package, so the classes nest directly inside it.
        String expectedDot = ("strict digraph G {\n"
                        + "subgraph %s {\n"
                        + "label=\"com.kotlin.cycles\";\n"
                        + "style=filled fillcolor=white;\n"
                        + "class_com_002ekotlin_002ecycles_002eKotlinCycleA [ label=\"KotlinCycleA\" shape=ellipse URL=\"https://github.com/refactorfirst/RefactorFirst/blob/src/main/kotlin/com/kotlin/cycles/KotlinCycleA.kt\" target=\"_blank\"];\n"
                        + "class_com_002ekotlin_002ecycles_002eKotlinCycleB [ label=\"KotlinCycleB\" shape=ellipse URL=\"https://github.com/refactorfirst/RefactorFirst/blob/src/main/kotlin/com/kotlin/cycles/KotlinCycleB.kt\" target=\"_blank\"];\n"
                        + "class_com_002ekotlin_002ecycles_002eKotlinCycleC [ label=\"KotlinCycleC\" shape=ellipse URL=\"https://github.com/refactorfirst/RefactorFirst/blob/src/main/kotlin/com/kotlin/cycles/KotlinCycleC.kt\" target=\"_blank\"];\n"
                        + "}\n"
                        + "class_com_002ekotlin_002ecycles_002eKotlinCycleA -> class_com_002ekotlin_002ecycles_002eKotlinCycleB [ label = \"2\" weight = \"2\" ];\n"
                        + "class_com_002ekotlin_002ecycles_002eKotlinCycleB -> class_com_002ekotlin_002ecycles_002eKotlinCycleC [ label = \"1\" weight = \"1\" ];\n"
                        + "class_com_002ekotlin_002ecycles_002eKotlinCycleC -> class_com_002ekotlin_002ecycles_002eKotlinCycleA [ label = \"1\" weight = \"1\" ];\n"
                        + "}")
                .formatted(HierarchyBuilder.clusterId("com.kotlin.cycles"));

        assertEquals(expectedDot, dot);
    }
}
