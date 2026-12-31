package org.refactorfirst.graphbuilder;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector.ClassDisharmony;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector.MethodDisharmony;

/**
 * Data transfer object containing the complete codebase graph analysis results.
 * Includes class and package reference graphs, class-to-package relationships,
 * source file mappings, and detected disharmonies (antipatterns).
 */
@Getter
@EqualsAndHashCode
@ToString
public class CodebaseGraphDTO {

    private final Graph<VertexInfo, DefaultWeightedEdge> classReferencesGraph;
    private final Graph<VertexInfo, DefaultWeightedEdge> packageReferencesGraph;
    private final Map<DefaultWeightedEdge, Set<DefaultWeightedEdge>> classRelationshipsInPackageRelationship;
    // used for looking up files where classes reside
    private final Map<String, String> classToSourceFilePathMapping;

    private final List<ClassDisharmony> classDisharmonies;
    private final List<MethodDisharmony> methodDisharmonies;

    /**
     * Creates a new CodebaseGraphDTO.
     *
     * @param classReferencesGraph                    the class reference graph
     *                                            (vertices are {@link VertexInfo})
     * @param packageReferencesGraph                  the package reference graph
     *                                            (vertices are {@link VertexInfo})
     * @param classRelationshipsInPackageRelationship the class-to-package relationships
     * @param classToSourceFilePathMapping            the class to source file path mapping
     * @param classDisharmonies                       the list of class disharmonies
     * @param methodDisharmonies                      the list of method disharmonies
     */
    public CodebaseGraphDTO(
            Graph<VertexInfo, DefaultWeightedEdge> classReferencesGraph,
            Graph<VertexInfo, DefaultWeightedEdge> packageReferencesGraph,
            Map<DefaultWeightedEdge, Set<DefaultWeightedEdge>> classRelationshipsInPackageRelationship,
            Map<String, String> classToSourceFilePathMapping,
            List<ClassDisharmony> classDisharmonies,
            List<MethodDisharmony> methodDisharmonies) {
        this.classReferencesGraph = classReferencesGraph;
        this.packageReferencesGraph = packageReferencesGraph;
        this.classRelationshipsInPackageRelationship = classRelationshipsInPackageRelationship;
        this.classToSourceFilePathMapping = classToSourceFilePathMapping;
        this.classDisharmonies = classDisharmonies;
        this.methodDisharmonies = methodDisharmonies;
    }

    /**
     * Returns class disharmonies filtered by type.
     *
     * @param disharmonyType the disharmony type to filter by
     * @return list of matching class disharmonies
     */
    public List<ClassDisharmony> getClassDisharmoniesOfType(String disharmonyType) {
        return classDisharmonies.stream()
                .filter(d -> disharmonyType.equals(d.getDisharmonyType()))
                .collect(Collectors.toList());
    }

    /**
     * Returns method disharmonies filtered by type.
     *
     * @param disharmonyType the disharmony type to filter by
     * @return list of matching method disharmonies
     */
    public List<MethodDisharmony> getMethodDisharmoniesOfType(String disharmonyType) {
        return methodDisharmonies.stream()
                .filter(d -> disharmonyType.equals(d.getDisharmonyType()))
                .collect(Collectors.toList());
    }
}
