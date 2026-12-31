package org.refactorfirst.graphbuilder.metrics;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.refactorfirst.graphbuilder.DependencyCollector;
import org.refactorfirst.graphbuilder.VertexInfo;

@Getter
public class GraphMetricsCollector implements DependencyCollector {

    private final Graph<VertexInfo, DefaultWeightedEdge> classGraph;
    private final Graph<VertexInfo, DefaultWeightedEdge> packageGraph;
    private final Map<String, ClassMetrics> classMetrics = new HashMap<>();
    private final Map<String, String> classToSourceFileMapping = new HashMap<>();
    /**
     * Lazily-computed cache of {@link #hasKotlinMetrics()}; {@code null} means
     * "not yet computed". Set on first call and reused for subsequent calls
     * because {@link #finalizeMetrics()} and detection both run after the
     * visitor walk is complete and no further classes are added.
     */
    private Boolean hasKotlinMetricsCache;

    /** Maps callee full-qualified method signature → set of caller method signatures (CM). */
    private final Map<String, Set<String>> calleeToCallerMethods = new HashMap<>();
    /** Maps callee full-qualified method signature → set of caller class FQNs (CC). */
    private final Map<String, Set<String>> calleeToCallerClasses = new HashMap<>();

    /**
     * Creates a metrics collector backed by the supplied dependency graphs.
     *
     * @param classGraph the graph receiving class dependencies
     * @param packageGraph the graph receiving package dependencies
     */
    public GraphMetricsCollector(
            Graph<VertexInfo, DefaultWeightedEdge> classGraph, Graph<VertexInfo, DefaultWeightedEdge> packageGraph) {
        this.classGraph = classGraph;
        this.packageGraph = packageGraph;
    }

    /**
     * Adds or increments a class edge and records the target dependency in the source class metrics.
     *
     * @param fromClass the fully qualified source class name
     * @param toClass the fully qualified target class name
     */
    @Override
    public void addClassDependency(String fromClass, String toClass) {
        VertexInfo fromVertex = VertexInfo.forName(fromClass);
        VertexInfo toVertex = VertexInfo.forName(toClass);
        if (!classGraph.containsVertex(fromVertex)) {
            classGraph.addVertex(fromVertex);
        }
        if (!classGraph.containsVertex(toVertex)) {
            classGraph.addVertex(toVertex);
        }

        DefaultWeightedEdge edge = classGraph.getEdge(fromVertex, toVertex);
        if (edge == null) {
            edge = classGraph.addEdge(fromVertex, toVertex);
            if (edge != null) {
                classGraph.setEdgeWeight(edge, 1.0);
            }
        } else {
            double weight = classGraph.getEdgeWeight(edge);
            classGraph.setEdgeWeight(edge, weight + 1.0);
        }

        getOrCreateClassMetrics(fromClass).addDependency(toClass);
    }

    /**
     * Adds or increments a dependency between the supplied package names.
     *
     * @param fromPackage the source package name
     * @param toPackage the target package name
     * @return the newly created or existing package edge
     */
    @Override
    public DefaultWeightedEdge addPackageDependency(String fromPackage, String toPackage) {
        VertexInfo fromPackageVertex = VertexInfo.forName(fromPackage);
        VertexInfo toPackageVertex = VertexInfo.forName(toPackage);
        if (!packageGraph.containsVertex(fromPackageVertex)) {
            packageGraph.addVertex(fromPackageVertex);
        }
        if (!packageGraph.containsVertex(toPackageVertex)) {
            packageGraph.addVertex(toPackageVertex);
        }

        DefaultWeightedEdge edge = packageGraph.getEdge(fromPackageVertex, toPackageVertex);
        if (edge == null) {
            edge = packageGraph.addEdge(fromPackageVertex, toPackageVertex);
            if (edge != null) {
                packageGraph.setEdgeWeight(edge, 1.0);
            }
        } else {
            double weight = packageGraph.getEdgeWeight(edge);
            packageGraph.setEdgeWeight(edge, weight + 1.0);
        }

        return edge;
    }

    @Override
    public void recordClassLocation(String classFqn, String sourceFilePath) {
        classToSourceFileMapping.put(classFqn, sourceFilePath);
    }

