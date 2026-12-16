package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.hjug.refactorfirst.report.model.ChartJsBubbleDTO;
import org.hjug.refactorfirst.report.model.ClassCyclesDTO;
import org.hjug.refactorfirst.report.model.ClassRelationshipDTO;
import org.hjug.refactorfirst.report.model.ClassRelationshipsToRemoveDTO;
import org.hjug.refactorfirst.report.model.CycleBreakdownRowDTO;
import org.hjug.refactorfirst.report.model.CycleSummaryDTO;
import org.hjug.refactorfirst.report.model.DisharmonyChartDTO;
import org.hjug.refactorfirst.report.model.DisharmonySectionDTO;
import org.hjug.refactorfirst.report.model.DisharmonyTableDTO;
import org.hjug.refactorfirst.report.model.DisharmonyTableRowDTO;
import org.hjug.refactorfirst.report.model.GraphVisualDTO;
import org.hjug.refactorfirst.report.model.HierarchyDTO;
import org.hjug.refactorfirst.report.model.LargestCycleDTO;
import org.hjug.refactorfirst.report.model.PackageRelationshipsToRemoveDTO;
import org.hjug.refactorfirst.report.model.ProjectMetadataDTO;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Pins the view-model contract the Mustache templates render against, mirroring the page repo's
 * {@code prepareReportData}: the report DTO is translated into the nested view-model maps the
 * Mustache sections, tables and graph buttons consume.
 */
class ViewModelFactoryTest {

    private final ViewModelFactory viewModelFactory = new ViewModelFactory();

    @Test
    @SuppressWarnings("unchecked")
    void nestedClassFlagsOverridePackageFlags() {
        RefactorFirstReportDTO report = fixtureReport();
        report.setPackageRelationshipsToRemove(PackageRelationshipsToRemoveDTO.builder()
                .relationships(List.of(org.hjug.refactorfirst.report.model.PackageRelationshipDTO.builder()
                        .sourceMarked(true)
                        .targetMarked(false)
                        .classRelationshipsToBreakPackage(List.of(ClassRelationshipDTO.builder()
                                .sourceMarked(false)
                                .targetMarked(true)
                                .build()))
                        .build()))
                .build());
        Map<String, Object> section =
                (Map<String, Object>) viewModelFactory.createViewModel(report).get("packageRelationshipsToRemove");
        Map<String, Object> parent = ((List<Map<String, Object>>) section.get("relationships")).get(0);
        Map<String, Object> child = ((List<Map<String, Object>>) parent.get("classRelationshipsToBreakPackage")).get(0);
        assertEquals(false, child.get("sourceMarked"));
        assertEquals(true, child.get("targetMarked"));
    }

    @Test
    void sourceUrlsMatchBrowserEncoding() {
        assertEquals(
                "https://example.org/src/A%20%23%25%C3%A9.java",
                ReportModelBuilder.sourceUrl("https://example.org", "/src/A #%é.java"));
        assertEquals(
                "https://example.org/src/A.java", ReportModelBuilder.sourceUrl("https://example.org/", "src/A.java"));
        assertEquals("https://example.org/!'()*~", ReportModelBuilder.sourceUrl("https://example.org", "!'()*~"));
    }

