package org.refactorfirst.graphbuilder;

import java.io.IOException;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultDirectedWeightedGraph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.refactorfirst.graphbuilder.graphbuilder.CSharpSourceFileGraphBuilder;
import org.refactorfirst.graphbuilder.graphbuilder.JavaSourceFileGraphBuilder;
import org.refactorfirst.graphbuilder.graphbuilder.KotlinSourceFileGraphBuilder;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector.ClassDisharmony;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector.MethodDisharmony;

/**
 * Orchestrates Java and Kotlin source-file graph builders, merging
 * their independent {@link CodebaseGraphDTO}s into a single unified
 * graph. Kotlin analysis runs unconditionally; producing it requires
 * {@code org.openrewrite:rewrite-kotlin} on the classpath (a compile
 * dependency of this module).
 *
 * <p>If the Kotlin build throws (parse error, IO failure, etc.), the
 * composite falls back to returning the Java-only DTO and logs a
 * warning.
 */
@Slf4j
public class CompositeGraphBuilder {

    private final CSharpSourceFileGraphBuilder csharpBuilder;

    public CompositeGraphBuilder() {
        this(new CSharpSourceFileGraphBuilder());
    }

    /** For tests: lets the C# reader be replaced so no .NET process is needed. */
    CompositeGraphBuilder(CSharpSourceFileGraphBuilder csharpBuilder) {
        this.csharpBuilder = csharpBuilder;
    }

    /**
     * Builds a unified graph for Java and Kotlin source files in a repository.
     *
     * @param repositoryPath      path to the source directory
     * @param excludeTests        whether to exclude test files
     * @param testSourceDirectory test source directory pattern
     * @return the combined Java and Kotlin codebase graph
     * @throws IllegalArgumentException if {@code repositoryPath} is null or empty
     * @throws IOException if source analysis fails
     */
    public CodebaseGraphDTO getCodebaseGraphDTO(String repositoryPath, boolean excludeTests, String testSourceDirectory)
            throws IOException {
        if (repositoryPath == null || repositoryPath.isEmpty()) {
            throw new IllegalArgumentException("Source directory cannot be null or empty");
        }

        GraphBuilderConfig config = GraphBuilderConfig.builder()
                .excludeTests(excludeTests)
                .testSourceDirectory(testSourceDirectory)
                .build();

        return getCodebaseGraphDTO(repositoryPath, config);
    }

    /**
     * Build a unified {@link CodebaseGraphDTO} from a directory that may contain
     * both Java and Kotlin source files.
     *
     * @param repositoryPath path to the source directory
     * @param config         graph-builder configuration
     * @return a merged CodebaseGraphDTO
     * @throws IOException if parsing fails
     */
    public CodebaseGraphDTO getCodebaseGraphDTO(String repositoryPath, GraphBuilderConfig config) throws IOException {
        String repositoryRoot = config.getRepositoryRoot() != null ? config.getRepositoryRoot() : "";
        return getCodebaseGraphDTO(repositoryPath, repositoryRoot, config);
    }

    /**
     * Build a unified {@link CodebaseGraphDTO} from a directory that may contain
     * both Java and Kotlin source files, with explicit repository root for
     * URL canonicalization in multi-module projects.
     *
     * @param repositoryPath     path to the source directory (source root)
     * @param repositoryRoot     path to the Git repository root for URL canonicalization;
     *                           may be empty or equal to repositoryPath for single-module projects
     * @param config             graph-builder configuration
     * @return a merged CodebaseGraphDTO
     * @throws IOException if parsing fails
     */
    public CodebaseGraphDTO getCodebaseGraphDTO(String repositoryPath, String repositoryRoot, GraphBuilderConfig config)
            throws IOException {
        // Always build the Java graph
        JavaSourceFileGraphBuilder javaBuilder = new JavaSourceFileGraphBuilder();
        CodebaseGraphDTO javaDto = javaBuilder.buildGraph(repositoryPath, repositoryRoot, config);

        // Always build the Kotlin graph and merge. rewrite-kotlin is a
        // compile dependency of this module, so the Kotlin parser is always
        // on the classpath; a failure here (parse error, IO, etc.) falls back
        // to the Java-only graph.
        CodebaseGraphDTO merged = javaDto;
        try {
            KotlinSourceFileGraphBuilder kotlinBuilder = new KotlinSourceFileGraphBuilder();
            CodebaseGraphDTO kotlinDto = kotlinBuilder.buildGraph(repositoryPath, repositoryRoot, config);
            merged = merge(javaDto, kotlinDto);
        } catch (Exception e) {
            log.warn("Kotlin analysis failed; falling back to Java-only graph", e);
        }

        // C# needs .NET and a separate extractor program, so it is only attempted when the
        // folder holds a solution or project. A failure here never costs the Java/Kotlin result.
        try {
            if (csharpBuilder.hasCSharpSources(repositoryPath)) {
                CodebaseGraphDTO csharpDto = csharpBuilder.buildGraph(repositoryPath, repositoryRoot, config);
                merged = merge(merged, csharpDto);
            }
        } catch (IOException e) {
            // Expected failures (no extractor configured, .NET missing, bad facts file) explain themselves.
            log.warn("C# analysis failed; continuing without C#: {}", e.getMessage());
        } catch (Exception e) {
            log.warn("C# analysis failed; continuing without C#", e);
        }
        return merged;
    }

