package org.hjug.refactorfirst.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.hjug.graphbuilder.metrics.DisharmonyLimits;

/**
 * The limits group of "What things mean": one row per number a finding is judged by, with its limit
 * and a longer explanation. The limits are read from {@link DisharmonyLimits}, which repeats the
 * detector's own constants, so the page cannot show a limit the tool does not use. The rows are the
 * same in every report. The explanations are this report's own plain reading of the measures.
 */
final class ReportGuide {

    private ReportGuide() {}

    /**
     * One limit.
     *
     * @param id the row's page anchor, {@code LIMIT_<section anchor>_<metric>}
     * @param number the number's plain name
     * @param finding the kind of problem the limit belongs to
     * @param normal the side of the limit that is not flagged, in words
     * @param better {@code lower}, {@code higher}, or {@code neither} for a limit that only describes the finding
     * @param measures what the number measures
     * @param flaggedWhen the value that counts towards the finding, as a sentence
     * @param why why that value
     * @param mayMean what a flag may signal
     */
    record LimitRow(
            String id,
            String number,
            String finding,
            String normal,
            String better,
            String measures,
            String flaggedWhen,
            String why,
            String mayMean) {}

    /** What a number measures, why its limit sits where it does, and what a flag may signal. */
    private record Words(String measures, String why, String mayMean) {}

    private static final Map<String, Words> WORDS = Map.ofEntries(
            Map.entry(
                    "WMC",
                    new Words(
                            "Every branch point (if, loop, case) in every method of the class, added up. A rough"
                                    + " count of the paths someone has to keep in their head.",
                            "The source names three levels for this measure: average, high and very high. A class"
                                    + " is only flagged at the top one, so an ordinary large class is left alone.",
                            "The class is doing several jobs at once. A change to one job risks breaking another,"
                                    + " and it is hard to test in pieces.")),
            Map.entry(
                    "ATFD",
                    new Words(
                            "How many times the class or method reads fields or properties that belong to other"
                                    + " classes.",
                            "Reaching into a few outside values is normal. Past a handful, the code is working on"
                                    + " data it does not own.",
                            "The behaviour lives in the wrong place. It probably belongs with the data it keeps"
                                    + " reading.")),
            Map.entry(
                    "TCC",
                    new Words(
                            "The share of method pairs in a class that use at least one field in common. 1 means"
                                    + " every method works on the same data; 0 means none do. Here lower is worse.",
                            "Below a third, most methods have nothing in common with each other. Below half,"
                                    + " fewer than half do.",
                            "Several unrelated classes are sharing one file. The groups of methods that do share"
                                    + " fields are candidates to split out.")),
            Map.entry(
                    "LOC",
                    new Words(
                            "Lines of code in the method, or in the whole class for a Brain Class.",
                            "The method limit is half of what the source counts as a high number of lines for a"
                                    + " whole class: one method should not be half a large class.",
                            "The method or class does several steps that could each be named and tested alone.")),
            Map.entry(
                    "CYCLO",
                    new Words(
                            "The number of separate paths through a method: one, plus one for every if, loop, case"
                                    + " and similar decision.",
                            "The limit is the source's high level for an average method, rounded up. It is strict"
                                    + " on its own, which is why a method must also be long, deeply nested and use"
                                    + " many variables before it is flagged.",
                            "Too many cases handled in one place. Each branch needs its own test, and they rarely"
                                    + " all have one.")),
            Map.entry(
                    "MAXNESTING",
                    new Words(
                            "How many blocks deep the code goes: an if inside a loop inside an if is three.",
                            "Each level is one more condition a reader has to remember to know when a line runs.",
                            "Tangled conditions. Returning early, or moving the inner block into its own method,"
                                    + " usually flattens it.")),
            Map.entry(
                    "NOAV",
                    new Words(
                            "How many different variables a method reads or writes: its parameters, its locals and"
                                    + " the fields it touches.",
                            "The source ties its word \"many\" to how much a person can hold in short-term memory.",
                            "The method is keeping track of too many things at once, often because it does more"
                                    + " than one job.")),
            Map.entry(
                    "LAA",
                    new Words(
                            "Of all the fields a method reads, the share that belong to its own class. Here lower"
                                    + " is worse.",
                            "Under a third means most of what the method works with belongs to someone else.",
                            "The method is in the wrong class.")),
            Map.entry(
                    "FDP",
                    new Words(
                            "How many different classes the outside data comes from.",
                            "Envy is aimed at something: when the outside data comes from only a few classes, there"
                                    + " is a clear place the method could move to.",
                            "Together with the other two numbers of Feature Envy, a method that would be at home in"
                                    + " one of those classes.")),
            Map.entry(
                    "CINT",
                    new Words(
                            "How many different methods of other classes a method calls.",
                            "A handful of outside calls is ordinary work. Past that, the method depends on a lot it"
                                    + " does not control.",
                            "A change in any of those methods can break this one.")),
            Map.entry(
                    "CDISP",
                    new Words(
                            "Whether the outside calls go to a few classes (near 0) or to many (near 1).",
                            "Half is the dividing line the source uses between two different problems: calls"
                                    + " bunched on a few classes, and calls scattered across many.",
                            "Bunched: the method is tied tightly to a few classes and may belong with them."
                                    + " Scattered: it reaches across the whole system and is touched by changes"
                                    + " anywhere.")),
            Map.entry(
                    "CM",
                    new Words(
                            "How many methods outside its own class call this method.",
                            "Past what a person can hold in mind, nobody can check every caller by hand.",
                            "Changing this method means changing, or at least re-testing, all of them.")),
            Map.entry(
                    "CC",
                    new Words(
                            "How many different classes those callers are in.",
                            "Many callers in one class is one conversation. The same callers spread over many"
                                    + " classes is many.",
                            "One change here fans out across the codebase.")),
            Map.entry(
                    "WOC",
                    new Words(
                            "Of a class's public members, the share that are real methods, not fields or plain get"
                                    + " and set. Here lower is worse.",
                            "Under a third, the class is mostly exposed data.",
                            "The logic for this data lives in other classes. Often harmless for a plain record of"
                                    + " data; worth a look when those other classes are also flagged.")),
            Map.entry(
                    "PublicAttrsAndAccessors",
                    new Words(
                            "How many public fields and plain get or set methods a class has.",
                            "A few exposed values is normal. More than that, and the class is offering its insides"
                                    + " to everyone.",
                            "Other classes are doing this class's work for it.")),
            Map.entry(
                    "BrainMethods",
                    new Words(
                            "How many of the class's methods are Brain Methods.",
                            "A Brain Class holds at least one Brain Method; its size and complexity decide whether"
                                    + " one is enough.",
                            "The class's complexity sits in a few long methods. Splitting those is the first"
                                    + " step.")));