    /** Exposes project metadata, disharmony flags and graph thresholds through the view model. */
    @Test
    void givenReportDto_whenCreateViewModel_thenProjectFlagsAndGraphMetadataAreExposed() {
        // Given: a report with disharmony findings, a class relationship to remove and graph data
        RefactorFirstReportDTO report = fixtureReport();

        // When: the view model is built
        Map<String, Object> view = viewModelFactory.createViewModel(report);

        // Then: the project block carries the metadata and flags
        Map<String, Object> project = (Map<String, Object>) view.get("project");
        assertNotNull(project);
        assertEquals("TestProject", project.get("name"));
        assertEquals("1.0.0", project.get("version"));
        assertEquals("https://github.com/test/test/blob/", project.get("repoUrl"));
        assertTrue((Boolean) project.get("hasAnyDisharmony"));
        assertFalse((Boolean) project.get("analysisFailed"));

        // Then: the top-level flags and graph blocks keep their names
        assertTrue((Boolean) view.get("hasDisharmonies"));
        Map<String, Object> classMap = (Map<String, Object>) view.get("classMap");
        assertNotNull(classMap);
        assertEquals("classGraph", classMap.get("graphId"));
        assertEquals(10, ((Number) classMap.get("classCount")).intValue());
        assertFalse((Boolean) classMap.get("dotThresholdExceeded"));

        Map<String, Object> classRels = (Map<String, Object>) view.get("classRelationshipsToRemove");
        assertNotNull(classRels);
        assertTrue((Boolean) classRels.get("hasRelationships"));

        Map<String, Object> packageMap = (Map<String, Object>) view.get("packageMap");
        assertNotNull(packageMap);
        assertFalse((Boolean) packageMap.get("hasEdges"));

        Map<String, Object> packageRels = (Map<String, Object>) view.get("packageRelationshipsToRemove");
        assertNotNull(packageRels);
        assertFalse((Boolean) packageRels.get("hasRelationships"));

        Map<String, Object> classCycles = (Map<String, Object>) view.get("classCycles");
        assertNotNull(classCycles);
        assertTrue((Boolean) classCycles.get("hasCycles"));
    }