    /**
     * Ensures a package vertex exists even when no dependency edge has been recorded for it.
     *
     * @param packageName the package to register
     */
    @Override
    public void registerPackage(String packageName) {
        VertexInfo packageVertex = VertexInfo.forName(packageName);
        if (!packageGraph.containsVertex(packageVertex)) {
            packageGraph.addVertex(packageVertex);
        }
    }

    /**
     * Ensures a class vertex exists independently of its dependency edges.
     *
     * @param classFqn the fully qualified class name
     */
    @Override
    public void registerClassVertex(String classFqn) {
        classGraph.addVertex(VertexInfo.forName(classFqn));
    }

    /**
     * Returns the names of all vertices currently present in the package graph.
     *
     * @return a set of package names
     */
    public Set<String> getPackagesInCodebase() {
        return packageGraph.vertexSet().stream().map(VertexInfo::getName).collect(java.util.stream.Collectors.toSet());
    }

    public void recordClassMetric(String className, String metricName, Object value) {
        // Pre-finalize path: runs in visitor order before finalizeMetrics()
        // flips the per-instance frozen flag. Mutation remains legal here.
        ClassMetrics metrics = getOrCreateClassMetrics(className);
        switch (metricName) {
            case "LOC":
                metrics.setLinesOfCode((Integer) value);
                break;
            case "NOA":
                metrics.setNumberOfAttributes((Integer) value);
                break;
            case "ATFD":
                metrics.setAccessToForeignData((Integer) value);
                break;
            case "TCC":
                metrics.setTightClassCohesion((Double) value);
                break;
            default:
                break;
        }
    }

    public void recordMethodMetric(String className, String methodSignature, String metricName, Object value) {
        ClassMetrics classMetrics = getOrCreateClassMetrics(className);
        MethodMetrics methodMetrics = classMetrics.getMethods().get(methodSignature);

        if (methodMetrics == null) {
            methodMetrics = new MethodMetrics(null, methodSignature);
            classMetrics.addMethod(methodMetrics);
        }

        switch (metricName) {
            case "LOC":
                methodMetrics.setLinesOfCode((Integer) value);
                break;
            case "CYCLO":
                methodMetrics.setCyclomaticComplexity((Integer) value);
                break;
            case "MAXNESTING":
                methodMetrics.setMaxNestingDepth((Integer) value);
                break;
            case "NOP":
                methodMetrics.setNumberOfParameters((Integer) value);
                break;
            default:
                break;
        }
    }

    /**
     * Returns {@code true} iff at least one collected {@link ClassMetrics}
     * carries a Kotlin-specific signal — i.e. {@code ClassMetrics#isDataClass()},
     * {@code ClassMetrics#isSealed()}, {@code ClassMetrics#getNumberOfExtensionFunctions()}
     * > 0, a non-empty {@link ClassMetrics#getExtensionReceiverTypes()}, or a
     * non-empty {@link ClassMetrics#getSealedHierarchyAncestors()}.
     *
     * <p>This is the gate for the Kotlin-specific disharmony detectors
     * ({@link DisharmonyDetector#detectExcessiveExtensions},
     * {@link DisharmonyDetector#detectLargeSealedHierarchy},
     * {@link DisharmonyDetector#detectDataClassWithLogic}) in the builder wiring:
     * for Java-only codebases it avoids three detector invocations — including
     * {@link DisharmonyDetector#detectLargeSealedHierarchy} which is O(N²) —
     * that would otherwise run over every Java build despite being unable to
     * flag a Java class. The Kotlin-only metric flags are {@code false}/0/empty
     * for every Java class, so when this method returns {@code false} the
     * detectors would have returned empty lists anyway — the gate is safe by
     * construction.
     *
     * <p>The result is cached after the first call. Callers should invoke this
     * only after {@link #finalizeMetrics()} has run (detection always runs
     * post-finalization); before finalization the cached value is still
     * computed on demand but may not reflect {@link #computeKotlinDerivedMetrics()}
     * derived flags such as {@code ClassMetrics#isHasExplicitLogic()}.
     *
     * @return {@code true} if any class carries a Kotlin-specific metric signal,
     *         {@code false} for an empty or Java-only collector
     */
    public boolean hasKotlinMetrics() {
        if (hasKotlinMetricsCache != null) {
            return hasKotlinMetricsCache;
        }
        boolean found = false;
        for (ClassMetrics metrics : classMetrics.values()) {
            if (metrics.isDataClass()
                    || metrics.isSealed()
                    || metrics.getNumberOfExtensionFunctions() > 0
                    || !metrics.getExtensionReceiverTypes().isEmpty()
                    || !metrics.getSealedHierarchyAncestors().isEmpty()) {
                found = true;
                break;
            }
        }
        hasKotlinMetricsCache = found;
        return found;
    }