    /**
     * Build a unified {@link CodebaseGraphDTO} from a directory that may contain
     * both Java and Kotlin source files, with explicit repository root for
     * URL canonicalization in multi-module projects.
     *
     * @param repositoryPath     path to the source directory
     * @param repositoryRoot     path to the Git repository root for URL canonicalization;
     *                           may be empty or equal to repositoryPath for single-module projects
     * @param excludeTests      whether to exclude test files
     * @param testSourceDirectory test source directory pattern
     * @return a merged CodebaseGraphDTO
     * @throws IOException if parsing fails
     */
    public CodebaseGraphDTO getCodebaseGraphDTO(
            String repositoryPath, String repositoryRoot, boolean excludeTests, String testSourceDirectory)
            throws IOException {
        if (repositoryPath == null || repositoryPath.isEmpty()) {
            throw new IllegalArgumentException("Source directory cannot be null or empty");
        }

        GraphBuilderConfig config = GraphBuilderConfig.builder()
                .excludeTests(excludeTests)
                .testSourceDirectory(testSourceDirectory)
                .build();

        return getCodebaseGraphDTO(repositoryPath, repositoryRoot, config);
    }

    /**
     * Combines Java and Kotlin graphs, source mappings, and disharmonies.
     *
     * <p>Shared edge weights are summed before unattributed vertices are reconciled,
     * locations are hydrated, and package-to-class relationships are rebuilt.
     *
     * @param javaDto the Java analysis result
     * @param kotlinDto the Kotlin analysis result
     * @return the unified codebase graph
     */
    static CodebaseGraphDTO merge(CodebaseGraphDTO javaDto, CodebaseGraphDTO kotlinDto) {
        Graph<VertexInfo, DefaultWeightedEdge> mergedClassGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        Graph<VertexInfo, DefaultWeightedEdge> mergedPackageGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        Map<DefaultWeightedEdge, Set<DefaultWeightedEdge>> mergedClassRelationships = new HashMap<>();
        Map<String, String> mergedSourcePathMapping = new HashMap<>();

        // Merge Java class graph
        mergeGraph(javaDto.getClassReferencesGraph(), mergedClassGraph);
        mergeGraph(kotlinDto.getClassReferencesGraph(), mergedClassGraph);

        // Merge package graph
        mergeGraph(javaDto.getPackageReferencesGraph(), mergedPackageGraph);
        mergeGraph(kotlinDto.getPackageReferencesGraph(), mergedPackageGraph);

        // Merge class-to-package-relationship mapping
        mergeClassRelationships(
                javaDto,
                javaDto.getClassReferencesGraph(),
                mergedPackageGraph,
                mergedClassGraph,
                mergedClassRelationships);
        mergeClassRelationships(
                kotlinDto,
                kotlinDto.getClassReferencesGraph(),
                mergedPackageGraph,
                mergedClassGraph,
                mergedClassRelationships);

        // Merge source path mapping
        mergedSourcePathMapping.putAll(javaDto.getClassToSourceFilePathMapping());
        mergedSourcePathMapping.putAll(kotlinDto.getClassToSourceFilePathMapping());

        // Merge disharmonies
        List<ClassDisharmony> mergedClassDisharmonies = new ArrayList<>();
        mergedClassDisharmonies.addAll(javaDto.getClassDisharmonies());
        mergedClassDisharmonies.addAll(kotlinDto.getClassDisharmonies());

        List<MethodDisharmony> mergedMethodDisharmonies = new ArrayList<>();
        mergedMethodDisharmonies.addAll(javaDto.getMethodDisharmonies());
        mergedMethodDisharmonies.addAll(kotlinDto.getMethodDisharmonies());

        // Map anonymous/synthetic class vertices to their enclosing class's source path
        // so they are not treated as fabricated external vertices during reconciliation.
        // Anonymous classes (Outer$1, Outer$) and Kotlin <anonymous> are first-class
        // graph members with known source origins (the enclosing class's file).
        mapAnonymousVerticesToEnclosingSourcePath(mergedClassGraph, mergedSourcePathMapping);

        // Reconcile fabricated cross-language vertices against real declarations
        reconcileUnattributedVertices(mergedClassGraph, mergedPackageGraph, mergedSourcePathMapping);

        // Populate VertexInfo locations on the merged graphs now that the
        // anonymous-vertex mapping and reconciliation passes are complete
        VertexInfoHydrator.hydrate(mergedClassGraph, mergedPackageGraph, mergedSourcePathMapping);

        // Rebuild class relationships after reconciliation since vertex contraction
        // may have removed/replaced edges referenced in the relationship map
        rebuildClassRelationshipsAfterReconciliation(mergedClassGraph, mergedPackageGraph, mergedClassRelationships);

        return new CodebaseGraphDTO(
                mergedClassGraph,
                mergedPackageGraph,
                mergedClassRelationships,
                mergedSourcePathMapping,
                mergedClassDisharmonies,
                mergedMethodDisharmonies);
    }

