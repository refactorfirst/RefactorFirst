package org.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.refactorfirst.cbc.RankedDisharmony;
import org.refactorfirst.git.ScmLogInfo;
import org.refactorfirst.metrics.DisharmonyInstance;

/**
 * "Named in more than one section": the classes that come up under two or more kinds of
 * problem, counted by the class's full name, never by file and never by short name.
 */
class NamedInMoreTest {

    private final Map<String, List<RankedDisharmony>> byAnchor = new LinkedHashMap<>();

    @DisplayName("Classes in one file are counted apart, by their full names")
    @Test
    void givenOneFileHoldingFiveClasses_whenCounted_thenEachClassIsCountedOnItsOwn() {
        // Given: one file holds four Data Classes and a handler; the handler also has Feature Envy
        String file = "src/Shop/Import/ImportOrders.cs";
        for (String name : List.of("OrderRow", "LineRow", "PriceRow", "StockRow")) {
            add("DATA_CLASS", "Shop.Import." + name, file, null);
        }
        add("DATA_CLASS", "Shop.Import.ImportOrdersHandler", file, null);
        add("FEATURE_ENVY", "Shop.Import.ImportOrdersHandler", file, "Handle()");

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then: only the handler is under two kinds, with Data Class once, not five times
        assertEquals(List.of("ImportOrdersHandler"), names(view));
        assertEquals(List.of("Data Class", "Feature Envy"), kindNames(view, 0));
        assertEquals(List.of(1, 1), times(view, 0));
        assertEquals("1 class comes up under two or more kinds of problem.", view.get("countText"));
    }

    @DisplayName("Two classes with the same short name in different packages are two classes")
    @Test
    void givenTheSameShortNameInTwoPackages_whenCounted_thenTheyAreTwoClassesShownByFullName() {
        // Given
        add("DATA_CLASS", "com.example.shop.orders.OrderHandler", "src/orders/OrderHandler.java", null);
        add("BRAIN_METHOD", "com.example.shop.orders.OrderHandler", "src/orders/OrderHandler.java", "run()");
        add("DATA_CLASS", "com.example.shop.stock.OrderHandler", "src/stock/OrderHandler.java", null);
        add("FEATURE_ENVY", "com.example.shop.stock.OrderHandler", "src/stock/OrderHandler.java", "run()");

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then: both listed, and since they share a short name, each shows its full name
        assertEquals(
                List.of("com.example.shop.orders.OrderHandler", "com.example.shop.stock.OrderHandler"), names(view));
        assertEquals("2 classes come up under two or more kinds of problem.", view.get("countText"));
    }

    @DisplayName("A class's method findings and class findings count towards the same class")
    @Test
    void givenClassAndMethodFindings_whenCounted_thenTheyAddUpOnTheClassWithTimesPerKind() {
        // Given: a God Class whose methods are also two Brain Methods and three cases of Intensive Coupling
        String path = "src/main/java/com/example/shop/OrderLedger.java";
        add("GOD", "com.example.shop.OrderLedger", path, null);
        add("BRAIN_METHOD", "com.example.shop.OrderLedger", path, "total()");
        add("BRAIN_METHOD", "com.example.shop.OrderLedger", path, "post()");
        for (String method : List.of("a()", "b()", "c()")) {
            add("INTENSIVE_COUPLING", "com.example.shop.OrderLedger", path, method);
        }

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then: three kinds, in the order of the report's sections, with how many times each
        assertEquals(List.of("OrderLedger"), names(view));
        assertEquals(List.of("God Class", "Brain Method", "Intensive Coupling"), kindNames(view, 0));
        assertEquals(List.of(1, 2, 3), times(view, 0));
        Map<String, Object> god = kinds(view, 0).get(0);
        assertEquals("GOD", god.get("anchorId"));
        assertEquals("God Classes", god.get("target"));
        assertEquals("god-class", god.get("family"));
        assertEquals(false, god.get("hasTimes"));
        assertEquals(true, kinds(view, 0).get(1).get("hasTimes"));
    }