    /** The section anchor his report uses for each kind that has limits. */
    private static String anchorOf(String disharmonyType) {
        return SimpleHtmlReport.DISHARMONY_SPECS.stream()
                .filter(spec -> spec.type().equals(disharmonyType))
                .map(SimpleHtmlReport.DisharmonySpec::anchorId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no report section for " + disharmonyType));
    }

    /** Every limit, in the order of {@link DisharmonyLimits#all()}: by kind, then by number. */
    static List<LimitRow> limitRows() {
        List<LimitRow> rows = new ArrayList<>();
        for (DisharmonyLimits.Entry entry : DisharmonyLimits.all()) {
            String type = entry.disharmonyType();
            String metric = entry.metricName();
            DisharmonyLimits.Limit limit = entry.limit();
            boolean judged = DisharmonyLimits.crossingIsBad(type, metric);
            Words words = WORDS.get(metric);
            if (words == null) {
                throw new IllegalStateException("no explanation for " + metric);
            }
            rows.add(new LimitRow(
                    "LIMIT_" + anchorOf(type) + "_" + metric,
                    DisharmonyLimits.plainName(metric),
                    type,
                    judged ? limit.normalText() : "counts when " + limit.describe(),
                    judged ? (DisharmonyLimits.higherIsBetter(metric) ? "higher" : "lower") : "neither",
                    words.measures(),
                    judged
                            ? "Flagged when it is " + limit.describe() + "."
                            : "Part of the finding when it is " + limit.describe()
                                    + "; on its own this is not a problem.",
                    words.why(),
                    words.mayMean()));
        }
        return rows;
    }

    /** The limit rows as the templates read them. */
    static List<Map<String, Object>> limitsView() {
        List<Map<String, Object>> view = new ArrayList<>();
        for (LimitRow row : limitRows()) {
            Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", row.id());
            map.put("number", row.number());
            map.put("finding", row.finding());
            map.put("normal", row.normal());
            map.put("better", row.better());
            map.put("measures", row.measures());
            map.put("flaggedWhen", row.flaggedWhen());
            map.put("why", row.why());
            map.put("mayMean", row.mayMean());
            view.add(map);
        }
        return view;
    }
}