    /**
     * Reconciles fabricated unattributed vertices (created by {@link UnattributedTypeFqnResolver})
     * against real declarations in the merged source path mapping.
     * <p>
     * When a type reference cannot be attributed (e.g., a Java file referencing a Kotlin class
     * outside the parser's classpath), {@link UnattributedTypeFqnResolver} fabricates an FQN using
     * the caller's package. This method finds such fabricated vertices by looking for vertices
     * that are NOT in the source path mapping but whose simple name matches exactly one real
     * class in the mapping. When a unique match is found, the fabricated vertex is contracted
     * into the canonical vertex: edges are redirected and weights summed.
     * </p>
     * <p>
     * <strong>External class removal:</strong> Fabricated vertices with <strong>zero matching
     * real declarations</strong> (i.e., truly external library classes like JavaFX) are removed
     * entirely from the class graph, along with their edges. This prevents external classes
     * from appearing in the codebase graph due to package fabrication.
     * </p>
     * <p>
     * This also recovers cross-package edges in the package graph that were previously
     * lost because the fabricated vertex's package matched the caller's package.
     * </p>
     *
     * @param classGraph the merged class graph to reconcile
     * @param packageGraph the merged package graph to update with recovered cross-package edges
     * @param sourcePathMapping the merged mapping of FQN to source file path (only real declarations)
     */
    static void reconcileUnattributedVertices(
            Graph<VertexInfo, DefaultWeightedEdge> classGraph,
            Graph<VertexInfo, DefaultWeightedEdge> packageGraph,
            Map<String, String> sourcePathMapping) {
        // Build index: simple name -> list of canonical FQNs that have a source mapping
        Map<String, List<String>> bySimpleName = new HashMap<>();
        for (String fqn : sourcePathMapping.keySet()) {
            String simpleName = simpleName(fqn);
            bySimpleName.computeIfAbsent(simpleName, k -> new ArrayList<>()).add(fqn);
        }

        // Find fabricated vertices: vertices in classGraph but NOT in sourcePathMapping
        Set<String> verticesToCheck = new HashSet<>();
        for (VertexInfo vertex : classGraph.vertexSet()) {
            verticesToCheck.add(vertex.getName());
        }
        verticesToCheck.removeAll(sourcePathMapping.keySet());

        for (String fabricatedFqn : verticesToCheck) {
            String simpleName = simpleName(fabricatedFqn);
            String fabricatedPkg = packageName(fabricatedFqn);
            List<String> candidates = bySimpleName.get(simpleName);

            String canonicalFqn = null;

            if (candidates != null && !candidates.isEmpty()) {
                if (candidates.size() == 1) {
                    // Unique match: reconcile with canonical vertex
                    canonicalFqn = candidates.get(0);
                } else {
                    // MULTIPLE CANDIDATES: Try package-aware matching
                    // Prefer candidate whose package matches the fabricated vertex's package
                    for (String candidate : candidates) {
                        if (packageName(candidate).equals(fabricatedPkg)) {
                            canonicalFqn = candidate;
                            break;
                        }
                    }
                    // If no package match, leave ambiguous (don't reconcile)
                }

                if (canonicalFqn != null && !canonicalFqn.equals(fabricatedFqn)) {
                    contractVertex(classGraph, packageGraph, fabricatedFqn, canonicalFqn);
                }
            } else {
                // ZERO MATCH: This is an external class (e.g., JavaFX) that was fabricated
                // into the caller's package. Remove it entirely.
                removeFabricatedExternalVertex(classGraph, packageGraph, fabricatedFqn);
            }
            // If multiple candidates and no package match, leave fabricated vertex untouched
            // (could be two real classes with same simple name in different packages)
        }
    }