    /**
     * Looks up the metrics recorded for a class.
     *
     * @return the class metrics, or {@code null} if no metrics are recorded
     */
    public ClassMetrics getClassMetrics(String className) {
        return classMetrics.get(className);
    }

    public Map<String, ClassMetrics> getAllClassMetrics() {
        return classMetrics;
    }

    public void recordIncomingCall(String calleeFqnSig, String callerClassFqn, String callerMethodSig) {
        calleeToCallerMethods
                .computeIfAbsent(calleeFqnSig, k -> new HashSet<>())
                .add(callerMethodSig);
        calleeToCallerClasses
                .computeIfAbsent(calleeFqnSig, k -> new HashSet<>())
                .add(callerClassFqn);
    }

    public void finalizeMetrics() {
        for (ClassMetrics metrics : classMetrics.values()) {
            metrics.calculateAccessToForeignData();
            metrics.calculateTightClassCohesion();
            // Populate CM/CC (Changing Methods / Changing Classes) for each method
            for (MethodMetrics method : metrics.getMethods().values()) {
                String calleeFqnSig = metrics.getFullyQualifiedName() + "." + method.getSignature();
                Set<String> callerMethods = calleeToCallerMethods.get(calleeFqnSig);
                Set<String> callerClasses = calleeToCallerClasses.get(calleeFqnSig);
                if (callerMethods != null) {
                    callerMethods.forEach(method::addChangingMethod);
                }
                if (callerClasses != null) {
                    callerClasses.forEach(method::addChangingClass);
                }
            }
        }
        computeKotlinDerivedMetrics();
        //
        // Freeze-all pass (review item #9): every derived computation above
        // has finished for *all* instances before any instance is frozen.
        // computeKotlinDerivedMetrics() walks ancestor ClassMetrics
        // (setSealedHierarchyDepth / setHasExplicitLogic) so interleaving a
        // per-instance freeze with that pass would IllegalStateException on an
        // ancestor whose depth a descendant's computation tries to write. The
        // two-pass derive-all / freeze-all ordering is the only sound one.
        for (ClassMetrics metrics : classMetrics.values()) {
            for (MethodMetrics m : metrics.getMethods().values()) {
                m.freeze();
            }
            metrics.freeze();
        }
    }

    /**
     * Derived Kotlin metrics computed <em>after</em> the visitor walk because
     * they require the whole class population:
     *
     * <ul>
     *   <li>{@link ClassMetrics#setSealedHierarchyDepth(int)} — root sealed
     *       class has depth 1; each direct permittee inherits depth 2, and
     *       so on. The depth is the longest acyclic ancestor path that
     *       terminates at a sealed root; classes with no such path (including
     *       cycle members without a path to a sealed root and non-sealed
     *       dead-ends) get depth 0 and are not marked.
     *       Third-party ancestors absent from the batch preserve a minimum
     *       depth of 2 as a relationship signal. (Cycle safety: issue #215.)</li>
     *   <li>{@link ClassMetrics#setHasExplicitLogic(boolean)} — true when a
     *       Kotlin {@code data class} declares any non-accessor method,
     *       feeding the {@code (hasExplicitLogic || WMC > 14)} criterion of
     *       {@code Data Class with Logic}.</li>
     * </ul>
     *
     * Idempotent: safe to call multiple times.
     */
    private void computeKotlinDerivedMetrics() {
        for (ClassMetrics metrics : classMetrics.values()) {
            if (metrics.isDataClass()) {
                boolean hasNonAccessor =
                        metrics.getMethods().values().stream().anyMatch(m -> !m.isAccessor() && !m.isConstructor());
                metrics.setHasExplicitLogic(hasNonAccessor);
            }
            int depth = computeSealedDepth(metrics);
            if (depth > 0) {
                metrics.setSealedHierarchyDepth(depth);
            }
        }
    }

