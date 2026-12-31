package org.refactorfirst.graphbuilder.graphbuilder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultDirectedWeightedGraph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.openrewrite.ExecutionContext;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.SourceFile;
import org.openrewrite.java.JavaParser;
import org.refactorfirst.graphbuilder.CodebaseGraphDTO;
import org.refactorfirst.graphbuilder.GraphBuilderConfig;
import org.refactorfirst.graphbuilder.GraphDependencyCollector;
import org.refactorfirst.graphbuilder.VertexInfo;
import org.refactorfirst.graphbuilder.VertexInfoHydrator;
import org.refactorfirst.graphbuilder.metrics.ClassMetrics;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector.ClassDisharmony;
import org.refactorfirst.graphbuilder.metrics.DisharmonyDetector.MethodDisharmony;
import org.refactorfirst.graphbuilder.metrics.GraphMetricsCollector;
import org.refactorfirst.graphbuilder.metrics.MetricsCollectingVisitor;
import org.refactorfirst.graphbuilder.visitor.JavaVisitor;

/**
 * Java-language source-file graph builder. Orchestrated by
 * {@link org.refactorfirst.graphbuilder.CompositeGraphBuilder}, which always runs
 * this builder alongside {@link KotlinSourceFileGraphBuilder}.
 */
@Slf4j
public class JavaSourceFileGraphBuilder implements SourceFileGraphBuilder {

    /** Builds dependency graphs and metrics from the Java files under the supplied repository path. */
    @Override
    public CodebaseGraphDTO buildGraph(String repositoryPath, String repositoryRoot, GraphBuilderConfig config)
            throws IOException {
        File srcDirectory = new File(repositoryPath);

        JavaParser javaParser = createJavaParser();
        ExecutionContext ctx = new InMemoryExecutionContext(e -> log.warn("OpenRewrite parse/visit error", e));

        final Graph<VertexInfo, DefaultWeightedEdge> classReferencesGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        final Graph<VertexInfo, DefaultWeightedEdge> packageReferencesGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);

        final GraphDependencyCollector dependencyCollector =
                new GraphDependencyCollector(classReferencesGraph, packageReferencesGraph);

        final JavaVisitor<ExecutionContext> javaVisitor =
                new JavaVisitor<>(repositoryPath, repositoryRoot, dependencyCollector);

        GraphMetricsCollector metricsCollector =
                new GraphMetricsCollector(classReferencesGraph, packageReferencesGraph);
        MetricsCollectingVisitor metricsVisitor = new MetricsCollectingVisitor(metricsCollector);

        try (Stream<Path> pathStream = Files.walk(Path.of(srcDirectory.getAbsolutePath()))) {
            Stream<Path> filteredStream =
                    pathStream.filter(file -> file.toString().endsWith(".java"));
            if (config.isExcludeTests()
                    && config.getTestSourceDirectory() != null
                    && !config.getTestSourceDirectory().isEmpty()) {
                filteredStream = filteredStream.filter(
                        file -> !SourceFileGraphBuilder.isInConfiguredDirectory(file, config.getTestSourceDirectory()));
            }
            List<Path> list = filteredStream.collect(Collectors.toList());
            log.info("JavaSourceFileGraphBuilder: walking {} Java files under {}", list.size(), repositoryPath);

            Path sourceRoot = Path.of(srcDirectory.getAbsolutePath());
            javaParser.parse(list, sourceRoot, ctx).forEach(cu -> {
                // Ensure source path is absolute for correct URI generation
                // Resolve relative source path against source root, not current working directory
                Path absoluteSourcePath = sourceRoot.resolve(cu.getSourcePath()).normalize();
                SourceFile cuWithAbsPath = cu.withSourcePath(absoluteSourcePath);
                javaVisitor.visit(cuWithAbsPath, ctx);
                metricsVisitor.visit(cuWithAbsPath, ctx);
            });
        }