    /**
     * Removes a fabricated vertex that corresponds to an external class.
     * Also removes all its incoming/outgoing edges.
     *
     * @param classGraph the class graph
     * @param packageGraph the package graph
     * @param fabricatedFqn the FQN of the fabricated vertex to remove
     */
    private static void removeFabricatedExternalVertex(
            Graph<VertexInfo, DefaultWeightedEdge> classGraph,
            Graph<VertexInfo, DefaultWeightedEdge> packageGraph,
            String fabricatedFqn) {
        VertexInfo fabricatedVertex = VertexInfo.forName(fabricatedFqn);
        // Remove all incoming edges
        Set<DefaultWeightedEdge> incomingEdges = new HashSet<>(classGraph.incomingEdgesOf(fabricatedVertex));
        for (DefaultWeightedEdge edge : incomingEdges) {
            classGraph.removeEdge(edge);
        }

        // Remove all outgoing edges
        Set<DefaultWeightedEdge> outgoingEdges = new HashSet<>(classGraph.outgoingEdgesOf(fabricatedVertex));
        for (DefaultWeightedEdge edge : outgoingEdges) {
            classGraph.removeEdge(edge);
        }

        // Remove the vertex
        classGraph.removeVertex(fabricatedVertex);

        // Note: We don't modify packageGraph here since the fabricated vertex's
        // package matched the caller's package (which is a real codebase package).
        // The package graph edge was a self-edge or intra-package edge anyway.
        // If cross-package edges were created, they would be from one codebase
        // package to another, which is valid.
    }

    private static String simpleName(String fqn) {
        int lastDot = fqn.lastIndexOf('.');
        return lastDot >= 0 ? fqn.substring(lastDot + 1) : fqn;
    }