    @DisplayName("More than five: the five under the most kinds, then the most rows, are shown")
    @Test
    void givenSevenClasses_whenCounted_thenTheFirstFiveByKindsThenRowsAreShown() {
        // Given: seven classes under two kinds; one under three; one with extra rows
        for (int i = 1; i <= 7; i++) {
            String name = "com.example.shop.Part" + i;
            add("DATA_CLASS", name, "src/Part" + i + ".java", null);
            add("FEATURE_ENVY", name, "src/Part" + i + ".java", "use()");
        }
        add("BRAIN_METHOD", "com.example.shop.Part6", "src/Part6.java", "big()");
        add("FEATURE_ENVY", "com.example.shop.Part4", "src/Part4.java", "more()");

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then
        assertEquals(List.of("Part6", "Part4", "Part1", "Part2", "Part3"), names(view));
        // The sentence sits under the list, so it names the five shown and ends without pointing down
        assertEquals(
                "The five in the most sections, of 7 classes that come up under two or more kinds of problem.",
                view.get("countText"));
        assertEquals(true, view.get("hasMore"));
        assertTrue(Boolean.TRUE.equals(view.get("hasClasses")));
    }

    @DisplayName("Five or fewer: all are shown and nothing says there are more")
    @Test
    void givenTwoClasses_whenCounted_thenBothShownAndNoMoreLine() {
        // Given
        add("DATA_CLASS", "com.example.shop.Cart", "src/Cart.java", null);
        add("FEATURE_ENVY", "com.example.shop.Cart", "src/Cart.java", "sum()");

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then
        assertEquals(false, view.get("hasMore"));
    }

    @DisplayName("No class under two kinds: no part at all")
    @Test
    void givenEachClassUnderOneKind_whenCounted_thenThereIsNoPart() {
        // Given
        add("DATA_CLASS", "com.example.shop.Cart", "src/Cart.java", null);
        add("DATA_CLASS", "com.example.shop.Cart", "src/Cart.java", null);
        add("FEATURE_ENVY", "com.example.shop.Till", "src/Till.java", "sum()");

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then
        assertFalse(Boolean.TRUE.equals(view.get("hasClasses")));
        assertTrue(names(view).isEmpty());
        assertFalse(Boolean.TRUE.equals(NamedInMore.view(Map.of()).get("hasClasses")), "no findings at all");
        assertFalse(Boolean.TRUE.equals(NamedInMore.view(null).get("hasClasses")), "no builder state");
    }

    @DisplayName("A nested class shows as Outer.Inner and stays apart from its outer class")
    @Test
    void givenANestedClass_whenCounted_thenItIsItsOwnClassShownWithItsOuterClass() {
        // Given
        add("DATA_CLASS", "com.example.shop.Order$Line", "src/Order.java", null);
        add("FEATURE_ENVY", "com.example.shop.Order$Line", "src/Order.java", "price()");
        add("FEATURE_ENVY", "com.example.shop.Order", "src/Order.java", "total()");

        // When
        Map<String, Object> view = NamedInMore.view(byAnchor);

        // Then
        assertEquals(List.of("Order.Line"), names(view));
    }

    private void add(String anchor, String className, String path, String method) {
        DisharmonyInstance instance = new DisharmonyInstance(anchor, className, path, "", method, List.of());
        instance.setOverallRank(1);
        byAnchor.computeIfAbsent(anchor, a -> new ArrayList<>())
                .add(new RankedDisharmony(instance, new ScmLogInfo(path, className, 0, 0, 1)));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> classes(Map<String, Object> view) {
        return (List<Map<String, Object>>) view.get("classes");
    }

    private static List<String> names(Map<String, Object> view) {
        return classes(view).stream().map(c -> (String) c.get("name")).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> kinds(Map<String, Object> view, int index) {
        return (List<Map<String, Object>>) classes(view).get(index).get("kinds");
    }

    private static List<String> kindNames(Map<String, Object> view, int index) {
        return kinds(view, index).stream().map(k -> (String) k.get("name")).toList();
    }

    private static List<Integer> times(Map<String, Object> view, int index) {
        return kinds(view, index).stream().map(k -> (Integer) k.get("times")).toList();
    }
}
