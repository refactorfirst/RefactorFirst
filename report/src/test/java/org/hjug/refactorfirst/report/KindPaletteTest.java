package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The colours of the kinds of problem: each token is in the light block and in both dark blocks, with its agreed
 * value. Contrast is checked by {@code kind-palette.test.cjs}.
 */
class KindPaletteTest {

    private static final String PALETTE_CSS = "assets/rf-palette.css";
    private static final String LIGHT_SELECTOR = ":root";
    private static final String DARK_RADIO_SELECTOR = ":root:has(#rf-theme-dark:checked)";
    private static final String DARK_SYSTEM_SELECTOR = ":root:has(#rf-theme-system:checked)";

    /** Token, light value, dark value. Later changes add their rows here. */
    static final List<List<String>> KIND_TOKENS = List.of(
            List.of("--kind-cycle", "#c2188f", "#e94dba"),
            List.of("--kind-god-class", "#a67c00", "#d4a017"),
            List.of("--kind-brain-class", "#6a3fa0", "#a17ecc"),
            List.of("--kind-brain-method", "#8761c0", "#baa4db"),
            List.of("--kind-feature-envy", "#12805c", "#169f72"),
            List.of("--kind-coupling", "#7a4a1e", "#c2a184"),
            List.of("--kind-other-smell", "#5c7355", "#93a98b"),
            // The slogan is text, not a mark: kind-palette.test.cjs holds it to 4.5:1.
            List.of("--slogan-color", "#1f5273", "#8ed0fa"),
            // Commit Count in red and orange: text, held to 4.5:1 by kind-palette.test.cjs.
            List.of("--limit-far", "#c62828", "#e06767"),
            List.of("--limit-near", "#b45309", "#f0b95a"),
            // The flags on priority 1, 2 and 3: fills, and the dark outline that carries them on a light page.
            List.of("--flag-1", "#e53935", "#e53935"),
            List.of("--flag-2", "#fb8c00", "#fb8c00"),
            List.of("--flag-3", "#fdd835", "#fdd835"),
            List.of("--flag-outline", "#1f2d3d", "#e6edf3"));

    private static Map<String, String> rules;

    @BeforeAll
    static void loadCss() throws Exception {
        try (var in = KindPaletteTest.class.getClassLoader().getResourceAsStream(PALETTE_CSS)) {
            String css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            rules = PaletteParityTest.parseRules(css.replaceAll("/\\*[\\s\\S]*?\\*/", ""));
        }
    }

    @DisplayName("Each kind token has its light value and the same dark value in both dark blocks")
    @Test
    void givenPalette_whenRead_thenEachKindTokenHasLightAndDarkValue() {
        // Given: the three palette blocks
        Map<String, String> light = PaletteParityTest.cssVarsOf(rules.get(LIGHT_SELECTOR));
        Map<String, String> darkRadio = PaletteParityTest.cssVarsOf(rules.get(DARK_RADIO_SELECTOR));
        Map<String, String> darkSystem = PaletteParityTest.cssVarsOf(rules.get(DARK_SYSTEM_SELECTOR));

        // When / Then: every kind token carries its agreed value in each block
        for (List<String> token : KIND_TOKENS) {
            String name = token.get(0);
            assertTrue(light.containsKey(name), name + " missing from the light block");
            assertEquals(token.get(1), light.get(name), name + " light value");
            assertEquals(token.get(2), darkRadio.get(name), name + " in the dark radio block");
            assertEquals(token.get(2), darkSystem.get(name), name + " in the system dark block");
        }
    }
}
