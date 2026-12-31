package org.refactorfirst.graphbuilder.visitor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultDirectedWeightedGraph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.jgrapht.graph.SimpleDirectedWeightedGraph;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openrewrite.ExecutionContext;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.refactorfirst.graphbuilder.DependencyCollector;
import org.refactorfirst.graphbuilder.GraphDependencyCollector;
import org.refactorfirst.graphbuilder.VertexInfo;

class JavaVisitorTest {

    private static final String TESTCLASSES = "src/test/java/org/refactorfirst/graphbuilder/visitor/testclasses";
    private static final String LAMBDA = TESTCLASSES + "/lambda";
    private static final String METHOD_INVOCATION = TESTCLASSES + "/methodInvocation";
    private static final String NEW_CLASS = TESTCLASSES + "/newClass";
    private static final String INITIALIZERS = TESTCLASSES + "/initializers";
    private static final String VARIABLE_INITIALIZERS = TESTCLASSES + "/variableInitializers";
    private static final String TRY_CATCH = TESTCLASSES + "/tryCatch";
    private static final String JAVADOC_TESTCLASSES = TESTCLASSES + "/javadoc";
    private static final String RECORD = TESTCLASSES + "/record";
    private static final String ANONYMOUS = TESTCLASSES + "/anonymous";

    private static String repoFrom(String pathString) {
        return new File(pathString).toURI().toString().replace("/" + pathString, "");
    }

    private static void visitAll(JavaVisitor<ExecutionContext> visitor, String pathString) throws IOException {
        File srcDirectory = new File(pathString);
        JavaParser javaParser = JavaParser.fromJavaVersion().build();
        ExecutionContext ctx = new InMemoryExecutionContext(Throwable::printStackTrace);
        List<Path> list = Files.walk(Path.of(srcDirectory.getAbsolutePath())).collect(Collectors.toList());
        javaParser.parse(list, Path.of(srcDirectory.getAbsolutePath()), ctx).forEach(cu -> visitor.visit(cu, ctx));
    }

