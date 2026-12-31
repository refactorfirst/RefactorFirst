package org.refactorfirst.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.refactorfirst.graphbuilder.metrics.DisharmonyLimits;
import org.refactorfirst.graphbuilder.metrics.DisharmonyTypes;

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
     *     and has no better side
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

    private static final String WMC_MEASURES = "Each method counts 1, then 1 more for each branch point (if, loop,"
            + " case) in it, added up over every method of the class. A rough count of the paths someone has to"
            + " keep in their head.";
    private static final String TCC_MEASURES = "The share of method pairs in a class that use at least one field in"
            + " common. 1 means every method works on the same data; 0 means none do. Here lower is worse.";
    private static final String NESTING_MEASURES =
            "How many blocks deep the code goes: an if inside a loop inside an if is three.";
    private static final String CINT_MEASURES = "How many different methods of other classes a method calls.";
    private static final String CDISP_MEASURES =
            "Whether the outside calls go to a few classes (near 0) or to many (near 1).";
    private static final String NESTING_WHY_FOR_COUPLING = "Over 1 asks only that the method has some nesting: its"
            + " calls sit inside decisions or loops. Without that, a run of calls is usually a simple hand-off.";

    /**
     * Numbers that only describe a finding, yet still read better when lower: fewer Brain Methods is better,
     * though the count does not make a Brain Class on its own.
     */
    private static final Set<String> DESCRIBES_BUT_LOWER_IS_BETTER =
            Set.of(DisharmonyTypes.BRAIN_CLASS + "/BrainMethods");

    /**
     * The words for each row, keyed by kind and number. A number used by more than one kind (complexity, lines,
     * cohesion, nesting, the coupling numbers) has a different limit, and sometimes a different count, for each
     * kind, so each kind explains it on its own.
     */
    private static final Map<String, Words> WORDS = Map.ofEntries(
            words(
                    DisharmonyTypes.GOD_CLASS,
                    "ATFD",
                    "How many other classes this class takes data from, by using their fields.",
                    "Using the data of a few other classes is normal. Past a handful, the class is working on data"
                            + " it does not own.",
                    "The class does other classes' work for them. That work probably belongs with the data."),
            words(
                    DisharmonyTypes.GOD_CLASS,
                    "TCC",
                    TCC_MEASURES,
                    "Below a third, fewer than one pair of methods in three shares any data: the class's methods"
                            + " mostly work apart.",
                    "Several unrelated classes are sharing one file. The groups of methods that do share fields are"
                            + " candidates to split out."),
            words(
                    DisharmonyTypes.GOD_CLASS,
                    "WMC",
                    WMC_MEASURES,
                    "The source names three levels for this measure: average, high and very high. A class is only"
                            + " flagged at the top one, so an ordinary large class is left alone.",
                    "The class is doing several jobs at once. A change to one job risks breaking another, and it is"
                            + " hard to test in pieces."),
            words(
                    DisharmonyTypes.DATA_CLASS,
                    "PublicAttrsAndAccessors",
                    "How many public fields and plain get or set methods a class has.",
                    "A few exposed values is normal. More than that, and the class is offering its insides to"
                            + " everyone.",
                    "Other classes are doing this class's work for it."),
            words(
                    DisharmonyTypes.DATA_CLASS,
                    "WMC",
                    WMC_MEASURES,
                    "A Data Class holds data, so it is simple. The rule has two branches: a few more exposed values"
                            + " than normal with complexity below the high level, or many more below the very high"
                            + " level. The table gives the looser limit, the one every Data Class is under.",
                    "Nothing on its own: low complexity is good. Here it shows the class holds data and leaves the"
                            + " work on that data to other classes."),
            words(
                    DisharmonyTypes.DATA_CLASS,
                    "WOC",
                    "Of the class's methods, the share that are not plain get or set methods. Here lower is"
                            + " worse.",
                    "Under a third, the class is mostly exposed data.",
                    "The logic for this data lives in other classes. Often harmless for a plain record of data;"
                            + " worth a look when those other classes are also flagged."),
            words(
                    DisharmonyTypes.BRAIN_CLASS,
                    "BrainMethods",
                    "How many of the class's methods are Brain Methods.",
                    "A Brain Class holds at least one Brain Method; its size and complexity decide whether one is"
                            + " enough.",
                    "The class's complexity sits in a few long methods. Splitting those is the first step."),
            words(
                    DisharmonyTypes.BRAIN_CLASS,
                    "LOC",
                    "Lines of code in the whole class.",
                    "This is the source's very high number of lines for a class. A class with only one Brain Method"
                            + " must be twice as long, and twice as complex, to count.",
                    "The class is too big to read as a whole. Its Brain Methods are where to start cutting it"
                            + " down."),
            words(
                    DisharmonyTypes.BRAIN_CLASS,
                    "TCC",
                    TCC_MEASURES,
                    "Below half, fewer than half of the pairs of methods have data in common. The line is looser"
                            + " than a God Class's third, because a Brain Class is judged mainly by its size, its"
                            + " complexity and its Brain Methods.",
                    "The class's methods work on different data. Groups of methods that share fields may each be a"
                            + " class of their own."),
            words(
                    DisharmonyTypes.BRAIN_CLASS,
                    "WMC",
                    WMC_MEASURES,
                    "The source's very high level, the same as for a God Class. A class with only one Brain Method"
                            + " must reach twice this.",
                    "The class's logic is too much to follow as a whole. Most of it sits in its Brain Methods."),
            words(
                    DisharmonyTypes.BRAIN_METHOD,
                    "CYCLO",
                    "How many decisions a method makes: one, plus one for every if, loop, case and similar"
                            + " decision. Each one is a branch that needs its own test.",
                    "The limit is the source's high level for an average method, rounded up. It is strict on its own,"
                            + " which is why a method must also be long, deeply nested and use many variables before"
                            + " it is flagged.",
                    "Too many cases handled in one place. Each branch needs its own test, and they rarely all have"
                            + " one."),
            words(
                    DisharmonyTypes.BRAIN_METHOD,
                    "LOC",
                    "Lines of code in the method.",
                    "The limit is half of what the source counts as a high number of lines for a whole class: one"
                            + " method should not be half a large class.",
                    "The method does several steps that could each be named and tested alone."),
            words(
                    DisharmonyTypes.BRAIN_METHOD,
                    "MAXNESTING",
                    NESTING_MEASURES,
                    "This is the source's \"deep\" level. Each level is one more condition a reader has to remember"
                            + " to know when a line runs.",
                    "Tangled conditions. Returning early, or moving the inner block into its own method, usually"
                            + " flattens it."),
            words(
                    DisharmonyTypes.BRAIN_METHOD,
                    "NOAV",
                    "How many different variables a method reads or writes: its parameters, its locals and the fields"
                            + " it touches.",
                    "The source ties its word \"many\" to how much a person can hold in short-term memory.",
                    "The method is keeping track of too many things at once, often because it does more than one"
                            + " job."),
            words(
                    DisharmonyTypes.FEATURE_ENVY,
                    "ATFD",
                    "How many different fields of other classes the method uses.",
                    "Using a few outside values is normal. Past a handful, the method is working on data it does not"
                            + " own.",
                    "The behaviour lives in the wrong place. It probably belongs with the data it keeps reading."),
            words(
                    DisharmonyTypes.FEATURE_ENVY,
                    "FDP",
                    "How many different classes the outside data comes from.",
                    "Envy is aimed at something: when the outside data comes from only a few classes, there is a"
                            + " clear place the method could move to.",
                    "Together with the other two numbers of Feature Envy, a method that would be at home in one of"
                            + " those classes."),
            words(
                    DisharmonyTypes.FEATURE_ENVY,
                    "LAA",
                    "Of all the fields a method reads, the share that belong to its own class. Here lower is worse.",
                    "Under a third means most of what the method works with belongs to someone else.",
                    "The method is in the wrong class."),
            words(
                    DisharmonyTypes.INTENSIVE_COUPLING,
                    "CDISP",
                    CDISP_MEASURES,
                    "Under half means the calls bunch on a few classes. When there are only a few more calls than"
                            + " normal, they must bunch tighter, under a quarter.",
                    "Nothing on its own. Here it shows the method is tied tightly to a few classes and may belong"
                            + " with them."),
            words(
                    DisharmonyTypes.INTENSIVE_COUPLING,
                    "CINT",
                    CINT_MEASURES,
                    "The rule has two branches: just past a handful of calls when they bunch very tightly on a few"
                            + " classes, or more calls than a person can keep in mind when they bunch less. The table"
                            + " gives the lower of the two limits.",
                    "The method leans hard on a few classes. A change in any of their methods can break this one."),
            words(
                    DisharmonyTypes.INTENSIVE_COUPLING,
                    "MAXNESTING",
                    NESTING_MEASURES,
                    NESTING_WHY_FOR_COUPLING,
                    "The calls into those few classes are mixed into the method's own decisions, so changing either"
                            + " means reading both."),
            words(
                    DisharmonyTypes.DISPERSED_COUPLING,
                    "CDISP",
                    CDISP_MEASURES,
                    "Half is the line between calls bunched on a few classes and calls scattered across many. From"
                            + " half up, they are scattered.",
                    "Nothing on its own. Here it shows the method reaches across the system and is touched by"
                            + " changes almost anywhere."),
            words(
                    DisharmonyTypes.DISPERSED_COUPLING,
                    "CINT",
                    CINT_MEASURES,
                    "More calls than a person can keep in mind: the source sets \"many\" at the limit of short-term"
                            + " memory.",
                    "The method depends on a lot it does not control. A change in any of those methods can break"
                            + " this one."),
            words(
                    DisharmonyTypes.DISPERSED_COUPLING,
                    "MAXNESTING",
                    NESTING_MEASURES,
                    NESTING_WHY_FOR_COUPLING,
                    "The calls scattered across the system are mixed into the method's own decisions, so a change"
                            + " almost anywhere means reading this method again."),
            words(
                    DisharmonyTypes.SHOTGUN_SURGERY,
                    "CC",
                    "How many different classes the method's outside callers are in.",
                    "Many callers in one class is one conversation. The same callers spread over many classes is"
                            + " many.",
                    "One change here fans out across the codebase."),
            words(
                    DisharmonyTypes.SHOTGUN_SURGERY,
                    "CM",
                    "How many methods outside its own class call this method.",
                    "Past what a person can hold in mind, nobody can check every caller by hand.",
                    "Changing this method means changing, or at least re-testing, all of them."));

    private static Map.Entry<String, Words> words(
            String disharmonyType, String metric, String measures, String why, String mayMean) {
        return Map.entry(disharmonyType + "/" + metric, new Words(measures, why, mayMean));
    }

    /** The section anchor the report uses for each kind that has limits. */
    private static String anchorOf(String disharmonyType) {
        return specOf(disharmonyType).anchorId();
    }

    /** The report section for a kind that has limits. */
    private static SimpleHtmlReport.DisharmonySpec specOf(String disharmonyType) {
        return SimpleHtmlReport.DISHARMONY_SPECS.stream()
                .filter(spec -> spec.type().equals(disharmonyType))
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
            Words words = WORDS.get(type + "/" + metric);
            if (words == null) {
                throw new IllegalStateException("no explanation for " + type + " " + metric);
            }
            rows.add(new LimitRow(
                    "LIMIT_" + anchorOf(type) + "_" + metric,
                    DisharmonyLimits.plainName(metric),
                    type,
                    judged ? limit.normalText() : "counts when " + limit.describe(),
                    judged
                            ? (DisharmonyLimits.higherIsBetter(metric) ? "higher" : "lower")
                            : DESCRIBES_BUT_LOWER_IS_BETTER.contains(type + "/" + metric) ? "lower" : "neither",
                    words.measures(),
                    judged
                            ? "Flagged when it is " + limit.describe() + "."
                            : "Part of the finding when it is " + limit.describe()
                                    + "; on its own it does not make one.",
                    words.why(),
                    words.mayMean()));
        }
        return rows;
    }

    /** The limit rows as the templates read them, each with its kind's shape and icon. */
    static List<Map<String, Object>> limitsView() {
        List<Map<String, Object>> view = new ArrayList<>();
        for (LimitRow row : limitRows()) {
            SimpleHtmlReport.DisharmonySpec spec = specOf(row.finding());
            KindStyle style = KindStyle.of(spec.anchorId(), spec.methodLevel());
            Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", row.id());
            map.put("number", row.number());
            map.put("finding", row.finding());
            map.put("family", style.family());
            map.put("shape", style.shape());
            map.put("icon", style.icon());
            map.put("hasShape", style.hasShape());
            map.put("hasIcon", style.hasIcon());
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
