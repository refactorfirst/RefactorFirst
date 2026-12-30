package org.refactorfirst.report;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.refactorfirst.cbc.RankedDisharmony;

/**
 * "Named in more than one section", the second part of the findings summary: the classes that come up
 * under two or more kinds of problem. A class is counted by its full name, as the analysis gives it, so
 * two classes in one file, or two classes with the same short name in different packages, are counted
 * apart; a method's finding counts towards its class. Cycles are not counted: a cycle is a loop of
 * several classes and its section lists links, not classes.
 *
 * <p>The table rows and {@code refactor-first.json} keep only the file name, so this is worked out from
 * the findings {@link ReportModelBuilder} holds while the report is built, and goes straight into the
 * page's view model: it is never serialised.
 */
final class NamedInMore {

    /** How many classes the part shows. */
    static final int SHOWN = 5;

    private NamedInMore() {}

    /**
     * The view of the part.
     *
     * @param rankedByAnchor the findings of each kind, keyed by section anchor; may be null
     */
    static Map<String, Object> view(Map<String, List<RankedDisharmony>> rankedByAnchor) {
        // full class name -> section anchor -> rows, both in the order of the report's sections
        Map<String, Map<String, Integer>> rowsByClass = new LinkedHashMap<>();
        if (rankedByAnchor != null) {
            for (SimpleHtmlReport.DisharmonySpec spec : SimpleHtmlReport.DISHARMONY_SPECS) {
                for (RankedDisharmony finding : rankedByAnchor.getOrDefault(spec.anchorId(), List.of())) {
                    String className = finding.getClassName();
                    if (className == null || className.isEmpty()) {
                        continue;
                    }
                    rowsByClass
                            .computeIfAbsent(className, c -> new LinkedHashMap<>())
                            .merge(spec.anchorId(), 1, Integer::sum);
                }
            }
        }

        List<String> named = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> entry : rowsByClass.entrySet()) {
            if (entry.getValue().size() >= 2) {
                named.add(entry.getKey());
            }
        }
        named.sort(Comparator.<String>comparingInt(c -> -rowsByClass.get(c).size())
                .thenComparingInt(c -> -rows(rowsByClass.get(c)))
                .thenComparing(Comparator.naturalOrder()));
        List<String> shown = named.subList(0, Math.min(SHOWN, named.size()));

        Map<String, Integer> shortNames = new HashMap<>();
        for (String className : shown) {
            shortNames.merge(shortName(className), 1, Integer::sum);
        }
        List<Map<String, Object>> classes = new ArrayList<>();
        for (String className : shown) {
            String name = shortName(className);
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("name", shortNames.get(name) > 1 ? className.replace('$', '.') : name);
            view.put("kinds", kinds(rowsByClass.get(className)));
            classes.add(view);
        }

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("hasClasses", !named.isEmpty());
        // The sentence sits under the list, in small type, so it never ends pointing down at it.
        view.put("countText", countText(named.size()));
        view.put("hasMore", named.size() > SHOWN);
        view.put("classes", classes);
        return view;
    }

    private static List<Map<String, Object>> kinds(Map<String, Integer> rowsByAnchor) {
        List<Map<String, Object>> kinds = new ArrayList<>();
        for (SimpleHtmlReport.DisharmonySpec spec : SimpleHtmlReport.DISHARMONY_SPECS) {
            Integer times = rowsByAnchor.get(spec.anchorId());
            if (times == null) {
                continue;
            }
            KindStyle style = KindStyle.of(spec.anchorId(), spec.methodLevel());
            Map<String, Object> kind = new LinkedHashMap<>();
            kind.put("anchorId", spec.anchorId());
            kind.put("name", spec.type());
            kind.put("target", spec.title());
            kind.put("family", style.family());
            kind.put("shape", style.shape());
            kind.put("icon", style.icon());
            kind.put("hasShape", style.hasShape());
            kind.put("hasIcon", style.hasIcon());
            kind.put("times", times);
            kind.put("hasTimes", times > 1);
            kinds.add(kind);
        }
        return kinds;
    }

    private static String countText(int named) {
        if (named > SHOWN) {
            return "The five in the most sections, of " + named
                    + " classes that come up under two or more kinds of problem.";
        }
        return named == 1
                ? "1 class comes up under two or more kinds of problem."
                : named + " classes come up under two or more kinds of problem.";
    }

    private static int rows(Map<String, Integer> rowsByAnchor) {
        return rowsByAnchor.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** "Order.Line" for "com.example.shop.Order$Line"; the short name, as the report shows a C# class. */
    private static String shortName(String className) {
        return ReportModelBuilder.getClassName(className).replace('$', '.');
    }
}