    /** Visits the Java fixtures at the supplied path using directed weighted graphs that permit self-loops. */
    private static Graph<VertexInfo, DefaultWeightedEdge> buildAndVisit(String pathString) throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> classGraph =
                new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        Graph<VertexInfo, DefaultWeightedEdge> pkgGraph = new DefaultDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        GraphDependencyCollector collector = new GraphDependencyCollector(classGraph, pkgGraph);
        JavaVisitor<ExecutionContext> visitor = new JavaVisitor<>(repoFrom(pathString), "", collector);
        visitAll(visitor, pathString);
        return classGraph;
    }

    /** Visits the Java fixtures at the supplied path using directed weighted graphs that reject self-loops. */
    private static Graph<VertexInfo, DefaultWeightedEdge> buildAndVisitSimple(String pathString) throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> classGraph =
                new SimpleDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        Graph<VertexInfo, DefaultWeightedEdge> pkgGraph = new SimpleDirectedWeightedGraph<>(DefaultWeightedEdge.class);
        GraphDependencyCollector collector = new GraphDependencyCollector(classGraph, pkgGraph);
        JavaVisitor<ExecutionContext> visitor = new JavaVisitor<>(repoFrom(pathString), "", collector);
        visitAll(visitor, pathString);
        return classGraph;
    }

    private static JavaVisitor<ExecutionContext> buildVisitor(String repo) {
        GraphDependencyCollector collector = new GraphDependencyCollector(
                new SimpleDirectedWeightedGraph<>(DefaultWeightedEdge.class),
                new SimpleDirectedWeightedGraph<>(DefaultWeightedEdge.class));
        return new JavaVisitor<>(repo, "", collector);
    }

    @Test
    void visitClasses_registersExpectedPackageCount() throws IOException {
        File srcDirectory = new File(TESTCLASSES);
        JavaParser javaParser = JavaParser.fromJavaVersion().build();
        ExecutionContext ctx = new InMemoryExecutionContext(Throwable::printStackTrace);
        GraphDependencyCollector dependencyCollector = new GraphDependencyCollector(
                new SimpleDirectedWeightedGraph<>(DefaultWeightedEdge.class),
                new SimpleDirectedWeightedGraph<>(DefaultWeightedEdge.class));
        JavaVisitor<ExecutionContext> javaVisitor = new JavaVisitor<>(repoFrom(TESTCLASSES), "", dependencyCollector);
        List<Path> list = Files.walk(Path.of(srcDirectory.getAbsolutePath())).collect(Collectors.toList());
        javaParser.parse(list, Path.of(srcDirectory.getAbsolutePath()), ctx).forEach(cu -> javaVisitor.visit(cu, ctx));
        assertEquals(10, dependencyCollector.getPackagesInCodebase().size());
    }

    @Test
    void instanceInnerClassFqnIsTrackedInMapping() throws IOException {
        JavaVisitor<ExecutionContext> visitor = buildVisitor(repoFrom(TESTCLASSES));
        visitAll(visitor, TESTCLASSES);
        assertTrue(visitor.getClassToSourceFilePathMapping()
                .containsKey("org.refactorfirst.graphbuilder.visitor.testclasses.A$InnerClass"));
    }

    @Test
    void staticNestedClassFqnIsTrackedInMapping() throws IOException {
        JavaVisitor<ExecutionContext> visitor = buildVisitor(repoFrom(TESTCLASSES));
        visitAll(visitor, TESTCLASSES);
        assertTrue(visitor.getClassToSourceFilePathMapping()
                .containsKey("org.refactorfirst.graphbuilder.visitor.testclasses.A$StaticInnerClass"));
    }

    @Test
    void deeplyNestedInnerClassFqnIsTrackedInMapping() throws IOException {
        JavaVisitor<ExecutionContext> visitor = buildVisitor(repoFrom(TESTCLASSES));
        visitAll(visitor, TESTCLASSES);
        assertTrue(visitor.getClassToSourceFilePathMapping()
                .containsKey("org.refactorfirst.graphbuilder.visitor.testclasses.A$InnerClass$InnerInner$MegaInner"));
    }

    @Test
    void innerClassPathIsSimplifiedFromFqnWhenRepoContainsJunitDash() throws IOException {
        JavaVisitor<ExecutionContext> visitor = buildVisitor("/tmp/junit-fake-repo");
        visitAll(visitor, TESTCLASSES);
        assertEquals(
                "org/refactorfirst/graphbuilder/visitor/testclasses/A.java",
                visitor.getClassToSourceFilePathMapping()
                        .get("org.refactorfirst.graphbuilder.visitor.testclasses.A$InnerClass"));
    }

    @Test
    void recordClassLocationIsCalledForEachInnerClass() throws IOException {
        DependencyCollector mockCollector = mock(DependencyCollector.class);
        JavaVisitor<ExecutionContext> visitor = new JavaVisitor<>(repoFrom(TESTCLASSES), "", mockCollector);
        visitAll(visitor, TESTCLASSES);
        verify(mockCollector)
                .recordClassLocation(
                        eq("org.refactorfirst.graphbuilder.visitor.testclasses.A$InnerClass"), anyString());
        verify(mockCollector)
                .recordClassLocation(
                        eq("org.refactorfirst.graphbuilder.visitor.testclasses.A$StaticInnerClass"), anyString());
    }

    /** Verifies that the visitor registers the expected class and annotation declarations. */
    @Test
    void visitClasses_capturesAllExpectedVertices() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(TESTCLASSES);
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.A")));
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.B")));
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.C")));
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.D")));
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.E")));
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.F")));
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.G")));
        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.MyAnnotation")));
    }

    /** Verifies that visiting method declarations registers their owning class. */
    @Test
    void visitMethodDeclarations_capturesMethodOwnerVertex() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(TESTCLASSES);
        assertTrue(graph.containsVertex(VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.A")));
    }

    /** Verifies that lambda bodies contribute dependency vertices and repeated-use edge weights. */
    @Test
    void visitLambdaBodiesRecursively() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(LAMBDA);

        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.lambda.LambdaTestClass")),
                "LambdaTestClass should be in the graph");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.HelperClass")),
                "HelperClass should be captured from lambda body method invocation");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.LambdaTestClass"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.HelperClass")),
                "Should have edge from LambdaTestClass to HelperClass");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.DataProcessor")),
                "DataProcessor should be captured from new class instantiation in lambda body");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.LambdaTestClass"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.DataProcessor")),
                "Should have edge from LambdaTestClass to DataProcessor from lambda body");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.lang.StringBuilder")),
                "StringBuilder should be captured from new class instantiation in lambda body");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.LambdaTestClass"),
                        VertexInfo.forName("java.lang.StringBuilder")),
                "Should have edge from LambdaTestClass to StringBuilder from lambda body");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.lang.String")),
                "String should be captured from method invocations in lambda body");

        DefaultWeightedEdge edge = graph.getEdge(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.LambdaTestClass"),
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.DataProcessor"));
        assertTrue(
                graph.getEdgeWeight(edge) >= 2.0,
                "Edge weight should reflect multiple uses of DataProcessor in lambda bodies");
    }

    /** Verifies that dependencies within nested lambda bodies are visited recursively. */
    @Test
    void visitNestedLambdaBodiesRecursively() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(LAMBDA);

        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.lambda.NestedLambdaTestClass")),
                "NestedLambdaTestClass should be in the graph");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.DataProcessor")),
                "DataProcessor should be captured from inner nested lambda body");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.lambda.NestedLambdaTestClass"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.DataProcessor")),
                "Should have edge from NestedLambdaTestClass to DataProcessor from nested lambda");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.HelperClass")),
                "HelperClass should be captured from nested lambda method invocation");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.lambda.NestedLambdaTestClass"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.HelperClass")),
                "Should have edge from NestedLambdaTestClass to HelperClass from nested lambda");

        DefaultWeightedEdge dataProcessorEdge = graph.getEdge(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.NestedLambdaTestClass"),
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.DataProcessor"));
        assertTrue(
                graph.getEdgeWeight(dataProcessorEdge) >= 2.0,
                "Edge weight should reflect multiple uses of DataProcessor in nested lambda bodies");

        DefaultWeightedEdge helperEdge = graph.getEdge(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.NestedLambdaTestClass"),
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.lambda.HelperClass"));
        assertTrue(
                graph.getEdgeWeight(helperEdge) >= 2.0,
                "Edge weight should reflect HelperClass usage in nested lambda blocks");
    }

    /** Verifies that method invocations contribute the expected dependency edges and weights. */
    @Test
    void visitMethodInvocations() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisitSimple(METHOD_INVOCATION);

        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.A")));
        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.B")));
        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.C")));
        assertEquals(
                3,
                graph.getEdgeWeight(graph.getEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.A"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.B"))));
        assertEquals(
                3,
                graph.getEdgeWeight(graph.getEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.A"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.methodInvocation.C"))));
    }

    /** Verifies that class instantiations contribute the expected dependency edges and weights. */
    @Test
    void visitNewClass() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisitSimple(NEW_CLASS);

        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.A")));
        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.B")));
        assertTrue(graph.containsVertex(
                VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.C")));
        assertEquals(
                6,
                graph.getEdgeWeight(graph.getEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.A"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.B"))));
        assertEquals(
                3,
                graph.getEdgeWeight(graph.getEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.A"),
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.newClass.C"))));
    }

    /** Verifies that instance initializer bodies contribute dependencies to the enclosing class. */
    @Test
    void visitInstanceInitializerBlocks() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(INITIALIZERS);

        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.InitializerBlockTestClass")),
                "InitializerBlockTestClass should be in the graph");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.util.ArrayList")),
                "ArrayList should be captured from instance initializer block");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.InitializerBlockTestClass"),
                        VertexInfo.forName("java.util.ArrayList")),
                "Should have edge from InitializerBlockTestClass to ArrayList from initializer block");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.util.HashMap")),
                "HashMap should be captured from instance initializer block");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.InitializerBlockTestClass"),
                        VertexInfo.forName("java.util.HashMap")),
                "Should have edge from InitializerBlockTestClass to HashMap from initializer block");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.lang.StringBuilder")),
                "StringBuilder should be captured from instance initializer block");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.InitializerBlockTestClass"),
                        VertexInfo.forName("java.lang.StringBuilder")),
                "Should have edge from InitializerBlockTestClass to StringBuilder from initializer block");
    }

    /** Verifies that initializer processing captures referenced types and nested class vertices. */
    @Test
    void visitStaticInitializerBlocks() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(INITIALIZERS);

        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.ComplexInitializerClass")),
                "ComplexInitializerClass should be in the graph");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.util.concurrent.ConcurrentHashMap")),
                "ConcurrentHashMap should be captured from static initializer block");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.ComplexInitializerClass"),
                        VertexInfo.forName("java.util.concurrent.ConcurrentHashMap")),
                "Should have edge from ComplexInitializerClass to ConcurrentHashMap from static initializer");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.util.concurrent.atomic.AtomicInteger")),
                "AtomicInteger should be captured from static initializer block");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.ComplexInitializerClass"),
                        VertexInfo.forName("java.util.concurrent.atomic.AtomicInteger")),
                "Should have edge from ComplexInitializerClass to AtomicInteger from static initializer");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.ComplexInitializerClass$DataProcessor")),
                "DataProcessor nested class should be captured from instance initializer");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.initializers.ComplexInitializerClass$HelperService")),
                "HelperService nested class should be captured from instance initializer");
    }

    /** Verifies that an instance initializer variable type is attributed to the enclosing class. */
    @Test
    void instanceInitializerVariableTypeIsRecorded() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(VARIABLE_INITIALIZERS);

        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.variableInitializers.InstanceInitOwner"),
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.variableInitializers.InstanceInitDependency")),
                "instance initializer variable type should be recorded as a dependency via currentOwnerFqn");
    }

    /** Verifies the expected exception dependency weight for the try/catch fixture. */
    @Test
    void catchClauseTypeIsCountedOnce() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(TRY_CATCH);

        assertEquals(
                2.0,
                getEdgeWeight(
                        graph,
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.tryCatch.TryCatchOwner"),
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.tryCatch.CaughtDependency")),
                "catch clause exception type is double-processed by visitTry manual loop after super already handled it");
    }

    /** Verifies that a class referenced only in Javadoc does not create a dependency edge. */
    @Test
    void javadocReferencedClassDoesNotCreateSpuriousDependencyEdge() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(JAVADOC_TESTCLASSES);
        assertFalse(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.javadoc.JavaDocOwner"),
                        VertexInfo.forName(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.javadoc.JavaDocSibling")),
                "JavaDocSibling is referenced only in Javadoc {@link} and must not create a dependency edge from JavaDocOwner");
    }

    /** Verifies that a record declaration is registered as a class graph vertex. */
    @Test
    void visitRecordDeclaration_capturesRecordAsVertex() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(RECORD);
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.SimpleRecord")),
                "SimpleRecord should be in the graph");
    }

    /** Verifies that record component types contribute dependencies to the record. */
    @Test
    void visitRecordDeclaration_capturesRecordComponentsAsDependencies() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(RECORD);

        // ComplexRecord has components: String, List<String>, Map<String, Integer>, NestedRecord, SimpleRecord[]
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.ComplexRecord")),
                "ComplexRecord should be in the graph");
        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.record.ComplexRecord$NestedRecord")),
                "NestedRecord should be in the graph");
        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.SimpleRecord")),
                "SimpleRecord should be in the graph");

        // Check dependencies from ComplexRecord to its component types
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.ComplexRecord"),
                        VertexInfo.forName("java.lang.String")),
                "Should have edge from ComplexRecord to String");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.ComplexRecord"),
                        VertexInfo.forName("java.util.List")),
                "Should have edge from ComplexRecord to List");
        assertTrue(
                graph.containsEdge(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.ComplexRecord"),
                        VertexInfo.forName("java.util.Map")),
                "Should have edge from ComplexRecord to Map");
    }

    /** Verifies that a generic record and its type-parameter bound are registered as vertices. */
    @Test
    void visitGenericRecordDeclaration_capturesTypeParameters() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(RECORD);

        assertTrue(
                graph.containsVertex(
                        VertexInfo.forName("org.refactorfirst.graphbuilder.visitor.testclasses.record.GenericRecord")),
                "GenericRecord should be in the graph");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.lang.Comparable")),
                "Should have edge from GenericRecord to Comparable (type bound)");
    }

    /** Verifies that an annotated record contributes its implemented interface and annotation types. */
    @Test
    void visitAnnotatedRecordDeclaration_capturesAnnotations() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(RECORD);

        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.record.AnnotatedRecord")),
                "AnnotatedRecord should be in the graph");
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.io.Serializable")),
                "Should have edge from AnnotatedRecord to Serializable (implements)");
        // Deprecated annotation should also be captured
        assertTrue(
                graph.containsVertex(VertexInfo.forName("java.lang.Deprecated")),
                "Should have edge from AnnotatedRecord to Deprecated annotation");
    }

    @Test
    void visitRecordDeclaration_recordsSourceFileMapping() throws IOException {
        JavaVisitor<ExecutionContext> visitor = buildVisitor(repoFrom(RECORD));
        visitAll(visitor, RECORD);

        assertTrue(
                visitor.getClassToSourceFilePathMapping()
                        .containsKey("org.refactorfirst.graphbuilder.visitor.testclasses.record.SimpleRecord"),
                "SimpleRecord should have source file mapping");
        assertTrue(
                visitor.getClassToSourceFilePathMapping()
                        .containsKey(
                                "org.refactorfirst.graphbuilder.visitor.testclasses.record.ComplexRecord$NestedRecord"),
                "NestedRecord should have source file mapping");
    }

    /** Verifies that anonymous inner classes remain distinct vertices alongside their enclosing class. */
    @DisplayName("Anonymous inner classes (Outer$<digit>) enter the graph as first-class vertices")
    @Test
    void anonymousInnerClasses_enterTheGraphAsVertices() throws IOException {
        Graph<VertexInfo, DefaultWeightedEdge> graph = buildAndVisit(ANONYMOUS);

        // owner + target (named classes) must still be present
        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.anonymous.AnonymousOwner")),
                "AnonymousOwner (named) must be a vertex");
        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.anonymous.AnonymousTarget")),
                "AnonymousTarget (named) must be a vertex");

        // anonymous inner classes serialise as Outer$1 / Outer$2 — they ARE first-class graph members now
        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.anonymous.AnonymousOwner$1")),
                "AnonymousOwner$1 (anonymous inner class) must enter the graph as a vertex");
        assertTrue(
                graph.containsVertex(VertexInfo.forName(
                        "org.refactorfirst.graphbuilder.visitor.testclasses.anonymous.AnonymousOwner$2")),
                "AnonymousOwner$2 (anonymous inner class) must enter the graph as a vertex");
    }

    /** Returns the weight of the dependency between the supplied source and target vertices. */
    private static double getEdgeWeight(
            Graph<VertexInfo, DefaultWeightedEdge> classReferencesGraph,
            VertexInfo sourceVertex,
            VertexInfo targetVertex) {
        return classReferencesGraph.getEdgeWeight(classReferencesGraph.getEdge(sourceVertex, targetVertex));
    }
}