    /**
     * Redirects a fabricated vertex's edges to its canonical declaration, summing duplicate weights.
     * Self-loops introduced by contraction are dropped, and new cross-package edges are recorded.
     */
    private static void contractVertex(
            Graph<VertexInfo, DefaultWeightedEdge> classGraph,
            Graph<VertexInfo, DefaultWeightedEdge> packageGraph,
            String fabricatedFqn,
            String canonicalFqn) {
        VertexInfo fabricatedVertex = VertexInfo.forName(fabricatedFqn);
        VertexInfo canonicalVertex = VertexInfo.forName(canonicalFqn);
        // Ensure canonical vertex exists in classGraph
        if (!classGraph.containsVertex(canonicalVertex)) {
            classGraph.addVertex(canonicalVertex);
        }

        // Redirect incoming edges to fabricated -> canonical
        Set<DefaultWeightedEdge> incomingEdges = new HashSet<>(classGraph.incomingEdgesOf(fabricatedVertex));
        for (DefaultWeightedEdge edge : incomingEdges) {
            VertexInfo source = classGraph.getEdgeSource(edge);
            double weight = classGraph.getEdgeWeight(edge);
            classGraph.removeEdge(edge);

            if (source.equals(canonicalVertex)) {
                // Contraction would create a self-loop; drop the edge.
                continue;
            }
            if (!classGraph.containsEdge(source, canonicalVertex)) {
                DefaultWeightedEdge newEdge = classGraph.addEdge(source, canonicalVertex);
                classGraph.setEdgeWeight(newEdge, weight);
                // Add corresponding package edge if cross-package
                addPackageEdgeIfCrossPackage(packageGraph, source, canonicalVertex);
            } else {
                DefaultWeightedEdge existingEdge = classGraph.getEdge(source, canonicalVertex);
                classGraph.setEdgeWeight(existingEdge, classGraph.getEdgeWeight(existingEdge) + weight);
            }
        }

        // Redirect outgoing edges from fabricated -> canonical
        Set<DefaultWeightedEdge> outgoingEdges = new HashSet<>(classGraph.outgoingEdgesOf(fabricatedVertex));
        for (DefaultWeightedEdge edge : outgoingEdges) {
            VertexInfo target = classGraph.getEdgeTarget(edge);
            double weight = classGraph.getEdgeWeight(edge);
            classGraph.removeEdge(edge);

            if (target.equals(canonicalVertex)) {
                // Contraction would create a self-loop; drop the edge.
                continue;
            }
            if (!classGraph.containsEdge(canonicalVertex, target)) {
                DefaultWeightedEdge newEdge = classGraph.addEdge(canonicalVertex, target);
                classGraph.setEdgeWeight(newEdge, weight);
                // Add corresponding package edge if cross-package
                addPackageEdgeIfCrossPackage(packageGraph, canonicalVertex, target);
            } else {
                DefaultWeightedEdge existingEdge = classGraph.getEdge(canonicalVertex, target);
                classGraph.setEdgeWeight(existingEdge, classGraph.getEdgeWeight(existingEdge) + weight);
            }
        }

        // Remove the fabricated vertex
        classGraph.removeVertex(fabricatedVertex);
    }

    /** Adds or increments a package edge when both class endpoints have distinct, nonempty packages. */
    private static void addPackageEdgeIfCrossPackage(
            Graph<VertexInfo, DefaultWeightedEdge> packageGraph, VertexInfo classSource, VertexInfo classTarget) {
        String pkgSource = packageName(classSource.getName());
        String pkgTarget = packageName(classTarget.getName());
        if (!pkgSource.isEmpty() && !pkgTarget.isEmpty() && !pkgSource.equals(pkgTarget)) {
            VertexInfo pkgSourceVertex = VertexInfo.forName(pkgSource);
            VertexInfo pkgTargetVertex = VertexInfo.forName(pkgTarget);
            if (!packageGraph.containsVertex(pkgSourceVertex)) {
                packageGraph.addVertex(pkgSourceVertex);
            }
            if (!packageGraph.containsVertex(pkgTargetVertex)) {
                packageGraph.addVertex(pkgTargetVertex);
            }
            if (!packageGraph.containsEdge(pkgSourceVertex, pkgTargetVertex)) {
                DefaultWeightedEdge newEdge = packageGraph.addEdge(pkgSourceVertex, pkgTargetVertex);
                packageGraph.setEdgeWeight(newEdge, 1);
            } else {
                DefaultWeightedEdge existingEdge = packageGraph.getEdge(pkgSourceVertex, pkgTargetVertex);
                packageGraph.setEdgeWeight(existingEdge, packageGraph.getEdgeWeight(existingEdge) + 1);
            }
        }
    }

    private static String packageName(String fqn) {
        int lastDot = fqn.lastIndexOf('.');
        return lastDot >= 0 ? fqn.substring(0, lastDot) : "";
    }

