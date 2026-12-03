package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The viewer ({@code viewer/index.html}) draws the full-page template straight from
 * {@code refactor-first.json}. The JSON leaves out what only the page's view model adds (the index,
 * the findings summary, "What things mean", the kind marks), so a page drawn from it must leave those
 * parts out cleanly: nothing half built, and no link to a place that is not on the page. The Node
 * twin is in {@code mustache.dual-engine.test.cjs}.
 */
class JsonDrawnPageTest {

    private static final String TEMPLATE_RESOURCE = "templates/refactor-first-report.mustache";

    @DisplayName("A page drawn from refactor-first.json leaves the page-only parts out cleanly")
    @Test
    void givenRefactorFirstJson_whenTemplateDrawnFromIt_thenPageOnlyPartsAreAbsentAndNoLinkDangles() throws Exception {
        // Given: JUnit's analysis, read as the report DTO and written out the way refactor-first.json is
        ObjectMapper mapper = new ObjectMapper();
        RefactorFirstReportDTO dto;
        try (InputStream in = getClass().getResourceAsStream("/samples/junit4-analysis.json")) {
            assertNotNull(in, "the JUnit sample must be on the classpath");
            dto = mapper.readValue(in, RefactorFirstReportDTO.class);
        }
        Map<String, Object> json = mapper.readValue(mapper.writeValueAsString(dto), new TypeReference<>() {});

        // When: the template is drawn from the JSON alone, as the viewer does
        String html = new TemplateEngine().render(TEMPLATE_RESOURCE, json);

        // Then: the findings sections are drawn, and none of the page-only parts
        assertTrue(html.contains("<h3 id=\"GOD\""), "the findings sections must still be drawn");
        for (String id :
                List.of("IN_THIS_REPORT", "FINDINGS_SUMMARY", "WHAT_THINGS_MEAN", "MEANING_LIMITS", "NAMED_IN_MORE")) {
            assertFalse(html.contains("id=\"" + id + "\""), id);
        }
        for (String part : List.of(
                "rf-premise",
                "rf-box-heading",
                "rf-counter",
                "rf-kinds",
                "rf-tag",
                "rf-sprite",
                "rf-heading-marks",
                "rf-back-top",
                "rf-kind-",
                "rf-meaning",
                "rf-flag",
                "rf-limit-",
                "rf-named")) {
            assertFalse(html.contains(part), part);
        }
        // and every link inside the page has its target
        List<String> dangling = new ArrayList<>(inPageLinks(html));
        dangling.removeAll(ids(html));
        assertTrue(dangling.isEmpty(), "links with no target: " + dangling);
    }

    private static Set<String> inPageLinks(String html) {
        return matches(Pattern.compile("href=\"#([^\"]+)\""), html);
    }

    private static Set<String> ids(String html) {
        return matches(Pattern.compile("\\sid=\"([^\"]+)\""), html);
    }

    private static Set<String> matches(Pattern pattern, String html) {
        Set<String> found = new HashSet<>();
        Matcher matcher = pattern.matcher(html);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }
}
