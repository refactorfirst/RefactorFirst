package org.hjug.refactorfirst.report;

import java.util.Map;

/**
 * How a kind of problem is drawn on the page: its colour family (a {@code --kind-*} token in
 * {@code rf-palette.css}), its shape (a square for a kind found in classes, a diamond for one found
 * in methods) and its icon (a symbol in the page's icon sprite). Templates print only these names.
 *
 * @param family the colour family, the part after {@code --kind-}
 * @param shape {@code class}, {@code method}, or empty for a kind with an icon of its own shape
 * @param icon the icon name after {@code rf-icon-}, or empty for a kind with no icon yet
 */
record KindStyle(String family, String shape, String icon) {

    private static final String OTHER_SMELL = "other-smell";

    /** Family and icon by section anchor. Anchors not listed are other smells with no icon. */
    private static final Map<String, String[]> BY_ANCHOR = Map.ofEntries(
            Map.entry("CYCLES", new String[] {"cycle", "ring"}),
            Map.entry("PACKAGEEDGES", new String[] {"cycle", "ring"}),
            Map.entry("GOD", new String[] {"god-class", "god"}),
            Map.entry("DATA_CLASS", new String[] {OTHER_SMELL, "data"}),
            Map.entry("BRAIN_CLASS", new String[] {"brain-class", "brain"}),
            Map.entry("BRAIN_METHOD", new String[] {"brain-method", "brain"}),
            Map.entry("FEATURE_ENVY", new String[] {"feature-envy", "magnet"}),
            Map.entry("INTENSIVE_COUPLING", new String[] {"coupling", "links-tight"}),
            Map.entry("DISPERSED_COUPLING", new String[] {"coupling", "links-apart"}),
            Map.entry("SHOTGUN_SURGERY", new String[] {"coupling", "shotgun"}));

    /**
     * The style of a kind.
     *
     * @param anchorId the section anchor the report uses for the kind, for example {@code GOD}
     * @param methodLevel whether the kind is found in methods
     */
    static KindStyle of(String anchorId, boolean methodLevel) {
        String[] familyAndIcon = BY_ANCHOR.getOrDefault(anchorId, new String[] {OTHER_SMELL, ""});
        boolean ownShape = "GOD".equals(anchorId) || "CYCLES".equals(anchorId) || "PACKAGEEDGES".equals(anchorId);
        String shape = ownShape ? "" : methodLevel ? "method" : "class";
        return new KindStyle(familyAndIcon[0], shape, familyAndIcon[1]);
    }

    boolean hasShape() {
        return !shape.isEmpty();
    }

    boolean hasIcon() {
        return !icon.isEmpty();
    }
}