    /** Copies source vertices and edges into the target, adding weights for edges already present. */
    private static void mergeGraph(
            Graph<VertexInfo, DefaultWeightedEdge> source, Graph<VertexInfo, DefaultWeightedEdge> target) {
        // Add vertices
        for (VertexInfo vertex : source.vertexSet()) {
            target.addVertex(vertex);
        }
        // Add edges, preserving weights
        for (DefaultWeightedEdge edge : source.edgeSet()) {
            VertexInfo sourceVertex = source.getEdgeSource(edge);
            VertexInfo targetVertex = source.getEdgeTarget(edge);
            double weight = source.getEdgeWeight(edge);

            if (!target.containsEdge(sourceVertex, targetVertex)) {
                DefaultWeightedEdge newEdge = target.addEdge(sourceVertex, targetVertex);
                target.setEdgeWeight(newEdge, weight);
            } else {
                DefaultWeightedEdge existingEdge = target.getEdge(sourceVertex, targetVertex);
                target.setEdgeWeight(existingEdge, target.getEdgeWeight(existingEdge) + weight);
            }
        }
    }

    /** Maps a source DTO's package-to-class relationships onto the corresponding merged graph edges. */
    private static void mergeClassRelationships(
            CodebaseGraphDTO dto,
            Graph<VertexInfo, DefaultWeightedEdge> sourceClassGraph,
            Graph<VertexInfo, DefaultWeightedEdge> mergedPackageGraph,
            Graph<VertexInfo, DefaultWeightedEdge> mergedClassGraph,
            Map<DefaultWeightedEdge, Set<DefaultWeightedEdge>> mergedClassRelationships) {
        for (Map.Entry<DefaultWeightedEdge, Set<DefaultWeightedEdge>> entry :
                dto.getClassRelationshipsInPackageRelationship().entrySet()) {

            VertexInfo pkgSource = dto.getPackageReferencesGraph().getEdgeSource(entry.getKey());
            VertexInfo pkgTarget = dto.getPackageReferencesGraph().getEdgeTarget(entry.getKey());
            DefaultWeightedEdge mergedPkgEdge = mergedPackageGraph.getEdge(pkgSource, pkgTarget);
            if (mergedPkgEdge == null) {
                continue;
            }

            Set<DefaultWeightedEdge> mergedClassEdges = new HashSet<>();
            for (DefaultWeightedEdge sourceClassEdge : entry.getValue()) {
                VertexInfo classSource = sourceClassGraph.getEdgeSource(sourceClassEdge);
                VertexInfo classTarget = sourceClassGraph.getEdgeTarget(sourceClassEdge);
                DefaultWeightedEdge mergedClassEdge = mergedClassGraph.getEdge(classSource, classTarget);
                if (mergedClassEdge != null) {
                    mergedClassEdges.add(mergedClassEdge);
                }
            }

            if (!mergedClassEdges.isEmpty()) {
                mergedClassRelationships
                        .computeIfAbsent(mergedPkgEdge, k -> new HashSet<>())
                        .addAll(mergedClassEdges);
            }
        }
    }