    /** Exposes the disharmony anchor, problem, solution and chart/table data per section. */
    @Test
    void givenReportDtoWithDisharmony_whenCreateViewModel_thenDisharmonySectionIsExposed() {
        // Given: a report whose only disharmony is a God Class
        RefactorFirstReportDTO report = fixtureReport();

        // When: the view model is built
        Map<String, Object> view = viewModelFactory.createViewModel(report);
        List<Map<String, Object>> disharmonies = (List<Map<String, Object>>) view.get("disharmonies");
        assertNotNull(disharmonies);
        assertEquals(1, disharmonies.size());

        Map<String, Object> section = disharmonies.get(0);
        assertEquals("GOD", section.get("anchorId"));
        assertEquals("God Classes", section.get("title"));
        assertEquals("God Class", section.get("type"));
        assertFalse((Boolean) section.get("methodLevel"));
        assertEquals("God Classes take on too much responsibility", section.get("problem"));
        assertEquals("Extract related functionality", section.get("solution"));
        assertEquals(5, ((Number) section.get("maxPriority")).intValue());

        Map<String, Object> chart = (Map<String, Object>) section.get("chart");
        assertNotNull(chart);
        assertEquals("chart_GOD", chart.get("canvasId"));
        assertEquals("Effort to refactor", chart.get("xaxisLabel"));
        assertEquals("Relative churn", chart.get("yaxisLabel"));

        List<Map<String, Object>> bubbles = (List<Map<String, Object>>) chart.get("bubbles");
        assertNotNull(bubbles);
        assertEquals(1, bubbles.size());
        Map<String, Object> bubble = bubbles.get(0);
        assertEquals("TestClass", bubble.get("id"));
        assertEquals("TestClass.java", bubble.get("label"));
        assertEquals(24, ((Number) bubble.get("r")).intValue());

        Map<String, Object> table = (Map<String, Object>) section.get("table");
        assertNotNull(table);
        List<String> headers = (List<String>) table.get("headers");
        assertNotNull(headers);
        assertTrue(headers.contains("Class"));
        assertTrue(headers.contains("Priority"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) table.get("rows");
        assertNotNull(rows);
        assertEquals(1, rows.size());
        List<Map<String, Object>> cells = (List<Map<String, Object>>) ((Map<String, Object>) rows.get(0)).get("cells");
        assertNotNull(cells);
        assertEquals(2, cells.size());
    }

    /** Exposes class relationship rows with source, target and removal markers. */
    @Test
    void givenReportDtoWithClassRelationship_whenCreateViewModel_thenRelationshipRowIsExposed() {
        // Given: a report whose class relationship to remove links two classes
        RefactorFirstReportDTO report = fixtureReport();

        // When: the view model is built
        Map<String, Object> view = viewModelFactory.createViewModel(report);
        Map<String, Object> classRels = (Map<String, Object>) view.get("classRelationshipsToRemove");
        List<Map<String, Object>> relationships = (List<Map<String, Object>>) classRels.get("relationships");
        assertNotNull(relationships);
        assertEquals(1, relationships.size());

        Map<String, Object> relationship = relationships.get(0);
        assertEquals("com.example.A", relationship.get("sourceClass"));
        assertEquals("com.example.B", relationship.get("targetClass"));
        assertEquals("src/main/java/com/example/A.java", relationship.get("sourceClassPath"));
        assertEquals("A", relationship.get("simpleSourceClassName"));
        assertTrue((Boolean) relationship.get("sourceMarked"));
        assertEquals(5, ((Number) relationship.get("weight")).intValue());
    }

    /** Exposes the largest-cycle summary and breakdown rows. */
    @Test
    void givenReportDtoWithCycles_whenCreateViewModel_thenCycleDataIsExposed() {
        // Given: a report whose class cycles include a largest cycle with a breakdown
        RefactorFirstReportDTO report = fixtureReport();

        // When: the view model is built
        Map<String, Object> view = viewModelFactory.createViewModel(report);
        Map<String, Object> classCycles = (Map<String, Object>) view.get("classCycles");
        assertTrue((Boolean) classCycles.get("hasCycles"));

        List<Map<String, Object>> summary = (List<Map<String, Object>>) classCycles.get("summary");
        assertNotNull(summary);
        assertEquals(1, summary.size());
        Map<String, Object> cycleSummary = summary.get(0);
        assertEquals("A -> B -> C -> A", cycleSummary.get("cycleName"));
        assertEquals(1, ((Number) cycleSummary.get("priority")).intValue());
        assertEquals(3, ((Number) cycleSummary.get("classCount")).intValue());

        Map<String, Object> largestCycle = (Map<String, Object>) classCycles.get("largestCycle");
        assertNotNull(largestCycle);
        assertTrue((Boolean) largestCycle.get("hasCycleMap"));
        assertEquals(2, ((Number) largestCycle.get("classCount")).intValue());

        List<Map<String, Object>> breakdown = (List<Map<String, Object>>) largestCycle.get("breakdown");
        assertNotNull(breakdown);
        assertEquals(1, breakdown.size());
        assertEquals("ClassA", ((Map<String, Object>) breakdown.get(0)).get("className"));
    }

    private RefactorFirstReportDTO fixtureReport() {
        ProjectMetadataDTO project = ProjectMetadataDTO.builder()
                .name("TestProject")
                .version("1.0.0")
                .repoUrl("https://github.com/test/test/blob/")
                .baseDir("/test")
                .scanTimestamp("9/8/26, 7:34 PM")
                .hasAnyDisharmony(true)
                .analysisFailed(false)
                .build();

        GraphVisualDTO classMap = GraphVisualDTO.builder()
                .graphId("classGraph")
                .classCount(10)
                .relationshipCount(20)
                .hierarchy(HierarchyDTO.builder()
                        .packages(java.util.List.of())
                        .edges(java.util.List.of())
                        .build())
                .dotThreshold(4000)
                .dotThresholdExceeded(false)
                .build();

        ClassRelationshipDTO classRelationship = ClassRelationshipDTO.builder()
                .sourceClass("com.example.A")
                .targetClass("com.example.B")
                .sourceClassPath("src/main/java/com/example/A.java")
                .targetClassPath("src/main/java/com/example/B.java")
                .simpleSourceClassName("A")
                .simpleTargetClassName("B")
                .sourceMarked(true)
                .targetMarked(false)
                .weight(5)
                .priority(1)
                .cycleCount(3)
                .effortRank(2)
                .build();

        ClassRelationshipsToRemoveDTO classRels = ClassRelationshipsToRemoveDTO.builder()
                .cycleCount(1)
                .relationshipsToRemoveCount(1)
                .hasRelationships(true)
                .relationships(List.of(classRelationship))
                .build();

        DisharmonyChartDTO chart = DisharmonyChartDTO.builder()
                .canvasId("chart_GOD")
                .xAxisLabel("Effort to refactor")
                .yAxisLabel("Relative churn")
                .bubbles(List.of(ChartJsBubbleDTO.builder()
                        .id("TestClass")
                        .label("TestClass.java")
                        .x(5)
                        .y(10)
                        .r(24)
                        .priority(1)
                        .effortRank(5)
                        .changePronenessRank(10)
                        .build()))
                .build();

        DisharmonyTableDTO table = DisharmonyTableDTO.builder()
                .headers(List.of("Class", "Priority"))
                .rows(List.of(DisharmonyTableRowDTO.builder()
                        .cells(List.of(
                                org.hjug.refactorfirst.report.model.DisharmonyTableCellDTO.builder()
                                        .content("TestClass.java")
                                        .path("src/main/java/TestClass.java")
                                        .align("left")
                                        .build(),
                                org.hjug.refactorfirst.report.model.DisharmonyTableCellDTO.builder()
                                        .content("1")
                                        .align("right")
                                        .build()))
                        .build()))
                .build();

        DisharmonySectionDTO section = DisharmonySectionDTO.builder()
                .type("God Class")
                .anchorId("GOD")
                .title("God Classes")
                .methodLevel(false)
                .problem("God Classes take on too much responsibility")
                .solution("Extract related functionality")
                .maxPriority(5)
                .chart(chart)
                .table(table)
                .build();

        CycleSummaryDTO cycleSummary = CycleSummaryDTO.builder()
                .cycleName("A -> B -> C -> A")
                .priority(1)
                .classCount(3)
                .relationshipCount(3)
                .build();

        CycleBreakdownRowDTO breakdownRow = CycleBreakdownRowDTO.builder()
                .className("ClassA")
                .classPath("src/main/java/ClassA.java")
                .marked(true)
                .edgesHtml("A &#8594; B : 1")
                .build();

        LargestCycleDTO largestCycle = LargestCycleDTO.builder()
                .hasCycleMap(true)
                .cycleName("A -> B -> C -> A")
                .cycleIdentifier("graph_cycle")
                .classCount(2)
                .relationshipCount(2)
                .breakdown(List.of(breakdownRow))
                .build();

        ClassCyclesDTO classCycles = ClassCyclesDTO.builder()
                .hasCycles(true)
                .summary(List.of(cycleSummary))
                .largestCycle(largestCycle)
                .build();

        return RefactorFirstReportDTO.builder()
                .project(project)
                .classMap(classMap)
                .classRelationshipsToRemove(classRels)
                .packageMap(org.hjug.refactorfirst.report.model.GraphVisualDTO.builder()
                        .hasEdges(false)
                        .build())
                .packageRelationshipsToRemove(PackageRelationshipsToRemoveDTO.builder()
                        .cycleCount(0)
                        .relationshipsToRemoveCount(0)
                        .hasRelationships(false)
                        .build())
                .hasDisharmonies(true)
                .disharmonies(List.of(section))
                .classCycles(classCycles)
                .build();
    }

    // ---- Findings summary ----

    @Test
    @DisplayName("Class kinds read 'N of N classes' and method kinds 'N methods'")
    void givenClassAndMethodSections_whenCreateViewModel_thenClassKindsReadNOfNClassesAndMethodKindsReadNMethods() {
        // Given: 540 classes, two God Classes and five Feature Envy methods
        RefactorFirstReportDTO report = summaryReport(
                540,
                70,
                List.of(section("God Class", "GOD", false, 2), section("Feature Envy", "FEATURE_ENVY", true, 5)),
                0,
                0);

        // When
        Map<String, Object> summary = summary(report);

        // Then
        assertEquals(540, summary.get("classCount"));
        assertEquals(70, summary.get("packageCount"));
        assertEquals(true, summary.get("hasKinds"));
        List<Map<String, Object>> kinds = kinds(summary);
        assertEquals(List.of("GOD", "FEATURE_ENVY"), anchors(kinds));
        assertEquals("God Class", kinds.get(0).get("name"));
        assertEquals("2 of 540 classes", kinds.get(0).get("countText"));
        assertEquals("Feature Envy", kinds.get(1).get("name"));
        assertEquals("5 methods", kinds.get(1).get("countText"));
    }

    @Test
    @DisplayName("Each findings section carries its kind's colour family, shape and icon")
    @SuppressWarnings("unchecked")
    void givenSections_whenCreateViewModel_thenEachDisharmonyCarriesItsKindStyle() {
        // Given
        RefactorFirstReportDTO report = summaryReport(
                9,
                2,
                List.of(section("God Class", "GOD", false, 1), section("Feature Envy", "FEATURE_ENVY", true, 1)),
                0,
                0);

        // When
        List<Map<String, Object>> sections = (List<Map<String, Object>>)
                viewModelFactory.createViewModel(report).get("disharmonies");

        // Then
        assertEquals("god-class", sections.get(0).get("family"));
        assertEquals("class", sections.get(0).get("shape"));
        assertEquals("eye", sections.get(0).get("icon"));
        assertEquals("feature-envy", sections.get(1).get("family"));
        assertEquals("method", sections.get(1).get("shape"));
        assertEquals("magnet", sections.get(1).get("icon"));
    }

    @Test
    @DisplayName("One method finding reads '1 method'")
    void givenOneMethodFinding_whenCreateViewModel_thenItReadsOneMethod() {
        // Given
        RefactorFirstReportDTO report =
                summaryReport(12, 3, List.of(section("Brain Method", "BRAIN_METHOD", true, 1)), 0, 0);

        // When
        List<Map<String, Object>> kinds = kinds(summary(report));

        // Then
        assertEquals("1 method", kinds.get(0).get("countText"));
    }

    @Test
    @DisplayName("Class cycles and package cycles come first, linked to their sections")
    void givenCyclesAndPackageRelationships_whenCreateViewModel_thenClassCyclesAndPackageCyclesComeFirst() {
        // Given: two class cycles, eight package cycles and a Data Class
        RefactorFirstReportDTO report =
                summaryReport(40, 6, List.of(section("Data Class", "DATA_CLASS", false, 1)), 2, 8);

        // When
        List<Map<String, Object>> kinds = kinds(summary(report));

        // Then
        assertEquals(List.of("CYCLES", "PACKAGEEDGES", "DATA_CLASS"), anchors(kinds));
        assertEquals("Class cycles", kinds.get(0).get("name"));
        assertEquals("2 cycles", kinds.get(0).get("countText"));
        assertEquals("Package cycles", kinds.get(1).get("name"));
        assertEquals("8 cycles", kinds.get(1).get("countText"));
        // each tag names the section it goes to, as the page heads it
        assertEquals("Class Cycles", kinds.get(0).get("target"));
        assertEquals("Package Relationship Removal Priority", kinds.get(1).get("target"));
        assertEquals("Data Class", kinds.get(2).get("target"));
        assertEquals("1 of 40 classes", kinds.get(2).get("countText"));
    }

    @Test
    @DisplayName("No package relationships to remove: no package cycles entry")
    void givenNoPackageRelationshipsToRemove_whenCreateViewModel_thenNoPackageCyclesEntry() {
        // Given: one class cycle, no package relationships section
        RefactorFirstReportDTO report = summaryReport(40, 6, List.of(), 1, 0);

        // When
        List<Map<String, Object>> kinds = kinds(summary(report));

        // Then
        assertEquals(List.of("CYCLES"), anchors(kinds));
        assertEquals("1 cycle", kinds.get(0).get("countText"));
    }

    @Test
    @DisplayName("Each anchor gets its colour family, shape and icon")
    void givenEachAnchor_whenStyled_thenFamilyShapeAndIconMatchTheDesign() {
        // Given: every anchor the report uses, with its level, colour family, shape and icon
        String[][] expected = {
            {"CYCLES", "false", "cycle", "", "ring"},
            {"PACKAGEEDGES", "false", "cycle", "", "ring"},
            {"GOD", "false", "god-class", "class", "eye"},
            {"DATA_CLASS", "false", "other-smell", "class", "data"},
            {"BRAIN_CLASS", "false", "brain-class", "class", "brain"},
            {"RPB", "false", "other-smell", "class", ""},
            {"TB", "false", "other-smell", "class", ""},
            {"SIG_DUP", "false", "other-smell", "class", ""},
            {"BRAIN_METHOD", "true", "brain-method", "method", "brain"},
            {"FEATURE_ENVY", "true", "feature-envy", "method", "magnet"},
            {"INTENSIVE_COUPLING", "true", "coupling", "method", "links-tight"},
            {"DISPERSED_COUPLING", "true", "coupling", "method", "links-apart"},
            {"SHOTGUN_SURGERY", "true", "coupling", "method", "shotgun"},
            {"EXCESSIVE_EXTENSIONS", "false", "other-smell", "class", ""},
            {"LARGE_SEALED_HIERARCHY", "false", "other-smell", "class", ""},
            {"DATA_CLASS_WITH_LOGIC", "false", "other-smell", "class", ""}
        };
        for (String[] row : expected) {
            // When
            KindStyle style = KindStyle.of(row[0], Boolean.parseBoolean(row[1]));

            // Then
            assertEquals(row[2], style.family(), row[0] + " family");
            assertEquals(row[3], style.shape(), row[0] + " shape");
            assertEquals(row[4], style.icon(), row[0] + " icon");
        }
        assertEquals(16, expected.length, "the 14 finding anchors plus the two cycle sections");
    }

    @Test
    @DisplayName("No findings: the summary has no kinds")
    void givenNoFindings_whenCreateViewModel_thenSummaryHasNoKinds() {
        // Given
        RefactorFirstReportDTO report = summaryReport(5, 1, List.of(), 0, 0);

        // When
        Map<String, Object> summary = summary(report);

        // Then
        assertEquals(false, summary.get("hasKinds"));
        assertTrue(kinds(summary).isEmpty());
    }

    @Test
    @DisplayName("Each kind carries the keys its tag prints")
    void givenAKind_whenCreateViewModel_thenItCarriesTheKeysItsTagPrints() {
        // Given
        RefactorFirstReportDTO report = summaryReport(9, 2, List.of(section("God Class", "GOD", false, 1)), 0, 0);

        // When
        Map<String, Object> god = kinds(summary(report)).get(0);

        // Then: God Class has its square, like every kind found in classes, and the eye
        assertEquals("god-class", god.get("family"));
        assertEquals(true, god.get("hasShape"));
        assertEquals("class", god.get("shape"));
        assertEquals(true, god.get("hasIcon"));
        assertEquals("eye", god.get("icon"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> summary(RefactorFirstReportDTO report) {
        return (Map<String, Object>) viewModelFactory.createViewModel(report).get("summary");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> kinds(Map<String, Object> summary) {
        return (List<Map<String, Object>>) summary.get("kinds");
    }

    private static List<Object> anchors(List<Map<String, Object>> kinds) {
        return kinds.stream().map(kind -> kind.get("anchorId")).toList();
    }

    private static DisharmonySectionDTO section(String type, String anchorId, boolean methodLevel, int rows) {
        List<DisharmonyTableRowDTO> tableRows = new java.util.ArrayList<>();
        for (int i = 0; i < rows; i++) {
            tableRows.add(DisharmonyTableRowDTO.builder().cells(List.of()).build());
        }
        return DisharmonySectionDTO.builder()
                .type(type)
                .anchorId(anchorId)
                .title(type)
                .methodLevel(methodLevel)
                .table(DisharmonyTableDTO.builder()
                        .headers(List.of("Class"))
                        .rows(tableRows)
                        .build())
                .build();
    }

    @Test
    @DisplayName("Priority 1, 2 and 3 carry a flag in a findings table, and nothing else does")
    void givenAFindingsTable_whenCreateViewModel_thenPriorities1To3CarryAFlag() {
        // Given: five findings, priorities 1 to 5
        RefactorFirstReportDTO report =
                summaryReport(9, 2, List.of(findingsTable(List.of(1, 2, 3, 4, 5), List.of(1, 1, 1, 1, 1))), 0, 0);

        // When
        List<List<Map<String, Object>>> rows = tableCells(report);

        // Then: the Priority cell (column 1) of the first three rows, and no other cell
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 3; column++) {
                Map<String, Object> cell = rows.get(row).get(column);
                boolean flagged = column == 1 && row < 3;
                assertEquals(flagged, Boolean.TRUE.equals(cell.get("hasFlag")), "row " + row + " column " + column);
                if (flagged) {
                    assertEquals(String.valueOf(row + 1), cell.get("flagLevel"));
                }
            }
        }
    }

    @Test
    @DisplayName("Commit Count is red at two thirds of the table's highest, orange at one third")
    void givenCommitCounts_whenCreateViewModel_thenEachCountGetsItsColourAgainstTheTablesHighest() {
        // Given: the highest count is 30, so red from 20 and orange from 10
        RefactorFirstReportDTO report = summaryReport(
                9, 2, List.of(findingsTable(List.of(1, 2, 3, 4, 5, 6), List.of(30, 20, 19, 10, 9, 0))), 0, 0);

        // When
        List<List<Map<String, Object>>> rows = tableCells(report);

        // Then: only the Commit Count cell (column 2) is coloured
        List<String> colours = new java.util.ArrayList<>();
        for (List<Map<String, Object>> row : rows) {
            Map<String, Object> count = row.get(2);
            colours.add(
                    Boolean.TRUE.equals(count.get("countFar"))
                            ? "red"
                            : Boolean.TRUE.equals(count.get("countNear")) ? "orange" : "plain");
            assertFalse(row.get(0).containsKey("countFar") || row.get(1).containsKey("countFar"), "other cells");
        }
        assertEquals(List.of("red", "red", "orange", "orange", "plain", "plain"), colours);
    }

    @Test
    @DisplayName("A table with fewer than three rows leaves Commit Count plain; three rows are coloured")
    void givenTablesOfOneTwoAndThreeRows_whenCreateViewModel_thenOnlyTheThreeRowTableIsColoured() {
        // Given: the same counts in a one-row, a two-row and a three-row table
        RefactorFirstReportDTO one = summaryReport(9, 2, List.of(findingsTable(List.of(1), List.of(30))), 0, 0);
        RefactorFirstReportDTO two = summaryReport(9, 2, List.of(findingsTable(List.of(1, 2), List.of(30, 10))), 0, 0);
        RefactorFirstReportDTO three =
                summaryReport(9, 2, List.of(findingsTable(List.of(1, 2, 3), List.of(30, 10, 5))), 0, 0);

        // When / Then: nothing to compare in one or two rows
        assertEquals(List.of("plain"), countColours(tableCells(one)));
        assertEquals(List.of("plain", "plain"), countColours(tableCells(two)));
        assertEquals(List.of("red", "orange", "plain"), countColours(tableCells(three)));
    }

    private static List<String> countColours(List<List<Map<String, Object>>> rows) {
        List<String> colours = new java.util.ArrayList<>();
        for (List<Map<String, Object>> row : rows) {
            Map<String, Object> count = row.get(2);
            colours.add(
                    Boolean.TRUE.equals(count.get("countFar"))
                            ? "red"
                            : Boolean.TRUE.equals(count.get("countNear")) ? "orange" : "plain");
        }
        return colours;
    }

    @Test
    @DisplayName("A table where no file has a commit colours no count")
    void givenNoCommits_whenCreateViewModel_thenNoCountIsColoured() {
        // Given
        RefactorFirstReportDTO report = summaryReport(9, 2, List.of(findingsTable(List.of(1, 2), List.of(0, 0))), 0, 0);

        // When
        List<List<Map<String, Object>>> rows = tableCells(report);

        // Then
        for (List<Map<String, Object>> row : rows) {
            assertFalse(Boolean.TRUE.equals(row.get(2).get("countFar"))
                    || Boolean.TRUE.equals(row.get(2).get("countNear")));
        }
    }

    @Test
    @DisplayName("Priority 1, 2 and 3 carry a flag in both relationship tables")
    @SuppressWarnings("unchecked")
    void givenRelationshipTables_whenCreateViewModel_thenPriorities1To3CarryAFlag() {
        // Given: four class links and four package links, priorities 1 to 4
        RefactorFirstReportDTO report = summaryReport(9, 2, List.of(), 0, 0);
        List<ClassRelationshipDTO> classLinks = new java.util.ArrayList<>();
        List<org.hjug.refactorfirst.report.model.PackageRelationshipDTO> packageLinks = new java.util.ArrayList<>();
        for (int priority = 1; priority <= 4; priority++) {
            classLinks.add(ClassRelationshipDTO.builder()
                    .sourceClass("com.example.shop.Order")
                    .targetClass("com.example.shop.Line" + priority)
                    .priority(priority)
                    .build());
            packageLinks.add(org.hjug.refactorfirst.report.model.PackageRelationshipDTO.builder()
                    .sourcePackage("com.example.shop")
                    .targetPackage("com.example.stock" + priority)
                    .priority(priority)
                    .build());
        }
        report.setClassRelationshipsToRemove(ClassRelationshipsToRemoveDTO.builder()
                .hasRelationships(true)
                .relationships(classLinks)
                .build());
        report.getPackageRelationshipsToRemove().setRelationships(packageLinks);

        // When
        Map<String, Object> view = viewModelFactory.createViewModel(report);

        // Then
        for (String table : List.of("classRelationshipsToRemove", "packageRelationshipsToRemove")) {
            List<Map<String, Object>> rows =
                    (List<Map<String, Object>>) ((Map<String, Object>) view.get(table)).get("relationships");
            for (int row = 0; row < 4; row++) {
                assertEquals(row < 3, Boolean.TRUE.equals(rows.get(row).get("hasFlag")), table + " row " + row);
            }
            assertEquals("1", rows.get(0).get("flagLevel"), table);
            assertEquals("3", rows.get(2).get("flagLevel"), table);
        }
    }

    /** A God Class table with the columns Class, Priority and Commit Count. */
    private static DisharmonySectionDTO findingsTable(List<Integer> priorities, List<Integer> commitCounts) {
        List<DisharmonyTableRowDTO> rows = new java.util.ArrayList<>();
        for (int i = 0; i < priorities.size(); i++) {
            rows.add(DisharmonyTableRowDTO.builder()
                    .cells(List.of(
                            org.hjug.refactorfirst.report.model.DisharmonyTableCellDTO.builder()
                                    .content("Order" + i + ".java")
                                    .build(),
                            org.hjug.refactorfirst.report.model.DisharmonyTableCellDTO.builder()
                                    .content(String.valueOf(priorities.get(i)))
                                    .build(),
                            org.hjug.refactorfirst.report.model.DisharmonyTableCellDTO.builder()
                                    .content(String.valueOf(commitCounts.get(i)))
                                    .build()))
                    .build());
        }
        return DisharmonySectionDTO.builder()
                .title("God Classes")
                .anchorId("GOD")
                .table(DisharmonyTableDTO.builder()
                        .headers(List.of("Class", "Priority", "Commit Count"))
                        .rows(rows)
                        .build())
                .build();
    }

    @SuppressWarnings("unchecked")
    private List<List<Map<String, Object>>> tableCells(RefactorFirstReportDTO report) {
        List<Map<String, Object>> sections = (List<Map<String, Object>>)
                viewModelFactory.createViewModel(report).get("disharmonies");
        List<Map<String, Object>> rows = (List<Map<String, Object>>)
                ((Map<String, Object>) sections.get(0).get("table")).get("rows");
        List<List<Map<String, Object>>> cells = new java.util.ArrayList<>();
        for (Map<String, Object> row : rows) {
            cells.add((List<Map<String, Object>>) row.get("cells"));
        }
        return cells;
    }

    private static RefactorFirstReportDTO summaryReport(
            int classCount,
            int packageCount,
            List<DisharmonySectionDTO> sections,
            int classCycleRows,
            int packageCycles) {
        List<CycleSummaryDTO> cycles = new java.util.ArrayList<>();
        for (int i = 0; i < classCycleRows; i++) {
            cycles.add(CycleSummaryDTO.builder()
                    .cycleName("com.example.shop.Order" + i)
                    .build());
        }
        return RefactorFirstReportDTO.builder()
                .project(ProjectMetadataDTO.builder()
                        .name("ShopProject")
                        .hasAnyDisharmony(true)
                        .build())
                .classMap(GraphVisualDTO.builder().classCount(classCount).build())
                .packageMap(GraphVisualDTO.builder().classCount(packageCount).build())
                .packageRelationshipsToRemove(PackageRelationshipsToRemoveDTO.builder()
                        .cycleCount(packageCycles)
                        .hasRelationships(packageCycles > 0)
                        .build())
                .hasDisharmonies(!sections.isEmpty())
                .disharmonies(sections)
                .classCycles(ClassCyclesDTO.builder()
                        .hasCycles(classCycleRows > 0)
                        .summary(cycles)
                        .build())
                .build();
    }

    @DisplayName("A count too big for whole-number arithmetic is still coloured")
    @Test
    void givenCountsNearTheLargestNineDigitNumber_whenColoured_thenTheyAreRedNotMissed() {
        // Given / When
        Map<String, Object> view = new java.util.HashMap<>();
        ViewModelFactory.countColour(view, 999_999_999, 999_999_999);

        // Then: three times the count does not wrap round to a negative number
        assertEquals(true, view.get("countFar"));
    }
}
