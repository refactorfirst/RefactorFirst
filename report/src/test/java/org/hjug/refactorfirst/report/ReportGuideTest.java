package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The limits group of "What things mean": the same 25 rows in every report. */
class ReportGuideTest {

    /** Shared with mustache.dual-engine.test.cjs, which renders the same rows on the Node engine. */
    private static final String LIMITS_JSON = "golden/mustache/report-guide-limits.json";

    @DisplayName("25 limit rows, each with its anchor, finding, normal side and better side")
    @Test
    void givenLimits_whenGuideBuilt_thenTwentyFiveRowsEachWithAnchorFindingNormalAndBetter() {
        // When
        List<ReportGuide.LimitRow> rows = ReportGuide.limitRows();

        // Then
        assertEquals(25, rows.size());
        ReportGuide.LimitRow first = rows.get(0);
        assertEquals("LIMIT_GOD_ATFD", first.id());
        assertEquals("uses of other classes' data", first.number());
        assertEquals("God Class", first.finding());
        assertEquals("up to 5", first.normal());
        assertEquals("lower", first.better());
        ReportGuide.LimitRow cohesion = row(rows, "LIMIT_GOD_TCC");
        assertEquals("0.33 or more", cohesion.normal());
        assertEquals("higher", cohesion.better());
        ReportGuide.LimitRow describesOnly = row(rows, "LIMIT_DATA_CLASS_WMC");
        assertEquals("counts when under 47", describesOnly.normal());
        assertEquals("neither", describesOnly.better());
        // Fewer Brain Methods is better, though the count only describes a Brain Class
        ReportGuide.LimitRow brainMethods = row(rows, "LIMIT_BRAIN_CLASS_BrainMethods");
        assertEquals("counts when 1 or more", brainMethods.normal());
        assertEquals("lower", brainMethods.better());
        assertTrue(brainMethods.flaggedWhen().startsWith("Part of the finding"), brainMethods.flaggedWhen());
        assertEquals("neither", row(rows, "LIMIT_FEATURE_ENVY_FDP").better());
        Set<String> ids = new HashSet<>();
        for (ReportGuide.LimitRow limitRow : rows) {
            assertTrue(limitRow.id().matches("LIMIT_[A-Z_]+_[A-Za-z]+"), limitRow.id());
            assertTrue(ids.add(limitRow.id()), "ids are unique: " + limitRow.id());
        }
    }

    @DisplayName("Each row carries what it measures, when it is flagged, why that value and what it may signal")
    @Test
    void givenEachRow_whenGuideBuilt_thenItCarriesWhatItMeasuresTheFlagValueWhyAndWhatItMaySignal() {
        // When
        List<ReportGuide.LimitRow> rows = ReportGuide.limitRows();

        // Then
        for (ReportGuide.LimitRow limitRow : rows) {
            assertFalse(limitRow.measures().isBlank(), limitRow.id() + " measures");
            assertFalse(limitRow.flaggedWhen().isBlank(), limitRow.id() + " flaggedWhen");
            assertFalse(limitRow.why().isBlank(), limitRow.id() + " why");
            assertFalse(limitRow.mayMean().isBlank(), limitRow.id() + " mayMean");
        }
        assertEquals("Flagged when it is over 5.", rows.get(0).flaggedWhen());
        assertTrue(row(rows, "LIMIT_DATA_CLASS_WMC").flaggedWhen().startsWith("Part of the finding when it is"));
    }

    @DisplayName("A number two kinds share is explained for each kind on its own")
    @Test
    void givenANumberSharedByKinds_whenGuideBuilt_thenEachKindHasItsOwnExplanation() {
        // When
        List<ReportGuide.LimitRow> rows = ReportGuide.limitRows();

        // Then: no two kinds that share a number share its explanation
        Map<String, List<ReportGuide.LimitRow>> byNumber =
                rows.stream().collect(Collectors.groupingBy(ReportGuide.LimitRow::number));
        int shared = 0;
        for (List<ReportGuide.LimitRow> sameNumber : byNumber.values()) {
            if (sameNumber.size() < 2) {
                continue;
            }
            shared++;
            Set<String> explanations = new HashSet<>();
            for (ReportGuide.LimitRow limitRow : sameNumber) {
                assertTrue(
                        explanations.add(limitRow.why() + limitRow.mayMean()),
                        limitRow.id() + " repeats another kind's words");
            }
        }
        assertEquals(7, shared, "WMC, ATFD, TCC, LOC, MAXNESTING, CINT and CDISP are each used by two or three kinds");
        // a Data Class is simple: its complexity row must not read as a problem
        ReportGuide.LimitRow dataClassComplexity = row(rows, "LIMIT_DATA_CLASS_WMC");
        assertFalse(dataClassComplexity.mayMean().contains("several jobs"), dataClassComplexity.mayMean());
        // a Brain Class's lines are the class's, with the class limit
        ReportGuide.LimitRow brainClassLines = row(rows, "LIMIT_BRAIN_CLASS_LOC");
        assertEquals("Lines of code in the whole class.", brainClassLines.measures());
        assertFalse(brainClassLines.why().contains("method limit"), brainClassLines.why());
        // a God Class counts the classes it takes data from; Feature Envy counts the fields
        assertTrue(row(rows, "LIMIT_GOD_ATFD").measures().contains("other classes"));
        assertTrue(row(rows, "LIMIT_FEATURE_ENVY_ATFD").measures().contains("fields"));
        // having Brain Methods is a problem, even though they alone do not make a Brain Class
        ReportGuide.LimitRow brainMethods = row(rows, "LIMIT_BRAIN_CLASS_BrainMethods");
        assertFalse(brainMethods.flaggedWhen().contains("not a problem"), brainMethods.flaggedWhen());
    }

