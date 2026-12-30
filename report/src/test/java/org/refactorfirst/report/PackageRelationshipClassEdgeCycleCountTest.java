package org.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.jgrapht.Graph;
import org.jgrapht.graph.AsSubgraph;
import org.jgrapht.graph.DefaultDirectedWeightedGraph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.refactorfirst.dsm.CircularReferenceChecker;
import org.refactorfirst.graphbuilder.CodebaseGraphDTO;
import org.refactorfirst.graphbuilder.VertexInfo;
import org.refactorfirst.report.model.ClassRelationshipDTO;

/**
 * The nested class relationships inside a package relationship (the "class relationships to
 * remove to break the package relationship") are generally not part of the class feedback arc
 * set, so {@code classEdgeCycleCounts} — which {@code CycleRemovalComputer} populates only for
 * feedback-arc-set edges — never contains them. Reporting {@code 0} for such edges falsely
 * claims membership in zero class cycles. These tests pin that the nested DTOs carry the real
 * class-cycle membership, calculated from the already-available {@code classCycles}.
 */
class PackageRelationshipClassEdgeCycleCountTest {

    private static final String PKG_A = "org.example.pkgA";
    private static final String PKG_B = "org.example.pkgB";
    private static final String ALPHA = PKG_A + ".Alpha";
    private static final String BETA = PKG_B + ".Beta";
    private static final String DELTA = PKG_A + ".Delta";

    /** Alpha and Beta form a 2-cycle; Delta -> Beta hangs off the cycle and is in no cycle. */
    private Graph<VertexInfo, DefaultWeightedEdge> createClassGraph() {
        Graph<VertexInfo, DefaultWeightedEdge> classGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        classGraph.addVertex(VertexInfo.forName(ALPHA));
        classGraph.addVertex(VertexInfo.forName(BETA));
        classGraph.addVertex(VertexInfo.forName(DELTA));

        DefaultWeightedEdge alphaToBeta = classGraph.addEdge(VertexInfo.forName(ALPHA), VertexInfo.forName(BETA));
        classGraph.setEdgeWeight(alphaToBeta, 5);
        DefaultWeightedEdge betaToAlpha = classGraph.addEdge(VertexInfo.forName(BETA), VertexInfo.forName(ALPHA));
        classGraph.setEdgeWeight(betaToAlpha, 2);
        DefaultWeightedEdge deltaToBeta = classGraph.addEdge(VertexInfo.forName(DELTA), VertexInfo.forName(BETA));
        classGraph.setEdgeWeight(deltaToBeta, 1);

        return classGraph;
    }

    /** Creates a DTO mock with no source paths so relationships render without file links. */
    private CodebaseGraphDTO mockDto() {
        CodebaseGraphDTO dto = Mockito.mock(CodebaseGraphDTO.class);
        Mockito.when(dto.getClassToSourceFilePathMapping()).thenReturn(new HashMap<>());
        return dto;
    }

    /** Verifies nested relationships count detected class cycles even outside the feedback arc set. */
    @DisplayName("nested class relationships report their real class-cycle membership, not a defaulted zero")
    @Test
    void buildClassRelationshipsToBreakPackage_reportsActualCycleMembership() throws Exception {
        // Given: a class graph whose Alpha -> Beta and Beta -> Alpha edges participate in the
        // Alpha/Beta class cycle, and a Delta -> Beta edge that participates in no cycle
        Graph<VertexInfo, DefaultWeightedEdge> classGraph = createClassGraph();
        DefaultWeightedEdge alphaToBeta = classGraph.getEdge(VertexInfo.forName(ALPHA), VertexInfo.forName(BETA));
        DefaultWeightedEdge betaToAlpha = classGraph.getEdge(VertexInfo.forName(BETA), VertexInfo.forName(ALPHA));
        DefaultWeightedEdge deltaToBeta = classGraph.getEdge(VertexInfo.forName(DELTA), VertexInfo.forName(BETA));

        JsonGenerator generator = new JsonGenerator();
        generator.classGraph = classGraph;
        // The class cycles, built the same way CycleRemovalComputer builds them
        Map<VertexInfo, AsSubgraph<VertexInfo, DefaultWeightedEdge>> cycles =
                new CircularReferenceChecker<VertexInfo, DefaultWeightedEdge>().getCycles(classGraph);
        generator.classCycles = cycles;
        assertEquals(1, cycles.size(), "Test graph must contain exactly one class cycle");
        assertEquals(
                1,
                cycles.values().stream()
                        .filter(c -> c.containsEdge(alphaToBeta))
                        .count(),
                "The Alpha -> Beta edge must be a member of the class cycle");

        // The nested edges are absent from classEdgeCycleCounts (which only covers
        // feedback-arc-set edges), so their membership must be calculated from classCycles
        Set<DefaultWeightedEdge> classEdgesInPackageRelationship = new LinkedHashSet<>();
        classEdgesInPackageRelationship.add(alphaToBeta);
        classEdgesInPackageRelationship.add(betaToAlpha);
        classEdgesInPackageRelationship.add(deltaToBeta);

        // When: the nested class-relationship DTOs are built for the package edge
        var relationships = generator.buildClassRelationshipsToBreakPackage(classEdgesInPackageRelationship, mockDto());

        // Then: each nested DTO reports its real class-cycle membership
        ClassRelationshipDTO alphaToBetaDto = relationships.stream()
                .filter(r -> r.getSourceClass().equals(ALPHA))
                .findFirst()
                .orElseThrow();
        ClassRelationshipDTO betaToAlphaDto = relationships.stream()
                .filter(r -> r.getSourceClass().equals(BETA))
                .findFirst()
                .orElseThrow();
        ClassRelationshipDTO deltaToBetaDto = relationships.stream()
                .filter(r -> r.getSourceClass().equals(DELTA))
                .findFirst()
                .orElseThrow();

        assertEquals(1, alphaToBetaDto.getCycleCount(), "Alpha -> Beta is in the class cycle, so its count must be 1");
        assertEquals(1, betaToAlphaDto.getCycleCount(), "Beta -> Alpha is in the class cycle, so its count must be 1");
        assertEquals(0, deltaToBetaDto.getCycleCount(), "Delta -> Beta is in no class cycle, so its count must be 0");
    }
}