        Map<String, String> classToSourceFilePathMapping = javaVisitor.getClassToSourceFilePathMapping();
        return finalizeDto(
                classReferencesGraph,
                packageReferencesGraph,
                dependencyCollector,
                classToSourceFilePathMapping,
                metricsCollector);
    }

    /**
     * Selects the {@link JavaParser} for this build. The JEP 238 multi-release
     * variant of {@link Java25ParserFactory} supplies the Java 25 parser when
     * the classes were loaded from the packaged jar on a JDK 25+ runtime. The
     * fallback {@link JavaParser#fromJavaVersion()} additionally elevates to
     * the Java 25 parser on its own whenever the runtime is 25+ and
     * {@code rewrite-java-25} is on the classpath.
     *
     * <p>Note: JEP 238 shadowing applies only to classes loaded from a jar.
     * In exploded-directory classpaths (e.g. unit tests against
     * {@code target/classes}) the base factory variant answers even on
     * JDK 25; the {@code fromJavaVersion()} elevation still yields a
     * Java 25-capable parser there when {@code rewrite-java-25} is present.
     */
    static JavaParser createJavaParser() {
        return Java25ParserFactory.createJava25Parser().orElseGet(() -> {
            log.debug("Using JavaParser.fromJavaVersion() (Java 25 multi-release jar variant not active)");
            return JavaParser.fromJavaVersion().build();
        });
    }

    /** Finalizes collected metrics and assembles the Java codebase graph result. */
    static CodebaseGraphDTO finalizeDto(
            Graph<VertexInfo, DefaultWeightedEdge> classReferencesGraph,
            Graph<VertexInfo, DefaultWeightedEdge> packageReferencesGraph,
            GraphDependencyCollector dependencyCollector,
            Map<String, String> classToSourceFilePathMapping,
            GraphMetricsCollector metricsCollector) {

        removeClassesNotInCodebase(dependencyCollector.getPackagesInCodebase(), classReferencesGraph);
        removePackagesNotInCodebase(dependencyCollector.getPackagesInCodebase(), packageReferencesGraph);

        // Populate VertexInfo locations (repo-relative source paths / package
        // directories) from the canonical mapping before the DTO leaves the builder
        VertexInfoHydrator.hydrate(classReferencesGraph, packageReferencesGraph, classToSourceFilePathMapping);

        dependencyCollector
                .getClassRelationshipsInPackageRelationship()
                .keySet()
                .retainAll(packageReferencesGraph.edgeSet());

        metricsCollector.finalizeMetrics();
        DisharmonyDetector detector = new DisharmonyDetector();
        Collection<ClassMetrics> metrics = metricsCollector.getAllClassMetrics().values();
        // Gate the Kotlin-specific detectors on the presence of any Kotlin
        // metric signal so Java-only builds skip three detector invocations
        // (including an O(N²) sealed-hierarchy scan) that could never flag a
        // Java class. See GraphMetricsCollector.hasKotlinMetrics().
        boolean hasKotlinMetrics = metricsCollector.hasKotlinMetrics();

        return new CodebaseGraphDTO(
                classReferencesGraph,
                packageReferencesGraph,
                dependencyCollector.getClassRelationshipsInPackageRelationship(),
                classToSourceFilePathMapping,
                getClassDisharmonies(detector, metrics, hasKotlinMetrics),
                getMethodDisharmonies(detector, metrics));
    }

    /** Removes graph vertices whose packages were not discovered in the analyzed codebase. */
    static void removeClassesNotInCodebase(
            Set<String> packagesInCodebase, Graph<VertexInfo, DefaultWeightedEdge> classReferencesGraph) {
        Set<VertexInfo> classesToRemove = new HashSet<>();
        for (VertexInfo classVertex : classReferencesGraph.vertexSet()) {
            if (!packagesInCodebase.contains(getPackage(classVertex.getName()))) {
                classesToRemove.add(classVertex);
            }
        }
        classReferencesGraph.removeAllVertices(classesToRemove);
    }

    /** Removes package vertices that were not discovered in the analyzed codebase. */
    static void removePackagesNotInCodebase(
            Set<String> packagesInCodebase, Graph<VertexInfo, DefaultWeightedEdge> packageReferencesGraph) {
        Set<VertexInfo> packagesToRemove = new HashSet<>();
        for (VertexInfo packageVertex : packageReferencesGraph.vertexSet()) {
            if (!packagesInCodebase.contains(packageVertex.getName())) {
                packagesToRemove.add(packageVertex);
            }
        }
        packageReferencesGraph.removeAllVertices(packagesToRemove);
    }

    /** Returns the package portion of a fully qualified class name. */
    static String getPackage(String fqn) {
        if (!fqn.contains(".")) {
            return "";
        }
        int lastIndex = fqn.lastIndexOf(".");
        return fqn.substring(0, lastIndex);
    }

    /** Collects all method-level disharmonies detected for the supplied metrics. */
    private static List<MethodDisharmony> getMethodDisharmonies(
            DisharmonyDetector detector, Collection<ClassMetrics> metrics) {
        List<MethodDisharmony> methodDisharmonies = new ArrayList<>();
        methodDisharmonies.addAll(detector.detectBrainMethods(List.copyOf(metrics)));
        methodDisharmonies.addAll(detector.detectFeatureEnvy(List.copyOf(metrics)));
        methodDisharmonies.addAll(detector.detectIntensiveCoupling(List.copyOf(metrics)));
        methodDisharmonies.addAll(detector.detectDispersedCoupling(List.copyOf(metrics)));
        methodDisharmonies.addAll(detector.detectShotgunSurgery(List.copyOf(metrics)));
        return methodDisharmonies;
    }

    /** Collects class-level disharmonies, including Kotlin-specific findings when applicable. */
    static List<ClassDisharmony> getClassDisharmonies(
            DisharmonyDetector detector, Collection<ClassMetrics> metrics, boolean hasKotlinMetrics) {
        List<ClassDisharmony> classDisharmonies = new ArrayList<>();
        classDisharmonies.addAll(detector.detectGodClasses(List.copyOf(metrics)));
        classDisharmonies.addAll(detector.detectDataClasses(List.copyOf(metrics)));
        classDisharmonies.addAll(detector.detectBrainClasses(List.copyOf(metrics)));
        classDisharmonies.addAll(detector.detectRefusedParentBequest(List.copyOf(metrics)));
        classDisharmonies.addAll(detector.detectTraditionBreaker(List.copyOf(metrics)));
        classDisharmonies.addAll(detector.detectSignificantDuplication(List.copyOf(metrics)));
        // Kotlin-specific disharmonies. Gated behind hasKotlinMetrics (rather
        // than relying on the detector predicates short-circuiting against
        // isDataClass/isSealed/numberOfExtensionFunctions) so Java-only builds
        // skip the three detector invocations entirely — including
        // detectLargeSealedHierarchy which is O(N²) over all collected classes.
        if (hasKotlinMetrics) {
            classDisharmonies.addAll(detector.detectExcessiveExtensions(List.copyOf(metrics)));
            classDisharmonies.addAll(detector.detectLargeSealedHierarchy(List.copyOf(metrics)));
            classDisharmonies.addAll(detector.detectDataClassWithLogic(List.copyOf(metrics)));
        }
        return classDisharmonies;
    }
}