    /**
     * Rebuilds the class relationship map after reconciliation.
     * Vertex contraction during reconciliation may have removed or replaced
     * edges that were previously referenced in the relationship map, and may
     * have created new cross-package edges. This method reconstructs the map
     * by iterating all class edges in the final merged class graph and grouping
     * them by their corresponding package edge in the merged package graph.
     */
    private static void rebuildClassRelationshipsAfterReconciliation(
            Graph<VertexInfo, DefaultWeightedEdge> mergedClassGraph,
            Graph<VertexInfo, DefaultWeightedEdge> mergedPackageGraph,
            Map<DefaultWeightedEdge, Set<DefaultWeightedEdge>> mergedClassRelationships) {
        Map<DefaultWeightedEdge, Set<DefaultWeightedEdge>> rebuilt = new HashMap<>();

        // Iterate all class edges in the final merged class graph
        for (DefaultWeightedEdge classEdge : mergedClassGraph.edgeSet()) {
            VertexInfo classSource = mergedClassGraph.getEdgeSource(classEdge);
            VertexInfo classTarget = mergedClassGraph.getEdgeTarget(classEdge);

            String pkgSource = packageName(classSource.getName());
            String pkgTarget = packageName(classTarget.getName());

            DefaultWeightedEdge pkgEdge = null;
            if (!pkgSource.isEmpty() && !pkgTarget.isEmpty()) {
                pkgEdge = mergedPackageGraph.getEdge(VertexInfo.forName(pkgSource), VertexInfo.forName(pkgTarget));
            }
            if (pkgEdge != null) {
                rebuilt.computeIfAbsent(pkgEdge, k -> new HashSet<>()).add(classEdge);
            }
        }

        mergedClassRelationships.clear();
        mergedClassRelationships.putAll(rebuilt);
    }
    /**
     * Maps anonymous/synthetic class vertices to their enclosing class's source path.
     * <p>
     * Java anonymous inner classes (e.g., {@code Outer$1}, {@code Outer$2}) and synthetic
     * classes (e.g., {@code Outer$}) are added to the class graph via {@link J.NewClass}
     * but do not have their own {@link J.ClassDeclaration}, so their source location is
     * never recorded. Kotlin anonymous objects/functions have FQNs ending in
     * {@code "<anonymous>"} and similarly lack independent source mappings.
     * </p>
     * <p>
     * This method finds such vertices and maps them to the same source file as their
     * enclosing class, ensuring they are present in {@code sourcePathMapping} before
     * {@link #reconcileUnattributedVertices} runs. This prevents them from being
     * misclassified as fabricated external vertices and incorrectly removed.
     * </p>
     *
     * @param classGraph the merged class graph
     * @param sourcePathMapping the source path mapping to populate for anonymous vertices
     */
    static void mapAnonymousVerticesToEnclosingSourcePath(
            Graph<VertexInfo, DefaultWeightedEdge> classGraph, Map<String, String> sourcePathMapping) {
        for (VertexInfo vertex : classGraph.vertexSet()) {
            String name = vertex.getName();
            // Skip if already mapped
            if (sourcePathMapping.containsKey(name)) {
                continue;
            }

            String enclosingFqn = getEnclosingClassFqn(name);
            if (enclosingFqn != null && sourcePathMapping.containsKey(enclosingFqn)) {
                // Map anonymous/synthetic vertex to enclosing class's source path
                sourcePathMapping.put(name, sourcePathMapping.get(enclosingFqn));
            }
        }
    }

    /**
     * Returns the enclosing class FQN for an anonymous/synthetic class vertex, or {@code null}
     * if the vertex is not an anonymous/synthetic class.
     * <p>
     * Handles:
     * <ul>
     *   <li>Java anonymous inner classes: {@code pkg.Outer$1} -> {@code pkg.Outer}</li>
     *   <li>Java synthetic classes: {@code pkg.Outer$} -> {@code pkg.Outer}</li>
     *   <li>Kotlin anonymous: {@code pkg.Outer.<anonymous>} -> {@code pkg.Outer}</li>
     *   <li>Kotlin top-level anonymous: {@code <anonymous>} -> {@code null} (no enclosing class)</li>
     * </ul>
     *
     * @param vertex the class graph vertex FQN
     * @return the enclosing class FQN, or {@code null} if not an anonymous/synthetic class
     */
    private static String getEnclosingClassFqn(String vertex) {
        if (vertex == null) {
            return null;
        }

        // Kotlin anonymous: trailing segment starts with "<"
        int lastDot = vertex.lastIndexOf('.');
        String simpleName = lastDot >= 0 ? vertex.substring(lastDot + 1) : vertex;

        if (simpleName.startsWith("<")) {
            // Kotlin anonymous: "pkg.Outer.<anonymous>" or "<anonymous>"
            if (lastDot > 0) {
                // Has enclosing class/package: strip the ".<anonymous>" suffix
                return vertex.substring(0, lastDot);
            }
            return null; // Top-level "<anonymous>" has no enclosing class
        }

        // Java anonymous/synthetic: check for $ suffix after the last .
        int lastDollar = simpleName.lastIndexOf('$');
        if (lastDollar >= 0) {
            String afterDollar = simpleName.substring(lastDollar + 1);
            // Anonymous inner class: numeric suffix (Outer$1, Outer$2)
            // Synthetic class: empty suffix (Outer$)
            if (afterDollar.isEmpty() || afterDollar.matches("\\d+")) {
                // Strip the $N or $ suffix to get enclosing class
                String enclosingSimple = simpleName.substring(0, lastDollar);
                if (lastDot >= 0) {
                    return vertex.substring(0, lastDot + 1) + enclosingSimple;
                }
                return enclosingSimple; // Default package
            }
        }

        return null; // Not an anonymous/synthetic class
    }
}
