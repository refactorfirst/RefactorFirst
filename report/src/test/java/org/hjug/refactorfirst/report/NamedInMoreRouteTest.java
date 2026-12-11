package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * "Named in more than one section" needs each finding's full class name, which only the report builder
 * holds while a report is built. It goes from the builder straight onto the page, never into the
 * page's rf-data block (or refactor-first.json, pinned by {@code JsonGeneratorTest}).
 */
class NamedInMoreRouteTest {

    @DisplayName("The full page takes the part from the report builder, and rf-data does not carry it")
    @Test
    void givenABuilderWithFindings_whenThePageIsRendered_thenThePartIsOnThePageAndNotInRfData() throws Exception {
        // Given: the builder's findings for the fixture report
        ReportModelBuilder builder = new ReportModelBuilder();
        builder.rankedDisharmoniesByAnchor = InteractiveTemplateFixture.rankedByAnchor();

        // When
        String html = new HtmlReport().renderInteractiveReport(InteractiveTemplateFixture.reportDto(), builder);

        // Then
        assertTrue(html.contains("id=\"NAMED_IN_MORE\""), "on the page");
        String rfData = html.substring(html.indexOf("<script type=\"application/json\" id=\"rf-data\">"));
        rfData = rfData.substring(0, rfData.indexOf("</script>"));
        assertFalse(rfData.contains("namedInMore") || rfData.contains("NAMED_IN_MORE"), "not in rf-data");
        assertFalse(rfData.contains("com.example.shop.OrderLedger"), "the full class name is not in rf-data");
    }

    @DisplayName("Without a report builder the page leaves the part out")
    @Test
    void givenNoBuilder_whenThePageIsRendered_thenThereIsNoPart() throws Exception {
        // When
        String html = new HtmlReport().renderInteractiveReport(InteractiveTemplateFixture.reportDto(), null);

        // Then
        assertFalse(html.contains("NAMED_IN_MORE"), "no part, no index line");
    }
}
