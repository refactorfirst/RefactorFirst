package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T4.1: the interactive template renders the page-repo report skeleton — single
 * {@code <h1>}, skip link, {@code main#app}, one section per disharmony carrying a
 * {@code <canvas id="chart_…">} with {@code role="img"} and an aria-label, graph button
 * rows (2D/3D), popup container, footer — and carries zero Google Charts references
 * anywhere in the output (the feature-8 regression gate, kept forever).
 */
class InteractiveTemplateTest {

    private final TemplateEngine templateEngine = new TemplateEngine();

    private static final String TEMPLATE_RESOURCE = "templates/refactor-first-report.mustache";
    private static final Pattern GOOGLE_CHARTS = Pattern.compile("gstatic\\.com|google\\.charts");
    private static final Pattern H1_TAG = Pattern.compile("<h1\\b");

    @DisplayName("Interactive template renders the page-repo report skeleton")
    @Test
    void rendersInteractiveSkeleton() throws Exception {
        // Given: the fixture view model
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();

        // When: the bundled template is rendered
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the skeleton carries the page-repo landmarks
        assertEquals(1, count(H1_TAG, html), "exactly one h1: " + html);
        assertTrue(html.contains("<main id=\"app\""), html);
        assertTrue(html.contains("rf-skip-link"), "skip link present");
        assertTrue(html.contains("<canvas id=\"chart_GOD\""), "chart canvas present: " + html);
        assertTrue(
                html.contains("role=\"img\"") && html.contains("aria-label=\"Bubble chart ranking God Classes"),
                "canvas carries role=img + aria-label: " + html);
        assertTrue(html.contains("data-popup-3d"), "graph button rows carry 3D buttons");
        assertTrue(html.contains("data-popup-2d"), "graph button rows carry 2D buttons");
        assertTrue(html.contains("data-popup-close"), "popup close controls present");
        assertTrue(html.contains("<footer>"), "footer present");
        assertTrue(html.contains("Last Published: 9/8/26, 7:34 PM"), "footer timestamp present");
    }

    @DisplayName("Interactive template embeds the rf-data JSON block")
    @Test
    void embedsRfDataBlock() throws Exception {
        // Given: the fixture view model carrying an rf-data payload
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();

        // When: the bundled template is rendered
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: the rf-data block embeds the payload for the page scripts
        assertTrue(html.contains("<script type=\"application/json\" id=\"rf-data\">"), html);
        assertTrue(html.contains("\"graphs\":{\"classGraph\":\"digraph {}\"}"), html);
    }

    @DisplayName("Interactive output contains zero Google Charts references")
    @Test
    void containsZeroGoogleChartsReferences() throws Exception {
        // Given: the fixture view model
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();

        // When: the bundled template is rendered
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: no gstatic.com / google.charts reference survives (feature-8 gate)
        Matcher matcher = GOOGLE_CHARTS.matcher(html);
        StringBuilder found = new StringBuilder();
        while (matcher.find()) {
            found.append(matcher.group()).append("; ");
        }
        assertEquals("", found.toString(), "Google Charts references must be gone");
        assertFalse(html.contains("loader.js"), "the Google Charts loader must be gone");
    }

    @DisplayName("Package class relationships render on separate lines and retain hyperlinks")
    @Test
    void rendersPackageClassRelationshipsOnSeparateLinesWithHyperlinks() throws Exception {
        // Given: a package relationship with four class relationships to break it
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        List<Map<String, Object>> classRelationships = List.of(
                classRelationship("CycleRemovalComputer", "DirectedFeedbackVertexSetResult", 2),
                classRelationship("CycleRemovalComputer", "DirectedFeedbackVertexSetSolver", 2),
                classRelationship("CycleRemovalComputer", "EnhancedParameterComputer", 2),
                classRelationship("CycleRemovalComputer", "EnhancedParameterComputer$EnhancedParameters", 4));
        Map<String, Object> packageRelationship = new LinkedHashMap<>();
        packageRelationship.put("sourcePackage", "com.example.source");
        packageRelationship.put("targetPackage", "com.example.target");
        packageRelationship.put("sourceMarked", false);
        packageRelationship.put("targetMarked", false);
        packageRelationship.put("weight", 10);
        packageRelationship.put("priority", 1);
        packageRelationship.put("cycleCount", 1);
        packageRelationship.put("effortRank", 1);
        packageRelationship.put("classRelationshipsToBreakPackage", classRelationships);

        Map<String, Object> packageRelationshipsToRemove = new LinkedHashMap<>();
        packageRelationshipsToRemove.put("cycleCount", 1);
        packageRelationshipsToRemove.put("relationshipsToRemoveCount", 1);
        packageRelationshipsToRemove.put("hasRelationships", true);
        packageRelationshipsToRemove.put("relationships", List.of(packageRelationship));
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove);

        // When: the interactive report and its styles render
        String html = templateEngine.renderWithAssets(TEMPLATE_RESOURCE, view);

        // Then: each relationship has its own block and its source/target links survive
        assertTrue(
                Pattern.compile("\\.rf-break-relationship\\s*\\{\\s*display:\\s*block;")
                        .matcher(html)
                        .find(),
                "relationships are block-level");
        assertEquals(4, count(Pattern.compile("<span class=\"rf-break-relationship\">"), html));
        assertEquals(
                4,
                count(
                        Pattern.compile(
                                "<a href=\"https://github.com/test/test/blob/src/main/java/com/example/CycleRemovalComputer\\.java\""),
                        html));
        assertTrue(
                html.contains(
                        "href=\"https://github.com/test/test/blob/src/main/java/com/example/EnhancedParameterComputer%24EnhancedParameters.java\""),
                html);
        assertTrue(html.contains("EnhancedParameterComputer$EnhancedParameters"), html);
    }

    // ---- Top of the page (story AC 1, 2, 3, 7, 11, 17, 18) ----

    private static final String PREMISE = "Bad code costs the most in files that change often. This report finds the"
            + " bad code and ranks it by how often its file changes.";

    @DisplayName("Premise line, index and summary sit between the header and the Class Map")
    @Test
    void givenFixture_whenInteractiveRendered_thenPremiseLineIndexAndSummarySitBetweenTheHeaderAndTheClassMap()
            throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        int content = html.indexOf("<div id=\"report-content\"");
        int premise = html.indexOf(PREMISE);
        int index = html.indexOf("<nav class=\"rf-index\" aria-label=\"In this report\">");
        int indexHeading = html.indexOf("<h2 id=\"IN_THIS_REPORT\"");
        int summary = html.indexOf("<h2 id=\"FINDINGS_SUMMARY\"");
        int classMap = html.indexOf("<h2 id=\"CLASSMAP\"");
        assertTrue(content > 0 && premise > content, "premise after the header: " + premise);
        assertTrue(index > premise && indexHeading > index, "index under the premise");
        assertTrue(summary > indexHeading && summary < classMap, "summary after the index, before the Class Map");
        assertTrue(html.contains("10 classes analysed &#183; 0 packages"), "classes and packages counted");
        assertFalse(html.contains("Start here"), "no Start here heading");
    }

    @DisplayName("Each tag links to its section and carries its colour family")
    @Test
    void givenFixture_whenRendered_thenEachTagLinksToItsSectionAndCarriesItsFamilyClass() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then: cycles first, then his sections, each a link to a heading that exists
        Matcher tags = Pattern.compile("<a class=\"rf-tag rf-kind-([a-z-]+)\" href=\"#([A-Z_]+)\">")
                .matcher(html);
        List<String> found = new java.util.ArrayList<>();
        while (tags.find()) {
            found.add(tags.group(1) + " " + tags.group(2));
            assertTrue(html.contains("id=\"" + tags.group(2) + "\""), "target exists: " + tags.group(2));
        }
        assertEquals(List.of("cycle CYCLES", "god-class GOD", "feature-envy FEATURE_ENVY"), found);
        assertTrue(html.contains("1 of 10 classes"), "class kind count");
        assertTrue(html.contains("1 method"), "method kind count");
        // every drawn mark has its symbol in the sprite
        Matcher uses = Pattern.compile("<use href=\"#(rf-[a-z-]+)\"/>").matcher(html);
        while (uses.find()) {
            assertTrue(html.contains("<symbol id=\"" + uses.group(1) + "\""), "symbol for " + uses.group(1));
        }
        assertTrue(html.contains("<use href=\"#rf-shape-method\"/>"), "Feature Envy gets the diamond");
        assertTrue(html.contains("<use href=\"#rf-icon-god\"/>"), "God Class gets its triangle");
    }

    @DisplayName("Without a package map the index has no package map line")
    @Test
    void givenFixtureWithoutPackageMap_whenRendered_thenIndexHasNoPackageMapLine() throws Exception {
        // Given: the fixture's package map has no edges
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // When
        String index = indexOf(html);

        // Then
        assertFalse(index.contains("#PACKAGEMAP"), index);
        assertTrue(index.contains("<a href=\"#CLASSMAP\">Class map</a> 2D and 3D"), index);
        assertTrue(index.contains("<a href=\"#FEATURE_ENVY\">Feature Envy</a>"), index);
    }

    @DisplayName("With a package map the index lists it")
    @Test
    void givenFixtureWithPackageMap_whenRendered_thenIndexHasPackageMapLine() throws Exception {
        // Given
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        Map<String, Object> packageMap = new LinkedHashMap<>();
        packageMap.put("hasEdges", true);
        view.put("packageMap", packageMap);

        // When
        String index = indexOf(templateEngine.render(TEMPLATE_RESOURCE, view));

        // Then
        assertTrue(index.contains("<a href=\"#PACKAGEMAP\">Package map</a> 2D and 3D"), index);
    }

    @DisplayName("The index has no What to start on line in stop A")
    @Test
    void givenFixture_whenRendered_thenIndexHasNoWhatToStartOnLine() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        assertFalse(html.contains("What to start on"), "no What to start on yet");
        assertFalse(html.contains("WHAT_TO_START_ON"), "no What to start on anchor yet");
    }

    @DisplayName("Every section ends with a link back to the top")
    @Test
    void givenFixture_whenRendered_thenEverySectionEndsWithBackToTop() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then: between each section's heading and the next one there is exactly one back-to-top link
        List<String> sections = new java.util.ArrayList<>(
                List.of("FINDINGS_SUMMARY", "CLASSMAP", "CLASSEDGES", "GOD", "FEATURE_ENVY", "CYCLES"));
        if (html.contains("id=\"WHAT_THINGS_MEAN\"")) {
            sections.add("WHAT_THINGS_MEAN");
        }
        for (int i = 0; i < sections.size(); i++) {
            int start = html.indexOf("id=\"" + sections.get(i) + "\"");
            int end = i + 1 < sections.size()
                    ? html.indexOf("id=\"" + sections.get(i + 1) + "\"")
                    : html.indexOf("<footer>");
            assertTrue(start > 0 && end > start, sections.get(i) + " is in order");
            assertEquals(
                    1,
                    count(Pattern.compile("<p class=\"rf-back-top\">"), html.substring(start, end)),
                    sections.get(i) + " ends with one back-to-top link");
        }
        assertEquals(sections.size(), count(Pattern.compile("<p class=\"rf-back-top\">"), html));
    }

    @DisplayName("Every back-to-top link points at the index")
    @Test
    void givenFixture_whenRendered_thenEveryBackToTopLinkPointsAtTheIndex() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        Matcher links = Pattern.compile("<p class=\"rf-back-top\">(.*?)</p>").matcher(html);
        int seen = 0;
        while (links.find()) {
            seen++;
            assertEquals("<a href=\"#IN_THIS_REPORT\">&#8593; Back to top</a>", links.group(1));
        }
        assertTrue(seen > 0, "there are back-to-top links");
        assertEquals(1, count(Pattern.compile("id=\"IN_THIS_REPORT\""), html), "one index target");
    }

    @DisplayName("A report with no findings shows none of the new parts")
    @Test
    void givenNoFindings_whenRendered_thenNoIndexSummaryOrBackToTop() throws Exception {
        // Given
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        ((Map<String, Object>) view.get("project")).put("hasAnyDisharmony", false);

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: no link may point at an index that is not there
        assertFalse(html.contains("IN_THIS_REPORT"), "no index and no link to it");
        assertFalse(html.contains("FINDINGS_SUMMARY"), "no summary");
        assertFalse(html.contains("WHAT_THINGS_MEAN"), "no What things mean");
    }

    // ---- What things mean (story AC 11, 12, 13, 17) ----

    @DisplayName("What things mean has the tags, the columns, the limits and one fold-open part")
    @Test
    void givenFixture_whenRendered_thenWhatThingsMeanHasTagsColumnsLimitsAndOneDetails() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then: at the bottom, before the footer, in its three groups
        int meaning = html.indexOf("<h2 id=\"WHAT_THINGS_MEAN\"");
        int tags = html.indexOf("<h3 id=\"MEANING_TAGS\"");
        int columns = html.indexOf("<h3 id=\"MEANING_COLUMNS\"");
        int limits = html.indexOf("<h3 id=\"MEANING_LIMITS\"");
        assertTrue(meaning > html.indexOf("id=\"CYCLES\""), "after the last of his sections");
        assertTrue(tags > meaning && columns > tags && limits > columns, "three groups in order");
        assertTrue(html.indexOf("<footer>") > limits, "before the footer");
        String tail = html.substring(columns);
        for (String column : List.of(
                "Priority", "Change Proneness Rank", "Effort Rank", "Commit Count", "Most Recent Commit Date")) {
            assertTrue(tail.contains("<th scope=\"row\">" + column + "</th>"), column);
        }
        assertTrue(tail.contains("They are not an industry standard"), "the limits are the tool's, not a standard");
        assertEquals(1, count(Pattern.compile("<details"), html), "one fold-open part");
        assertTrue(html.contains("<summary>More about each number</summary>"), html);
        String index = indexOf(html);
        assertTrue(index.contains("<a href=\"#WHAT_THINGS_MEAN\">What things mean</a>"), index);
        assertTrue(index.contains("<a href=\"#MEANING_TAGS\">The tags</a>"), index);
        assertTrue(index.contains("<a href=\"#MEANING_COLUMNS\">The columns in the tables</a>"), index);
        assertTrue(index.contains("<a href=\"#MEANING_LIMITS\">The limits</a>"), index);
    }

    @DisplayName("Every limit row carries its own id, and the fold-open part explains every row")
    @Test
    void givenFixture_whenRendered_thenEveryLimitRowHasItsId() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        String details = html.substring(html.indexOf("<details"), html.indexOf("</details>"));
        for (ReportGuide.LimitRow row : ReportGuide.limitRows()) {
            assertEquals(1, count(Pattern.compile("id=\"" + row.id() + "\""), html), row.id());
            assertTrue(details.contains(escaped(row.why())), "explained: " + row.id());
        }
        assertEquals(25, count(Pattern.compile("<th scope=\"row\" id=\"LIMIT_"), html));
    }

    @DisplayName("Stop A's tags group has no Hotspot and no red or orange line")
    @Test
    void givenFixture_whenRendered_thenTagsGroupHasNoHotspotAndNoRedOrangeLine() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        String tags = html.substring(html.indexOf("id=\"MEANING_TAGS\""), html.indexOf("id=\"MEANING_COLUMNS\""));
        assertFalse(tags.contains("Hotspot"), tags);
        assertFalse(tags.toLowerCase(java.util.Locale.ROOT).contains("red"), tags);
        assertFalse(tags.toLowerCase(java.util.Locale.ROOT).contains("orange"), tags);
        for (String name : List.of(
                "Cycle",
                "God Class",
                "Data Class",
                "Brain Class",
                "Brain Method",
                "Feature Envy",
                "Intensive Coupling",
                "Dispersed Coupling",
                "Shotgun Surgery",
                "Other kinds")) {
            assertTrue(tags.contains(" " + name + "</span>"), name);
        }
        assertTrue(tags.contains("a class") && tags.contains("a method") && tags.contains("a cycle"), "the key");
        assertEquals(1, tags.split(" a method</span>", -1).length - 1, "the key appears once");
    }

    /** Text as both engines escape it. */
    private static String escaped(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String indexOf(String html) {
        int start = html.indexOf("<nav class=\"rf-index\"");
        return html.substring(start, html.indexOf("</nav>", start));
    }

    private Map<String, Object> classRelationship(String source, String target, int weight) {
        Map<String, Object> relationship = new LinkedHashMap<>();
        relationship.put("sourceClassPath", "src/main/java/com/example/" + source + ".java");
        relationship.put("targetClassPath", "src/main/java/com/example/" + target + ".java");
        relationship.put(
                "sourceClassUrl", "https://github.com/test/test/blob/src/main/java/com/example/" + source + ".java");
        relationship.put(
                "targetClassUrl",
                "https://github.com/test/test/blob/src/main/java/com/example/" + target.replace("$", "%24") + ".java");
        relationship.put("simpleSourceClassName", source);
        relationship.put("simpleTargetClassName", target);
        relationship.put("weight", weight);
        relationship.put("sourceMarked", false);
        relationship.put("targetMarked", false);
        return relationship;
    }

    private int count(Pattern pattern, String html) {
        int count = 0;
        Matcher matcher = pattern.matcher(html);
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