    /**
     * Computes a class's depth in the collected sealed hierarchy.
     *
     * @return {@code 0} for a non-sealed class with no recorded ancestors, {@code 1}
     *         for a sealed class with no recorded ancestors, {@code 2} when all
     *         recorded ancestors are outside this collector, or one more than
     *         the greatest depth among ancestors present in this collector
     */
    private int computeSealedDepth(ClassMetrics metrics) {
        return computeSealedDepth(metrics, new HashSet<>());
    }

    /**
     * Cycle-safe variant of {@link #computeSealedDepth(ClassMetrics)}. The
     * {@code visiting} set tracks the FQNs on the current ancestor-traversal
     * path; re-entering a class already on the path means the collected
     * ancestor data contains a cycle (issue #215: Java {@code implements}
     * chains recorded in a cycle, e.g. by type attribution without the full
     * classpath), so the traversal stops instead of recursing forever.
     *
     * <p><b>Cyclic-depth semantics:</b> a class's depth is the length of the
     * longest acyclic ancestor path that terminates at a sealed root
     * ({@code isSealed() == true} with no ancestors, depth 1) within the
     * analyzed batch. A class with no such path — including a cycle member
     * whose ancestor paths do not reach a sealed root, a class whose only
     * paths enter a cycle, or a class whose chain dead-ends at a non-sealed
     * class in the batch — has depth 0: it is not an observable member of any
     * sealed hierarchy. Ancestors absent from the batch
     * (third-party) preserve the minimum depth of 2 as a relationship signal.
     *
     * @param visiting the class FQNs on the current ancestor-traversal path
     * @return {@code 0} when this class is already on that path; otherwise its
     *         depth from the collected ancestors
     */
    private int computeSealedDepth(ClassMetrics metrics, Set<String> visiting) {
        Set<String> ancestors = metrics.getSealedHierarchyAncestors();
        if (ancestors.isEmpty()) {
            // No sealed hierarchy ancestors: depth 1 if sealed, 0 otherwise
            return metrics.isSealed() ? 1 : 0;
        }
        if (!visiting.add(metrics.getFullyQualifiedName())) {
            // Cycle: this path has no valid depth contribution
            return 0;
        }
        // Has sealed hierarchy ancestors: traverse them first
        int maxAncestorDepth = 0;
        boolean hasExternalAncestor = false;
        for (String ancestorFqn : ancestors) {
            ClassMetrics ancestor = classMetrics.get(ancestorFqn);
            if (ancestor == null) {
                // Ancestor not in this codebase batch (third-party): preserve
                // minimum depth of 2 to record the relationship
                hasExternalAncestor = true;
                continue;
            }
            // Dead-end paths (depth 0) contribute nothing; only paths that
            // reach a sealed root propagate a positive depth upward
            maxAncestorDepth = Math.max(maxAncestorDepth, computeSealedDepth(ancestor, visiting));
        }
        visiting.remove(metrics.getFullyQualifiedName());
        if (maxAncestorDepth > 0) {
            return maxAncestorDepth + 1;
        }
        if (hasExternalAncestor) {
            // No sealed root reachable in-batch, but external ancestors may
            // hold the root; preserve depth 2 to record relationship
            return 2;
        }
        // No ancestor path reaches a sealed root (cycle or non-sealed
        // dead-end): not a member of any observable sealed hierarchy
        return 0;
    }

    /**
     * Retrieves or creates metrics for a class.
     *
     * @param className the class name
     * @return the existing or newly created class metrics
     */
    public ClassMetrics getOrCreateClassMetrics(String className) {
        return classMetrics.computeIfAbsent(className, ClassMetrics::new);
    }
}
