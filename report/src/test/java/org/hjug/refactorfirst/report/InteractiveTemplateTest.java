package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;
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

    // ---- Top of the page ----

    /** The premise: its first sentence as the slogan, the second under it. */
    static final String PREMISE = "<p class=\"rf-premise\"><span class=\"rf-slogan\">Bad code costs the most in files"
            + " that change often.</span> This report finds the bad code and ranks it by how often its file changes.</p>";

    /** The classes and packages analysed, as counters: a big number with its label under it. */
    static String counter(int number, String label) {
        return "<li><span class=\"rf-counter-number\">" + number + "</span> <span class=\"rf-counter-label\">" + label
                + "</span></li>";
    }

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
        int summaryBox = html.indexOf("<div class=\"rf-summary rf-box\">");
        int classMap = html.indexOf("<h2 id=\"CLASSMAP\"");
        assertTrue(content > 0 && premise > content, "premise, as a slogan, after the header: " + premise);
        assertTrue(indexHeading > premise && index > indexHeading, "the index heading sits above its box");
        assertTrue(
                summary > index && summaryBox > summary && summaryBox < classMap, "the summary heading above its box");
        assertTrue(
                html.contains(counter(10, "classes analysed")) && html.contains(counter(0, "packages analysed")),
                "counters");
        assertTrue(html.indexOf(counter(10, "classes analysed")) > summaryBox, "counters in the summary box");
        assertFalse(html.contains("Start here"), "no Start here heading");
    }

    @DisplayName("Each tag links to its section and carries its colour family")
    @Test
    void givenFixture_whenRendered_thenEachTagLinksToItsSectionAndCarriesItsFamilyClass() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then: cycles first, then the findings sections, each a link to a heading that exists
        Matcher tags = Pattern.compile(
                        "<a class=\"rf-tag rf-kind-([a-z-]+)\" href=\"#([A-Z_]+)\" title=\"Go to [^\"]+\">")
                .matcher(html);
        List<String> found = new java.util.ArrayList<>();
        while (tags.find()) {
            found.add(tags.group(1) + " " + tags.group(2));
            assertTrue(html.contains("id=\"" + tags.group(2) + "\""), "target exists: " + tags.group(2));
        }
        assertEquals(List.of("cycle CYCLES", "god-class GOD", "feature-envy FEATURE_ENVY"), found);
        assertTrue(html.contains("1 of 10 classes"), "class kind count");
        // where each tag goes is said on the tag, not in a line of its own
        assertTrue(html.contains("href=\"#GOD\" title=\"Go to God Classes\""), "the tag says where it goes");
        assertTrue(html.contains("href=\"#CYCLES\" title=\"Go to Class Cycles\""), "the cycle tag too");
        assertFalse(html.contains("rf-summary-line") || html.contains("Each tag links to its section"), "no line");
        assertTrue(html.contains("In the findings summary, each tag links to its section."), "a note still says it");
        assertTrue(html.contains("1 method"), "method kind count");
        // every drawn mark has its symbol in the sprite
        Matcher uses = Pattern.compile("<use href=\"#(rf-[a-z-]+)\"/>").matcher(html);
        while (uses.find()) {
            assertTrue(html.contains("<symbol id=\"" + uses.group(1) + "\""), "symbol for " + uses.group(1));
        }
        assertTrue(html.contains("<use href=\"#rf-shape-method\"/>"), "Feature Envy gets the diamond");
        assertTrue(html.contains("<use href=\"#rf-icon-eye\"/>"), "God Class gets the eye");
    }

    @DisplayName("Each map's 3D and 2D buttons sit side by side in one row")
    @Test
    void givenFixture_whenRendered_thenEachMapsTwoButtonsShareOneRow() throws Exception {
        // Given: a page with a package map too
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        Map<String, Object> packageMap = new LinkedHashMap<>();
        packageMap.put("hasEdges", true);
        view.put("packageMap", packageMap);

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: one row per map, holding its 3D button then its 2D button, with no inline block style left
        Matcher rows = Pattern.compile(
                        "<div class=\"rf-map-buttons\">\\s*<button type=\"button\"\\s+data-popup-3d data-popup=\"([^\"]+)\""
                                + "[^>]*>[^<]*</button>\\s*<button type=\"button\"\\s+data-popup-2d data-popup=\"\\1\"",
                        Pattern.DOTALL)
                .matcher(html);
        List<String> popups = new java.util.ArrayList<>();
        while (rows.find()) {
            popups.add(rows.group(1));
        }
        assertEquals(List.of("popup-classGraph", "popup-packageGraph", "popup-graph_cycle"), popups);
        assertEquals(6, count(Pattern.compile("data-popup-[23]d data-popup="), html), "six buttons in all");
        assertFalse(html.contains("<button style=\"display: block; margin: 0 auto;\""), "no stacked buttons left");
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

    @DisplayName("The index has no What to start on line")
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
            // the findings summary sits at the top, so it has none
            int expected = sections.get(i).equals("FINDINGS_SUMMARY") ? 0 : 1;
            assertEquals(
                    expected,
                    count(Pattern.compile("<p class=\"rf-back-top\">"), html.substring(start, end)),
                    sections.get(i) + " ends with " + expected + " back-to-top link");
        }
        assertEquals(sections.size() - 1, count(Pattern.compile("<p class=\"rf-back-top\">"), html));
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
        // Given: a report with no findings, through the view model the page is drawn from
        RefactorFirstReportDTO report = InteractiveTemplateFixture.reportDto();
        report.getProject().setHasAnyDisharmony(false);
        Map<String, Object> view = new ViewModelFactory().createViewModel(report);

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then: no link may point at an index that is not there
        assertFalse(html.contains("IN_THIS_REPORT"), "no index and no link to it");
        assertFalse(html.contains("FINDINGS_SUMMARY"), "no summary");
        assertFalse(html.contains("WHAT_THINGS_MEAN"), "no What things mean");
    }

    // ---- Section headings ----

    @DisplayName("Each kind's heading carries its shape and icon, and cycle headings the ring")
    @Test
    void givenFixture_whenRendered_thenEachSectionHeadingCarriesItsKindMarks() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then: God Class has the eye left of its words and the square right of them, like Brain Class
        String god = headingAt(html, "<h3 id=\"GOD\"");
        assertTrue(god.contains("rf-kind-god-class"), god);
        assertTrue(god.contains("<span class=\"rf-heading-marks\" aria-hidden=\"true\">"), god);
        assertEquals(List.of("rf-icon-eye", "rf-shape-class"), marksIn(god), god);
        // a method kind has the diamond and its icon
        String envy = headingAt(html, "<h3 id=\"FEATURE_ENVY\"");
        assertTrue(envy.contains("rf-kind-feature-envy"), envy);
        // the icon sits left of the words and the class or method sign right of them
        assertTrue(
                envy.indexOf("rf-icon-magnet") < envy.indexOf("Feature Envy")
                        && envy.indexOf("Feature Envy") < envy.indexOf("rf-shape-method"),
                envy);
        assertTrue(envy.contains("<span class=\"rf-heading-marks rf-heading-sign\" aria-hidden=\"true\">"), envy);
        assertTrue(
                envy.contains("<use href=\"#rf-shape-method\"/>") && envy.contains("<use href=\"#rf-icon-magnet\"/>"),
                envy);
        // the ring in the cycle colour where the cycle tags lead
        for (String id : List.of("CLASSEDGES", "CYCLES")) {
            String heading = headingAt(html, "<h2 id=\"" + id + "\"");
            assertTrue(heading.contains("rf-kind-cycle") && heading.contains("<use href=\"#rf-icon-ring\"/>"), heading);
        }
        // the words a reader hears are unchanged
        assertEquals("God Classes", headingWords(god));
        assertEquals("Feature Envy", headingWords(envy));
        assertEquals("Class Relationship Removal Priority", headingWords(headingAt(html, "<h2 id=\"CLASSEDGES\"")));
        assertEquals("Class Cycles", headingWords(headingAt(html, "<h2 id=\"CYCLES\"")));
    }

    @DisplayName("The package relationships heading carries the ring too")
    @Test
    void givenPackageRelationships_whenRendered_thenTheirHeadingCarriesTheRing() throws Exception {
        // Given
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        Map<String, Object> packageRelationships = new LinkedHashMap<>();
        packageRelationships.put("hasRelationships", true);
        packageRelationships.put("relationships", List.of());
        view.put("packageRelationshipsToRemove", packageRelationships);

        // When
        String heading = headingAt(templateEngine.render(TEMPLATE_RESOURCE, view), "<h2 id=\"PACKAGEEDGES\"");

        // Then
        assertTrue(heading.contains("rf-kind-cycle") && heading.contains("<use href=\"#rf-icon-ring\"/>"), heading);
        assertEquals("Package Relationship Removal Priority", headingWords(heading));
    }

    // ---- What things mean ----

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
        assertTrue(meaning > html.indexOf("id=\"CYCLES\""), "after the last findings section");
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

    static final String FLAG_1 =
            "<svg class=\"rf-flag rf-flag-1\" aria-hidden=\"true\" focusable=\"false\"><use href=\"#rf-icon-flag\"/></svg>";

    @DisplayName("Priority 1 carries its flag before the number; a one-row table's Commit Count is plain")
    @Test
    void givenFixture_whenRendered_thenPriorityOneHasItsFlagAndTheOneRowCountIsPlain() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then: the flag sits in the cell, before the number, with no text of its own
        String god = html.substring(html.indexOf("id=\"GOD\""), html.indexOf("id=\"FEATURE_ENVY\""));
        assertTrue(god.contains("<td class=\"rf-text-right\">" + FLAG_1 + "1</td>"), god);
        assertTrue(god.contains("<td class=\"rf-text-right\">7</td>"), "one row: nothing to compare");
        String envy = html.substring(html.indexOf("id=\"FEATURE_ENVY\""), html.indexOf("id=\"CYCLES\""));
        assertTrue(envy.contains(FLAG_1 + "1</td>"), "method tables too");
        String links = html.substring(html.indexOf("id=\"CLASSEDGES\""), html.indexOf("id=\"GOD\""));
        assertTrue(links.contains("<td class=\"rf-text-right\">" + FLAG_1 + "1</td>"), "relationship table too");
        String cycles = html.substring(html.indexOf("id=\"CYCLES\""), html.indexOf("id=\"WHAT_THINGS_MEAN\""));
        assertFalse(cycles.contains("rf-flag"), "the cycles table has none");
    }

    @DisplayName(
            "Named in more than one section: the count, then each class with its kinds, each linking to its section")
    @Test
    void givenFixture_whenRendered_thenNamedInMoreThanOneSectionShowsTheClassAndItsKinds() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        assertNamedInMore(html);
    }

    @DisplayName("No class under two kinds: no Named in more than one section, and no index line for it")
    @Test
    void givenNoClassUnderTwoKinds_whenRendered_thenNoNamedInMorePart() throws Exception {
        // Given
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        view.put("namedInMore", NamedInMore.view(Map.of()));

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then
        assertFalse(html.contains("NAMED_IN_MORE") || html.contains("rf-named"), "no part");
    }

    @DisplayName("More than five: the sentence under the list is the one worked out, with nothing added")
    @Test
    void givenMoreThanFiveClasses_whenRendered_thenTheSentenceUnderTheListEndsWithoutAColon() throws Exception {
        // Given
        Map<String, Object> view = InteractiveTemplateFixture.viewModel();
        view.put("namedInMore", moreThanFive());

        // When
        String html = templateEngine.render(TEMPLATE_RESOURCE, view);

        // Then
        assertMoreThanFiveSentence(html);
    }

    /** The fixture's part as if seven classes were found, five shown. */
    static Map<String, Object> moreThanFive() {
        Map<String, Object> named = new java.util.LinkedHashMap<>(InteractiveTemplateFixture.namedInMore());
        named.put("hasMore", true);
        named.put(
                "countText",
                "The five in the most sections, of 7 classes that come up under two or more kinds of problem.");
        return named;
    }

    static void assertMoreThanFiveSentence(String html) {
        int listEnd = html.indexOf("</dl>", html.indexOf("id=\"NAMED_IN_MORE\""));
        assertTrue(
                html.indexOf("<p class=\"rf-named-count\">The five in the most sections, of 7 classes that come up"
                                + " under two or more kinds of problem.</p>")
                        > listEnd,
                "under the list, nothing added");
        assertFalse(html.contains("sections:"), "no colon pointing down");
    }

    @DisplayName("A Commit Count marked red or orange has only its number wrapped in that colour")
    @Test
    void givenACountMarkedRedOrOrange_whenRendered_thenOnlyTheNumberIsWrapped() throws Exception {
        for (String[] mark : new String[][] {{"countFar", "rf-limit-far"}, {"countNear", "rf-limit-near"}}) {
            // Given: the God Class table's Commit Count cell marked, as ViewModelFactory marks it in a longer table
            Map<String, Object> view = InteractiveTemplateFixture.viewModel();
            godCountCell(view).put(mark[0], true);

            // When
            String html = templateEngine.render(TEMPLATE_RESOURCE, view);

            // Then
            String god = html.substring(html.indexOf("id=\"GOD\""), html.indexOf("id=\"FEATURE_ENVY\""));
            assertTrue(god.contains("<td class=\"rf-text-right\"><span class=\"" + mark[1] + "\">7</span></td>"), god);
        }
    }

    /** The Commit Count cell of the fixture's God Class table, in the page's view. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> godCountCell(Map<String, Object> view) {
        for (Map<String, Object> section : (List<Map<String, Object>>) view.get("disharmonies")) {
            if ("GOD".equals(section.get("anchorId"))) {
                Map<String, Object> table = (Map<String, Object>) section.get("table");
                Map<String, Object> row = ((List<Map<String, Object>>) table.get("rows")).get(0);
                return ((List<Map<String, Object>>) row.get("cells")).get(2);
            }
        }
        throw new AssertionError("no God Class section in the fixture");
    }

    /** "Named in more than one section" as both pages show it for the fixture. */
    static void assertNamedInMore(String html) {
        int summary = html.indexOf("id=\"FINDINGS_SUMMARY\"");
        int part = html.indexOf("id=\"NAMED_IN_MORE\"");
        int classMap = html.indexOf("id=\"CLASSMAP\"");
        assertTrue(summary > 0 && part > summary && (classMap < 0 || part < classMap), "inside the findings summary");
        int listEnd = html.indexOf("</dl>", part);
        String block = html.substring(part, listEnd);
        assertTrue(block.contains(">Named in more than one section</h3>"), block);
        assertFalse(block.contains("rf-named-count"), "the sentence is not between the heading and the list");
        String after = html.substring(listEnd, html.indexOf("</div>", listEnd));
        assertTrue(
                after.contains("<p class=\"rf-named-count\">1 class comes up under two or more kinds of problem.</p>"),
                "the sentence sits under the list: " + after);
        assertFalse(after.contains("most sections"), "one class: no words about the first five");
        assertTrue(block.contains("<dt><strong>OrderLedger</strong> class</dt>"), block);
        assertTrue(
                block.contains(
                        "<a class=\"rf-kind-label rf-kind-god-class\" href=\"#GOD\" title=\"Go to God Classes\">"),
                block);
        assertTrue(block.contains(" Feature Envy &#215;2</a>"), block);
        assertTrue(
                block.indexOf("href=\"#GOD\"") < block.indexOf("href=\"#FEATURE_ENVY\""), "the report's section order");
        String words = block.replaceAll("<[^>]+>", "").replace("&#215;", "x");
        assertTrue(
                words.contains("OrderLedger class God Class Feature Envy x2"),
                "reads as words without styles: " + words);
        assertTrue(html.contains("<a href=\"#NAMED_IN_MORE\">Named in more than one section</a>"), "index line");
    }

    @DisplayName("What things mean names the book, puts the key first and explains the relationship tables")
    @Test
    void givenFixture_whenRendered_thenWhatThingsMeanHasTheBookTheKeyAndTheRelationshipColumns() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        assertGlossaryKeyAndFlags(html);
    }

    /** The flag line and the Commit Count line under the tags, the same on both pages. */
    static void assertFlagAndCountLines(String tags) {
        for (int level = 1; level <= 3; level++) {
            assertTrue(tags.contains("rf-flag rf-flag-" + level), "flag " + level);
        }
        assertTrue(tags.contains("priority 1, 2 and 3"), "what the flags mark");
        assertTrue(tags.contains("<span class=\"rf-limit-far\">red</span>"), "red count");
        assertTrue(tags.contains("<span class=\"rf-limit-near\">orange</span>"), "orange count");
        assertTrue(tags.contains("two thirds of the highest count in that table"), "the red rule");
        assertTrue(tags.contains("fewer than three rows"), "short tables stay plain");
        assertTrue(tags.contains("different things"), "a red flag and a red count are different");
        assertTrue(tags.indexOf("rf-flag rf-flag-1") > tags.indexOf("</dl>"), "under the list");
        assertTrue(tags.indexOf("rf-meaning-note") > tags.indexOf("rf-limit-near"), "before the note");
    }

    /** The class and method key and the flag lines of What things mean, the same on both pages. */
    static void assertGlossaryKeyAndFlags(String html) {
        String tags = html.substring(html.indexOf("id=\"MEANING_TAGS\""), html.indexOf("id=\"MEANING_COLUMNS\""));
        // the class and method key comes first, above the list, in ordinary text colour, without the ring
        int key = tags.indexOf("<p class=\"rf-meaning-key\">");
        assertTrue(key > 0 && key < tags.indexOf("<dl class=\"rf-meaning-tags\">"), "key above the list");
        String keyLine = tags.substring(key, tags.indexOf("</p>", key));
        assertTrue(keyLine.contains("#rf-shape-class") && keyLine.contains("a class"), keyLine);
        assertTrue(keyLine.contains("#rf-shape-method") && keyLine.contains("a method"), keyLine);
        assertFalse(keyLine.contains("rf-kind-") || keyLine.contains("a cycle"), keyLine);
        // the links sentence is a small note under the list
        int note = tags.indexOf(
                "<p class=\"rf-meaning-note\">In the findings summary, each tag links to its section.</p>");
        assertTrue(note > tags.indexOf("</dl>"), "note under the list");
        // the relationship tables' numbers
        String columns = html.substring(html.indexOf("id=\"MEANING_COLUMNS\""), html.indexOf("id=\"MEANING_LIMITS\""));
        for (String column : List.of("In Class Cycles", "In Package Cycles", "Relationship Strength")) {
            assertTrue(columns.contains(">" + column + "</t"), column);
        }
        assertTrue(columns.contains("cutting it breaks more"), "higher In Cycles breaks more");
        assertTrue(columns.contains("the price of the cut"), "strength is the price");
        assertTrue(columns.contains("neither good nor bad"), "strength alone is neither");
        assertTrue(columns.contains("in the most cycles first"), "most cycles first");
        assertTrue(columns.contains("the weakest link first"), "then the weakest link");
        assertTrue(columns.contains("There is no normal number of cycles: the aim is none."), "no normal number");
        // each limit row's Finding carries its kind's shape and icon before the name, as a label
        String godRow = html.substring(html.indexOf("<td><span class=\"rf-kind-label rf-kind-god-class\">"));
        godRow = godRow.substring(0, godRow.indexOf("</td>"));
        assertEquals(List.of("rf-shape-class", "rf-icon-eye"), marksIn(godRow), godRow);
        assertTrue(godRow.endsWith("</svg> God Class</span>"), godRow);
        String envyRow = html.substring(html.indexOf("id=\"LIMIT_FEATURE_ENVY_"));
        envyRow = envyRow.substring(0, envyRow.indexOf("</tr>"));
        assertTrue(
                envyRow.indexOf("#rf-shape-method") < envyRow.indexOf("#rf-icon-magnet")
                        && envyRow.indexOf("#rf-icon-magnet") < envyRow.indexOf(" Feature Envy</span>"),
                envyRow);
        // the book, named as the README names it
        String limits = html.substring(html.indexOf("id=\"MEANING_LIMITS\""));
        assertTrue(
                limits.contains("<a href=\"https://link.springer.com/book/10.1007/3-540-39538-5\">"
                        + "<cite>Object Oriented Metrics in Practice</cite></a> by Michele Lanza and Radu Marinescu"),
                "the book");
    }

    @DisplayName("The tags group says what the flags and the red and orange counts mean, and has no Hotspot")
    @Test
    void givenFixture_whenRendered_thenTagsGroupExplainsFlagsAndCountsAndHasNoHotspot() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        String tags = html.substring(html.indexOf("id=\"MEANING_TAGS\""), html.indexOf("id=\"MEANING_COLUMNS\""));
        assertFalse(tags.contains("Hotspot"), tags);
        assertFlagAndCountLines(tags);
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
        assertTrue(tags.contains("a class") && tags.contains("a method"), "the key");
        assertEquals(1, tags.split(" a method</span>", -1).length - 1, "the key appears once");
    }

    @DisplayName("God Class draws its square and the eye everywhere, and no triangle is left")
    @Test
    void givenFixture_whenRendered_thenGodClassDrawsItsSquareAndTheEyeAndNoTriangle() throws Exception {
        // Given / When
        String html = templateEngine.render(TEMPLATE_RESOURCE, InteractiveTemplateFixture.viewModel());

        // Then
        assertGodClassMarks(html);
    }

    /**
     * God Class on either page: the square of a kind found in classes, then the eye, wherever the kind
     * is drawn as a tag or a label; the eye is an outline like the brain and the data store; and the
     * sprite holds no triangle.
     */
    static void assertGodClassMarks(String html) {
        List<String> squareThenEye = List.of("rf-shape-class", "rf-icon-eye");
        // the tag in the findings summary
        assertEquals(
                squareThenEye, marksIn(segment(html, "<a class=\"rf-tag rf-kind-god-class\"", "</a>")), "summary tag");
        // the label in Named in more than one section
        assertEquals(
                squareThenEye,
                marksIn(segment(html, "<a class=\"rf-kind-label rf-kind-god-class\"", "</a>")),
                "named in more");
        // the row in The tags
        String tagsRow = segment(html, "<dt><span class=\"rf-tag rf-kind-god-class\">", "</dt>");
        assertEquals(squareThenEye, marksIn(tagsRow), tagsRow);
        assertTrue(tagsRow.endsWith("</svg> God Class</span></dt>"), tagsRow);
        // every God Class row of the limits table
        Matcher rows = Pattern.compile("<span class=\"rf-kind-label rf-kind-god-class\">(.*?)</span>")
                .matcher(html);
        int rowCount = 0;
        while (rows.find()) {
            rowCount++;
            assertEquals(squareThenEye, marksIn(rows.group(1)), rows.group());
        }
        assertEquals(3, rowCount, "the three God Class limits");
        // the eye: one symbol, drawn as an outline in the line style of the brain and the data store
        String eye = segment(html, "<symbol id=\"rf-icon-eye\"", "</symbol>");
        assertTrue(eye.contains("fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\""), eye);
        assertFalse(eye.contains("fill=\"currentColor\""), eye);
        // no triangle left: neither the old symbol nor its path
        String sprite = segment(html, "<svg class=\"rf-sprite\"", "</svg>");
        assertFalse(sprite.contains("rf-icon-god"), sprite);
        assertFalse(sprite.contains("M12 3 L22 21 H2 Z"), sprite);
        assertFalse(html.contains("#rf-icon-god\""), "no mark draws the old symbol");
    }

    /** The marks a piece of the page draws, in order, as their symbol ids. */
    static List<String> marksIn(String piece) {
        List<String> marks = new java.util.ArrayList<>();
        Matcher uses = Pattern.compile("<use href=\"#(rf-[a-z-]+)\"/>").matcher(piece);
        while (uses.find()) {
            marks.add(uses.group(1));
        }
        return marks;
    }

    /** From the first {@code start} to the next {@code end}, both included. */
    static String segment(String html, String start, String end) {
        int from = html.indexOf(start);
        if (from < 0) {
            throw new AssertionError("not on the page: " + start);
        }
        return html.substring(from, html.indexOf(end, from) + end.length());
    }

    /** One heading, from its opening tag to its closing tag. */
    static String headingAt(String html, String start) {
        int from = html.indexOf(start);
        if (from < 0) {
            throw new AssertionError("no heading " + start);
        }
        return html.substring(from, html.indexOf("</h", from) + 5);
    }

    /** A heading's words, as a reader hears them: tags and hidden marks dropped. */
    static String headingWords(String heading) {
        return heading.replaceAll("(?s)<span class=\"rf-heading-marks[^\"]*\" aria-hidden=\"true\">.*?</span>", "")
                .replaceAll("<[^>]+>", "")
                .strip();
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
