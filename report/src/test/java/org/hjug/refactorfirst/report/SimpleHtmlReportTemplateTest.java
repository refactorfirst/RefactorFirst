package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T3.1 (Red): renders the simple-report mustache template from the view model and asserts
 * section-by-section parity with the current {@link SimpleHtmlReport} string output — nav menu,
 * relationship tables, disharmony sections, cycle summary, largest-cycle breakdown, footer
 * timestamp — before the template lands (red: the simple-report template does not exist yet).
 */
class SimpleHtmlReportTemplateTest {

    private final TemplateEngine templateEngine = new TemplateEngine();

    private static final String TEMPLATE_RESOURCE = "templates/refactor-first-simple-report.mustache";

    @DisplayName("Simple report template renders the disharmony section title, anchor and guidance")
    @Test
    void rendersDisharmonySectionFromViewModel() throws Exception {
        // Given: a God Class disharmony section in the view model
        Map<String, Object> section = disharmonySection();

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationshipsToRemove());
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.of(section));
        view.put("classCycles", classCycles());

        // When: the simple-report template renders the section
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the section carries its anchor, title, problem and solution
        assertTrue(html.contains("God Classes"), html);
        assertTrue(html.contains("id=\"GOD\""), html);
        assertTrue(html.contains("God Classes take on too much responsibility"), html);
        assertTrue(html.contains("Extract related islands of functionality"), html);
    }

    @DisplayName("Simple report template renders the disharmony table headers and rows")
    @Test
    void rendersDisharmonyTableFromViewModel() throws Exception {
        // Given: a God Class disharmony section whose table ranks classes by priority
        Map<String, Object> section = disharmonySection();

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationshipsToRemove());
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.of(section));
        view.put("classCycles", classCycles());

        // When: the simple-report template renders the section table
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the table carries headers and ranked rows
        assertTrue(html.contains("<table"), html);
        assertTrue(html.contains("<th scope=\"col\">Class</th>"), html);
        assertTrue(html.contains("<th scope=\"col\">Priority</th>"), html);
        assertTrue(html.contains("TestClass.java"), html);
    }

    @DisplayName("Simple report template renders navigation menu anchors from the view model")
    @Test
    void rendersNavMenuAnchorsFromViewModel() throws Exception {
        // Given: a view model whose disharmonies and cycles produce menu entries
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationshipsToRemove());
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.of(disharmonySection()));
        view.put("classCycles", classCycles());

        // When: the simple-report template renders the navigation
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the nav carries the section anchors
        assertTrue(html.contains("<nav"), html);
        assertTrue(html.contains("id=\"GOD\""), html);
    }

    @DisplayName("Simple report template renders the class relationship remediation table from the view model")
    @Test
    void rendersRelationshipRemediationTableFromViewModel() throws Exception {
        // Given: a view model with one class relationship to remove
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationshipsToRemove());
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.<Map<String, Object>>of());
        view.put("classCycles", classCycles());

        // When: the simple-report template renders the relationship table
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the remediation table names source and target classes
        assertTrue(html.contains("Class Relationship Removal Priority"), html);
        assertTrue(html.contains("com.example.A"), html);
    }

    @DisplayName("Simple report omits class links when source paths are empty")
    @Test
    void omitsClassLinksWhenSourcePathsAreEmpty() throws Exception {
        // Given: class relationships and a cycle-break class with names but no source paths
        Map<String, Object> classRow = new LinkedHashMap<>();
        classRow.put("sourceClass", "com.example.A");
        classRow.put("targetClass", "com.example.B");
        classRow.put("sourceClassPath", "");
        classRow.put("targetClassPath", null);
        classRow.put("weight", 1);
        classRow.put("priority", 1);
        classRow.put("cycleCount", 1);
        classRow.put("effortRank", 1);
        classRow.put("sourceMarked", false);
        classRow.put("targetMarked", false);

        Map<String, Object> classRelationships = new LinkedHashMap<>();
        classRelationships.put("cycleCount", 1);
        classRelationships.put("relationshipsToRemoveCount", 1);
        classRelationships.put("hasRelationships", true);
        classRelationships.put("relationships", List.of(classRow));

        Map<String, Object> breakdownRow = new LinkedHashMap<>();
        breakdownRow.put("className", "NoPathClass");
        breakdownRow.put("classPath", "");
        breakdownRow.put("marked", false);
        breakdownRow.put("edgesHtml", "");
        Map<String, Object> largestCycle = new LinkedHashMap<>();
        largestCycle.put("hasCycleMap", true);
        largestCycle.put("cycleName", "A -> B -> A");
        largestCycle.put("classCount", 1);
        largestCycle.put("relationshipCount", 0);
        largestCycle.put("breakdown", List.of(breakdownRow));
        Map<String, Object> classCycles = new LinkedHashMap<>();
        classCycles.put("hasCycles", true);
        classCycles.put("summary", List.of());
        classCycles.put("largestCycle", largestCycle);

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationships);
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.<Map<String, Object>>of());
        view.put("classCycles", classCycles);

        // When: the simple-report template renders the relationships
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: class names remain visible without linking to the repository root
        assertTrue(html.contains("<td align=\"left\">com.example.A &#8594; com.example.B : 1</td>"), html);
        assertTrue(html.contains("<td align=\"left\">NoPathClass</td>"), html);
        assertFalse(html.contains("href=\"https://github.com/test/test/blob/\">com.example.A"), html);
        assertFalse(html.contains("href=\"https://github.com/test/test/blob/\">NoPathClass"), html);
    }

    @DisplayName("Simple report package relationships link their packages and classes")
    @Test
    void rendersPackageRelationshipLinksFromViewModel() throws Exception {
        // Given: a view model with package and class source paths
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationshipsToRemove());
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemoveWithLinks());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.<Map<String, Object>>of());
        view.put("classCycles", classCycles());

        // When: the simple-report template renders package relationship remediation
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: both package and nested class names link to their repository paths
        assertTrue(
                html.contains(
                        "<a href=\"https://github.com/test/test/blob/src/main/java/com/example\" target=\"_blank\" rel=\"noopener\">com.example</a>"),
                html);
        assertTrue(
                html.contains(
                        "<a href=\"https://github.com/test/test/blob/src/main/java/com/other\" target=\"_blank\" rel=\"noopener\">com.other</a>"),
                html);
        assertTrue(
                html.contains(
                        "<a href=\"https://github.com/test/test/blob/src/main/java/com/example/A.java\" target=\"_blank\" rel=\"noopener\">A</a>"),
                html);
        assertTrue(
                html.contains(
                        "<a href=\"https://github.com/test/test/blob/src/main/java/com/example/B.java\" target=\"_blank\" rel=\"noopener\">B</a>"),
                html);
    }

    @DisplayName("Simple report template renders the footer publication timestamp")
    @Test
    void rendersFooterTimestampFromViewModel() throws Exception {
        // Given: a view model whose project carries the scan timestamp
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project());
        view.put("classMap", classMap());
        view.put("classRelationshipsToRemove", classRelationshipsToRemove());
        view.put("packageMap", packageMap());
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove());
        view.put("hasDisharmonies", true);
        view.put("disharmonies", List.<Map<String, Object>>of());
        view.put("classCycles", classCycles());

        // When: the simple-report template renders the footer
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the footer carries the publication timestamp
        assertTrue(html.contains("Last Published: 9/8/26, 7:34 PM"), html);
    }

    // ── fixture helpers ───────────────────────────────────────────────────────

    private Map<String, Object> project() {
        Map<String, Object> project = new LinkedHashMap<>();
        project.put("name", "TestProject");
        project.put("version", "1.0.0");
        project.put("repoUrl", "https://github.com/test/test/blob/");
        project.put("baseDir", "/test");
        project.put("scanTimestamp", "9/8/26, 7:34 PM");
        project.put("hasAnyDisharmony", true);
        project.put("analysisFailed", false);
        return project;
    }

    private Map<String, Object> classMap() {
        Map<String, Object> classMap = new LinkedHashMap<>();
        classMap.put("graphId", "classGraph");
        classMap.put("classCount", 10);
        classMap.put("relationshipCount", 20);
        classMap.put("dotThreshold", 4000);
        classMap.put("dotThresholdExceeded", false);
        classMap.put("hasEdges", false);
        return classMap;
    }

    private Map<String, Object> classRelationshipsToRemove() {
        Map<String, Object> relationships = new LinkedHashMap<>();
        relationships.put("cycleCount", 1);
        relationships.put("relationshipsToRemoveCount", 1);
        relationships.put("hasRelationships", true);
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sourceClass", "com.example.A");
        row.put("targetClass", "com.example.B");
        row.put("sourceClassPath", "src/main/java/com/example/A.java");
        row.put("sourceClassUrl", "https://github.com/test/test/blob/src/main/java/com/example/A.java");
        row.put("targetClassPath", "src/main/java/com/example/B.java");
        row.put("targetClassUrl", "https://github.com/test/test/blob/src/main/java/com/example/B.java");
        row.put("simpleSourceClassName", "A");
        row.put("simpleTargetClassName", "B");
        row.put("sourceMarked", true);
        row.put("targetMarked", false);
        row.put("weight", 5);
        row.put("priority", 1);
        row.put("cycleCount", 3);
        row.put("effortRank", 2);
        row.put("alsoRemovesPackageRelationship", false);
        row.put("packageCycleCount", 0);
        rows.add(row);
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("cycleCount", 1);
        value.put("relationshipsToRemoveCount", 1);
        value.put("hasRelationships", true);
        value.put("relationships", rows);
        return value;
    }

    private Map<String, Object> packageMap() {
        Map<String, Object> packageMap = new LinkedHashMap<>();
        packageMap.put("graphId", "packageGraph");
        packageMap.put("classCount", 0);
        packageMap.put("relationshipCount", 0);
        packageMap.put("dotThreshold", 4000);
        packageMap.put("dotThresholdExceeded", false);
        packageMap.put("hasEdges", false);
        return packageMap;
    }

    private Map<String, Object> packageRelationshipsToRemove() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("cycleCount", 0);
        value.put("relationshipsToRemoveCount", 0);
        value.put("hasRelationships", false);
        value.put("relationships", new ArrayList<Map<String, Object>>());
        return value;
    }

    private Map<String, Object> packageRelationshipsToRemoveWithLinks() {
        Map<String, Object> classRelationship = new LinkedHashMap<>();
        classRelationship.put("sourceClassPath", "src/main/java/com/example/A.java");
        classRelationship.put("sourceClassUrl", "https://github.com/test/test/blob/src/main/java/com/example/A.java");
        classRelationship.put("targetClassPath", "src/main/java/com/example/B.java");
        classRelationship.put("targetClassUrl", "https://github.com/test/test/blob/src/main/java/com/example/B.java");
        classRelationship.put("simpleSourceClassName", "A");
        classRelationship.put("simpleTargetClassName", "B");
        classRelationship.put("weight", 5);

        Map<String, Object> packageRelationship = new LinkedHashMap<>();
        packageRelationship.put("sourcePackage", "com.example");
        packageRelationship.put("targetPackage", "com.other");
        packageRelationship.put("sourcePackagePath", "src/main/java/com/example");
        packageRelationship.put("sourcePackageUrl", "https://github.com/test/test/blob/src/main/java/com/example");
        packageRelationship.put("targetPackagePath", "src/main/java/com/other");
        packageRelationship.put("targetPackageUrl", "https://github.com/test/test/blob/src/main/java/com/other");
        packageRelationship.put("sourceMarked", true);
        packageRelationship.put("targetMarked", false);
        packageRelationship.put("weight", 7);
        packageRelationship.put("priority", 1);
        packageRelationship.put("cycleCount", 2);
        packageRelationship.put("effortRank", 1);
        packageRelationship.put("classRelationshipsToBreakPackage", List.of(classRelationship));

        Map<String, Object> value = new LinkedHashMap<>();
        value.put("cycleCount", 1);
        value.put("relationshipsToRemoveCount", 1);
        value.put("hasRelationships", true);
        value.put("relationships", List.of(packageRelationship));
        return value;
    }

    private Map<String, Object> classCycles() {
        Map<String, Object> classCycles = new LinkedHashMap<>();
        classCycles.put("hasCycles", false);
        classCycles.put("summary", new ArrayList<Map<String, Object>>());
        classCycles.put("largestCycle", null);
        return classCycles;
    }

    private Map<String, Object> disharmonySection() {
        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("canvasId", "chart_GOD");
        chart.put("xaxisLabel", "Effort to refactor");
        chart.put("yAxisLabel", "Relative churn");
        List<Map<String, Object>> bubbles = new ArrayList<>();
        Map<String, Object> bubble = new LinkedHashMap<>();
        bubble.put("id", "TestClass");
        bubble.put("label", "TestClass.java");
        bubble.put("x", 5);
        bubble.put("y", 10);
        bubble.put("r", 24);
        bubble.put("priority", 1);
        bubble.put("effortRank", 5);
        bubble.put("changePronenessRank", 10);
        bubbles.add(bubble);
        chart.put("bubbles", bubbles);

        Map<String, Object> table = new LinkedHashMap<>();
        table.put("headers", List.of("Class", "Priority"));
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> row = new LinkedHashMap<>();
        List<Map<String, Object>> cells = new ArrayList<>();
        Map<String, Object> cell = new LinkedHashMap<>();
        cell.put("content", "TestClass.java");
        cell.put("path", "src/main/java/TestClass.java");
        cell.put("align", "left");
        cells.add(cell);
        Map<String, Object> cell2 = new LinkedHashMap<>();
        cell2.put("content", "1");
        cell2.put("align", "right");
        cells.add(cell2);
        row.put("cells", cells);
        rows.add(row);
        table.put("rows", rows);

        Map<String, Object> section = new LinkedHashMap<>();
        section.put("type", "God Class");
        section.put("anchorId", "GOD");
        section.put("title", "God Classes");
        section.put("methodLevel", false);
        section.put("problem", "God Classes take on too much responsibility,");
        section.put(
                "solution",
                "Extract related islands of functionality into separate classes.  "
                        + "Leave God classes that don't change often alone.");
        section.put("maxPriority", 5);
        section.put("chart", chart);
        section.put("table", table);
        return section;
    }

    // ---- Both parts on the simple page ----

    private static final java.util.regex.Pattern BACK_TO_TOP = java.util.regex.Pattern.compile(
            "<p class=\"rf-back-top\"><a href=\"#IN_THIS_REPORT\">&#8593; Back to top</a></p>");

    /** The fixture report, through the real view model: two kinds, a class cycle, the 25 limits. */
    private static Map<String, Object> populatedView() {
        Map<String, Object> view = new ViewModelFactory().createViewModel(InteractiveTemplateFixture.reportDto());
        view.put("namedInMore", InteractiveTemplateFixture.namedInMore());
        return view;
    }

    @DisplayName("The simple page: more than five, the sentence under the list ends without a colon")
    @Test
    void givenMoreThanFiveClasses_whenSimpleRendered_thenTheSentenceUnderTheListEndsWithoutAColon() throws Exception {
        // Given
        Map<String, Object> view = populatedView();
        view.put("namedInMore", InteractiveTemplateTest.moreThanFive());

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then
        InteractiveTemplateTest.assertMoreThanFiveSentence(html);
    }

    @DisplayName("The simple page shows the premise, the index, the summary and What things mean")
    @Test
    void givenPopulatedView_whenSimpleRendered_thenPremiseIndexSummaryAndWhatThingsMeanRender() throws Exception {
        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, populatedView());

        // Then: premise, index, summary, in that order, before the first findings section
        int premise = html.indexOf(InteractiveTemplateTest.PREMISE);
        int indexHeading = html.indexOf("<h2 id=\"IN_THIS_REPORT\"");
        int index = html.indexOf("<nav class=\"rf-index\" aria-label=\"In this report\">");
        int summary = html.indexOf("<h2 id=\"FINDINGS_SUMMARY\"");
        int summaryBox = html.indexOf("<div class=\"rf-summary rf-box\">", summary);
        int firstSection = html.indexOf("<section id=\"CLASSEDGES\"");
        assertTrue(
                premise > 0 && indexHeading > premise && index > indexHeading,
                "slogan, then the index heading above its box");
        assertTrue(
                summary > index && summaryBox > summary && firstSection > summaryBox,
                "the summary heading above its box");
        assertTrue(
                html.contains(InteractiveTemplateTest.counter(10, "classes analysed"))
                        && html.contains(InteractiveTemplateTest.counter(0, "packages analysed")),
                "counters");
        // each tag leads to a section that exists on this page
        java.util.regex.Matcher tags = java.util.regex.Pattern.compile(
                        "<a class=\"rf-tag rf-kind-[a-z-]+\" href=\"#([A-Z_]+)\" title=\"Go to [^\"]+\">")
                .matcher(html);
        int tagCount = 0;
        while (tags.find()) {
            tagCount++;
            assertTrue(html.contains("id=\"" + tags.group(1) + "\""), "target " + tags.group(1));
        }
        assertEquals(3, tagCount, "class cycles, God Class, Feature Envy");
        assertFalse(html.contains("rf-summary-line") || html.contains("Each tag links to its section"), "no line");
        // What things mean, after the last findings section, with the 25 limit rows and one fold-open part
        int meaning = html.indexOf("<h2 id=\"WHAT_THINGS_MEAN\"");
        assertTrue(meaning > html.indexOf("id=\"CYCLEMAP\""), "at the bottom");
        assertTrue(
                html.contains("<h3 id=\"MEANING_TAGS\">")
                        && html.contains("<h3 id=\"MEANING_COLUMNS\">")
                        && html.contains("<h3 id=\"MEANING_LIMITS\">"),
                "three groups");
        for (ReportGuide.LimitRow row : ReportGuide.limitRows()) {
            assertTrue(html.contains("<td id=\"" + row.id() + "\">"), row.id());
        }
        assertEquals(1, html.split("<details", -1).length - 1, "one fold-open part");
        assertEquals(1, html.split(" a method</span>", -1).length - 1, "the key appears once");
        InteractiveTemplateTest.assertGlossaryKeyAndFlags(html);
        InteractiveTemplateTest.assertNamedInMore(html);
        assertFalse(html.contains("<script"), "no script");
    }

    @DisplayName("The simple page flags priority 1, colours a marked Commit Count, and explains both")
    @Test
    void givenPopulatedView_whenSimpleRendered_thenPriorityOneHasItsFlagAndTheOneRowCountIsPlain() throws Exception {
        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, populatedView());

        // Then
        String flag =
                "<svg class=\"rf-flag rf-flag-1\" width=\"16\" height=\"16\" aria-hidden=\"true\" focusable=\"false\">"
                        + "<use href=\"#rf-icon-flag\"/></svg>";
        String god = html.substring(html.indexOf("id=\"GOD\""), html.indexOf("id=\"FEATURE_ENVY\""));
        assertTrue(god.contains("<td align=\"right\">" + flag + "1</td>"), god);
        assertTrue(god.contains("<td align=\"right\">7</td>"), "one row: nothing to compare");
        Map<String, Object> marked = populatedView();
        InteractiveTemplateTest.godCountCell(marked).put("countFar", true);
        String red = templateEngine.render(TEMPLATE_RESOURCE, marked);
        assertTrue(red.contains("<td align=\"right\"><span class=\"rf-limit-far\">7</span></td>"), "a marked count");
        String links = html.substring(html.indexOf("id=\"CLASSEDGES\""), html.indexOf("id=\"GOD\""));
        assertTrue(links.contains("<td align=\"right\">" + flag + "1</td>"), "relationship table too");
        assertTrue(html.contains("<symbol id=\"rf-icon-flag\""), "the flag is in the sprite");
        InteractiveTemplateTest.assertFlagAndCountLines(
                html.substring(html.indexOf("id=\"MEANING_TAGS\""), html.indexOf("id=\"MEANING_COLUMNS\"")));
    }

    @DisplayName("The simple page: God Class draws its square and the eye everywhere, and no triangle is left")
    @Test
    void givenPopulatedView_whenSimpleRendered_thenGodClassDrawsItsSquareAndTheEyeAndNoTriangle() throws Exception {
        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, populatedView());

        // Then
        InteractiveTemplateTest.assertGodClassMarks(html);
    }

    @DisplayName("Each section heading on the simple page carries its kind's marks")
    @Test
    void givenPopulatedView_whenSimpleRendered_thenEachSectionHeadingCarriesItsKindMarks() throws Exception {
        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, populatedView());

        // Then
        String god = InteractiveTemplateTest.headingAt(html, "<h2 id=\"GOD-title\"");
        assertEquals(List.of("rf-icon-eye", "rf-shape-class"), InteractiveTemplateTest.marksIn(god), god);
        String envy = InteractiveTemplateTest.headingAt(html, "<h2 id=\"FEATURE_ENVY-title\"");
        // the icon sits left of the words and the class or method sign right of them
        assertTrue(
                envy.indexOf("rf-icon-magnet") < envy.indexOf("Feature Envy")
                        && envy.indexOf("Feature Envy") < envy.indexOf("rf-shape-method"),
                envy);
        assertTrue(envy.contains("<span class=\"rf-heading-marks rf-heading-sign\" aria-hidden=\"true\">"), envy);
        assertTrue(
                envy.contains("<use href=\"#rf-shape-method\"/>") && envy.contains("<use href=\"#rf-icon-magnet\"/>"),
                envy);
        for (String id : List.of("CLASSEDGES-title", "CYCLES-title")) {
            String heading = InteractiveTemplateTest.headingAt(html, "<h2 id=\"" + id + "\"");
            assertTrue(heading.contains("<use href=\"#rf-icon-ring\"/>"), heading);
        }
        // the marks keep a small size of their own where styles are stripped, and are hidden from readers
        java.util.regex.Matcher marks = java.util.regex.Pattern.compile(
                        "<span class=\"rf-heading-marks[^\"]*\" aria-hidden=\"true\">(.*?)</span>",
                        java.util.regex.Pattern.DOTALL)
                .matcher(html);
        int found = 0;
        while (marks.find()) {
            found++;
            assertTrue(marks.group(1).contains("width=\"20\" height=\"20\""), marks.group(1));
        }
        assertEquals(
                6, found, "God Class icon and sign; Feature Envy icon and sign; class relationships; class cycles");
        assertEquals("God Classes", InteractiveTemplateTest.headingWords(god));
        assertEquals("Feature Envy", InteractiveTemplateTest.headingWords(envy));
    }

    @DisplayName("The simple page's index has no map lines")
    @Test
    void givenPopulatedView_whenSimpleRendered_thenIndexHasNoMapLines() throws Exception {
        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, populatedView());

        // Then
        int start = html.indexOf("<nav class=\"rf-index\"");
        String index = html.substring(start, html.indexOf("</nav>", start));
        assertFalse(index.contains("CLASSMAP") || index.contains("PACKAGEMAP"), index);
        assertFalse(index.contains("2D and 3D"), index);
        assertTrue(index.contains("<a href=\"#CLASSEDGES\">Class relationship removal priority</a>"), index);
        assertTrue(index.contains("<a href=\"#CYCLEMAP\">Largest class cycle</a>"), index);
        assertTrue(index.contains("<a href=\"#WHAT_THINGS_MEAN\">What things mean</a>"), index);
        // every line is a link to something on the page
        java.util.regex.Matcher links =
                java.util.regex.Pattern.compile("href=\"#([A-Z_]+)\"").matcher(index);
        while (links.find()) {
            assertTrue(html.contains("id=\"" + links.group(1) + "\""), "index target " + links.group(1));
        }
    }

    @DisplayName("Every part of the simple page ends with a link back to the top")
    @Test
    void givenPopulatedView_whenSimpleRendered_thenEverySectionEndsWithBackToTop() throws Exception {
        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, populatedView());

        // Then: each findings section holds exactly one, as its last element
        java.util.regex.Matcher sections = java.util.regex.Pattern.compile(
                        "<section id=\"([A-Z_]+)\"(.*?)</section>", java.util.regex.Pattern.DOTALL)
                .matcher(html);
        int sectionCount = 0;
        while (sections.find()) {
            sectionCount++;
            String body = sections.group(2);
            assertEquals(1, count(BACK_TO_TOP, body), sections.group(1));
            assertTrue(
                    body.strip().endsWith("</p>") && body.lastIndexOf("rf-back-top") > body.lastIndexOf("</table>"),
                    sections.group(1) + " ends with it");
        }
        assertTrue(sectionCount >= 5, "class relationships, two kinds, cycles, cycle map: " + sectionCount);
        // plus What things mean; the findings summary sits at the top, so it has none
        assertEquals(sectionCount + 1, count(BACK_TO_TOP, html));
        String summary = html.substring(html.indexOf("id=\"FINDINGS_SUMMARY\""), html.indexOf("<section id="));
        assertEquals(0, count(BACK_TO_TOP, summary), "none under the findings summary");
    }

    @DisplayName("With styles removed every tag still reads as its name")
    @Test
    void givenPopulatedView_whenStylesRemoved_thenEveryTagStillReadsAsItsName() throws Exception {
        // Given: the page as GitHub's step summary shows it, with the style block stripped
        String html =
                templateEngine.render(TEMPLATE_RESOURCE, populatedView()).replaceAll("(?s)<style>.*?</style>", "");

        // When: each tag is read as plain text
        java.util.regex.Matcher tags = java.util.regex.Pattern.compile("<a class=\"rf-tag[^\"]*\"[^>]*>(.*?)</a>")
                .matcher(html);
        List<String> words = new ArrayList<>();
        while (tags.find()) {
            words.add(tags.group(1)
                    .replaceAll("<[^>]+>", "")
                    .replace("&#8595;", "")
                    .strip());
        }

        // Then: the words are the kinds' names, and every mark has its own small size
        assertEquals(List.of("Class cycles", "God Class", "Feature Envy"), words);
        java.util.regex.Matcher marks =
                java.util.regex.Pattern.compile("<svg class=\"rf-mark\"[^>]*>").matcher(html);
        while (marks.find()) {
            assertTrue(marks.group().matches(".*width=\"\\d+\" height=\"\\d+\".*"), marks.group());
        }
    }

    @DisplayName("A simple page with no findings shows none of the new parts")
    @Test
    void givenNoFindings_whenSimpleRendered_thenNoIndexSummaryOrMeaning() throws Exception {
        // Given
        Map<String, Object> view = populatedView();
        ((Map<String, Object>) view.get("project")).put("hasAnyDisharmony", false);

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then
        assertFalse(html.contains("IN_THIS_REPORT"), "no index");
        assertFalse(html.contains("WHAT_THINGS_MEAN"), "no What things mean");
    }

    /** Shared with mustache.dual-engine.test.cjs, which checks the same bytes on mustache.js. */
    private static final String SIMPLE_PARTS = "golden/mustache/simple-report-new-parts.html";

    /** The new parts of the simple page: premise, index and summary, then What things mean. */
    static String simpleNewParts(String html) {
        String top = html.substring(html.indexOf("<p class=\"rf-premise\">"), html.indexOf("<section "));
        String meaning = html.substring(html.indexOf("<h2 id=\"WHAT_THINGS_MEAN\""), html.indexOf("</main>"));
        return top + meaning;
    }

    @DisplayName("The simple page's new parts are the bytes the Node engine checks")
    @Test
    void givenSameView_whenSimpleRendered_thenMatchesTheNodeExpectations() throws Exception {
        // Given: the fixture view both engines render
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();

        // When
        String parts = simpleNewParts(templateEngine.render(TEMPLATE_RESOURCE, view));

        // Then
        try (java.io.InputStream in = getClass().getResourceAsStream("/" + SIMPLE_PARTS)) {
            org.junit.jupiter.api.Assertions.assertNotNull(in, "missing /" + SIMPLE_PARTS);
            assertEquals(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), parts);
        }
    }

    private static int count(java.util.regex.Pattern pattern, String text) {
        int found = 0;
        java.util.regex.Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            found++;
        }
        return found;
    }
}
