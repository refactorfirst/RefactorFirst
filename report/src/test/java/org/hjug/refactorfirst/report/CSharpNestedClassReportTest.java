package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jgit.api.Git;
import org.hjug.refactorfirst.report.model.ClassRelationshipDTO;
import org.hjug.refactorfirst.report.model.CycleBreakdownRowDTO;
import org.hjug.refactorfirst.report.model.LargestCycleDTO;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Builds the whole report model for a C# repository whose only cycle is between two nested classes,
 * through the real .NET extractor, and reads the three places of the model that name a class of that
 * cycle: the relationships to remove, the largest cycle's name and its breakdown rows.
 * Runs only when REFACTORFIRST_CSHARP_EXTRACTOR points at a built CSharpFactExtractor.dll.
 */
class CSharpNestedClassReportTest {

    private static final String EXTRACTOR_ENV = "REFACTORFIRST_CSHARP_EXTRACTOR";
    private static final Set<String> NESTED = Set.of("Order.Line", "Order.Tag");

    private Path repo;

    @BeforeEach
    void makeRepositoryWithACycleOfNestedClasses() throws Exception {
        String extractor = System.getenv(EXTRACTOR_ENV);
        assumeTrue(extractor != null && Files.exists(Path.of(extractor)), "extractor not configured");

        // Made the way CSharpOnlyReportTest makes its repository: the real path, with no symlink in it.
        repo = Files.createTempDirectory(
                Path.of(System.getProperty("java.io.tmpdir")).toRealPath(), "rf-csharp-nested");
        Files.writeString(
                repo.resolve("Shop.csproj"),
                """
                <Project Sdk="Microsoft.NET.Sdk">
                  <PropertyGroup>
                    <TargetFramework>net10.0</TargetFramework>
                    <Nullable>enable</Nullable>
                  </PropertyGroup>
                </Project>
                """);
        Files.writeString(
                repo.resolve("Order.cs"),
                """
                namespace Shop;

                public class Order
                {
                    public class Line
                    {
                        public Tag? Tag;

                        public int Count() => Tag is null ? 0 : Tag.Size();
                    }

                    public class Tag
                    {
                        public Line? Line;

                        public int Size() => Line is null ? 0 : Line.Count();
                    }
                }
                """);
        try (Git git = Git.init().setDirectory(repo.toFile()).call()) {
            git.add().addFilepattern(".").call();
            git.commit().setMessage("first").setSign(false).call();
        }
    }

    @AfterEach
    void deleteRepository() throws IOException {
        if (repo == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(repo)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @DisplayName("a cycle of nested C# classes is named with a dot in every part of the report model")
    @Test
    void givenACycleOfNestedCSharpClasses_whenTheModelIsBuilt_thenEveryPartNamesThemWithADot() throws Exception {
        RefactorFirstReportDTO report =
                new ReportModelBuilder().build(false, 50, true, false, "src/test", "shop", "1.0", repo.toFile());

        List<ClassRelationshipDTO> toRemove =
                report.getClassRelationshipsToRemove().getRelationships();
        assertFalse(toRemove.isEmpty(), "the cycle gives at least one relationship to remove");
        for (ClassRelationshipDTO row : toRemove) {
            assertTrue(NESTED.contains(row.getSimpleSourceClassName()), row.getSimpleSourceClassName());
            assertTrue(NESTED.contains(row.getSimpleTargetClassName()), row.getSimpleTargetClassName());
        }

        LargestCycleDTO largest = report.getClassCycles().getLargestCycle();
        assertTrue(NESTED.contains(largest.getCycleName()), largest.getCycleName());
        assertEquals(
                NESTED,
                largest.getBreakdown().stream()
                        .map(CycleBreakdownRowDTO::getClassName)
                        .collect(Collectors.toSet()));
    }
}