    @DisplayName("Every report, with findings or none, gets the same 25 rows")
    @Test
    @SuppressWarnings("unchecked")
    void givenAnyReport_whenCreateViewModel_thenGuideHasTheSameTwentyFiveRows() {
        // Given: a report with findings and an empty one
        RefactorFirstReportDTO withFindings = InteractiveTemplateFixture.reportDto();
        RefactorFirstReportDTO empty = RefactorFirstReportDTO.builder().build();

        // When
        Map<String, Object> guideWith = (Map<String, Object>)
                new ViewModelFactory().createViewModel(withFindings).get("guide");
        Map<String, Object> guideEmpty = (Map<String, Object>)
                new ViewModelFactory().createViewModel(empty).get("guide");

        // Then
        List<Map<String, Object>> limits = (List<Map<String, Object>>) guideWith.get("limits");
        assertEquals(25, limits.size());
        assertEquals(guideWith, guideEmpty);
        assertEquals("LIMIT_GOD_ATFD", limits.get(0).get("id"));
    }

    @DisplayName("The rows the Node engine renders are the rows the Java templates read")
    @Test
    void givenLimitRows_whenSerialised_thenTheyMatchTheSharedFixtureTheNodeEngineReads() throws Exception {
        // When
        String json = new ObjectMapper()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .writeValueAsString(ReportGuide.limitsView());

        // Then
        try (InputStream in = getClass().getResourceAsStream("/" + LIMITS_JSON)) {
            assertNotNull(in, "missing /" + LIMITS_JSON);
            String expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            assertEquals(expected.strip(), json.replace("\r\n", "\n").strip());
        }
    }

    @DisplayName("Weighted method count: each method counts 1, then 1 more for each branch point")
    @Test
    void weightedMethodCount_saysEachMethodStartsAtOne() {
        // Given: a class of methods with no branches still has a WMC of one per method
        List<ReportGuide.LimitRow> rows = ReportGuide.limitRows();

        // Then: every row for WMC says so, not only that branch points are added up
        for (String id : List.of("LIMIT_GOD_WMC", "LIMIT_DATA_CLASS_WMC", "LIMIT_BRAIN_CLASS_WMC")) {
            String measures = row(rows, id).measures();
            assertTrue(measures.contains("Each method counts 1"), id + ": " + measures);
            assertTrue(measures.contains("1 more for each branch point"), id + ": " + measures);
        }
    }

    @DisplayName("Cyclomatic complexity: one plus each decision, never the number of paths")
    @Test
    void cyclomaticComplexity_countsDecisionsNotPaths() {
        // Given: two ifs one after the other make four paths, but the number is three
        String measures =
                row(ReportGuide.limitRows(), "LIMIT_BRAIN_METHOD_CYCLO").measures();

        // Then
        assertTrue(measures.contains("one, plus one for every if, loop, case"), measures);
        assertFalse(measures.contains("number of separate paths"), measures);
    }

    private static ReportGuide.LimitRow row(List<ReportGuide.LimitRow> rows, String id) {
        return rows.stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(id));
    }

    @org.junit.jupiter.api.DisplayName("Each limit row carries its kind's shape and icon, as its tag does")
    @org.junit.jupiter.api.Test
    void givenLimits_whenViewBuilt_thenEachRowCarriesItsKindStyle() {
        // When
        java.util.List<java.util.Map<String, Object>> rows = ReportGuide.limitsView();

        // Then
        java.util.Map<String, java.util.Map<String, Object>> byFinding = new java.util.LinkedHashMap<>();
        for (java.util.Map<String, Object> row : rows) {
            org.junit.jupiter.api.Assertions.assertNotNull(row.get("family"), String.valueOf(row.get("id")));
            byFinding.putIfAbsent((String) row.get("finding"), row);
        }
        java.util.Map<String, Object> god = byFinding.get("God Class");
        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.List.of("god-class", false, "god"),
                java.util.List.of(god.get("family"), god.get("hasShape"), god.get("icon")));
        java.util.Map<String, Object> data = byFinding.get("Data Class");
        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.List.of("other-smell", "class", "data"),
                java.util.List.of(data.get("family"), data.get("shape"), data.get("icon")));
        java.util.Map<String, Object> envy = byFinding.get("Feature Envy");
        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.List.of("feature-envy", "method", "magnet"),
                java.util.List.of(envy.get("family"), envy.get("shape"), envy.get("icon")));
        // in the same order as the tags in What things mean
        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.List.of(
                        "God Class",
                        "Data Class",
                        "Brain Class",
                        "Brain Method",
                        "Feature Envy",
                        "Intensive Coupling",
                        "Dispersed Coupling",
                        "Shotgun Surgery"),
                new java.util.ArrayList<>(byFinding.keySet()));
    }
}
