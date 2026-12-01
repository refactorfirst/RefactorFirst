package org.hjug.graphbuilder.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.hjug.graphbuilder.metrics.DisharmonyLimits.Bound;
import org.hjug.graphbuilder.metrics.DisharmonyLimits.Limit;
import org.junit.jupiter.api.Test;

class DisharmonyLimitsTest {

    @Test
    void givenAGodClass_whenItsLimitsAreRead_thenTheyAreTheDetectorsOwn() {
        assertEquals(
                new Limit(Bound.OVER, DisharmonyDetector.GOD_CLASS_ATFD_FEW),
                DisharmonyLimits.of(DisharmonyTypes.GOD_CLASS, "ATFD").orElseThrow());
        assertEquals(
                new Limit(Bound.AT_LEAST, DisharmonyDetector.GOD_CLASS_WMC_VERY_HIGH),
                DisharmonyLimits.of(DisharmonyTypes.GOD_CLASS, "WMC").orElseThrow());
        assertEquals(
                new Limit(Bound.UNDER, DisharmonyDetector.ONE_THIRD),
                DisharmonyLimits.of(DisharmonyTypes.GOD_CLASS, "TCC").orElseThrow());
    }

    @Test
    void givenTheSameMetricInTwoTypes_whenItsLimitIsRead_thenEachTypeHasItsOwn() {
        assertEquals(
                Bound.UNDER,
                DisharmonyLimits.of(DisharmonyTypes.INTENSIVE_COUPLING, "CDISP")
                        .orElseThrow()
                        .bound());
        assertEquals(
                Bound.AT_LEAST,
                DisharmonyLimits.of(DisharmonyTypes.DISPERSED_COUPLING, "CDISP")
                        .orElseThrow()
                        .bound());
    }

    @Test
    void givenATypeOrMetricWithNoSingleBound_whenItsLimitIsRead_thenNothingIsClaimed() {
        assertTrue(DisharmonyLimits.of(DisharmonyTypes.REFUSED_PARENT_BEQUEST, "BUR")
                .isEmpty());
        assertTrue(DisharmonyLimits.of(DisharmonyTypes.GOD_CLASS, "LOC").isEmpty());
        assertTrue(DisharmonyLimits.of(null, "WMC").isEmpty());
        assertTrue(DisharmonyLimits.of(DisharmonyTypes.GOD_CLASS, null).isEmpty());
    }

    @Test
    void givenALimit_whenAValueIsCompared_thenEachBoundCountsItsOwnSide() {
        assertTrue(new Limit(Bound.OVER, 5).crossedBy(6));
        assertFalse(new Limit(Bound.OVER, 5).crossedBy(5));
        assertTrue(new Limit(Bound.AT_LEAST, 47).crossedBy(47));
        assertTrue(new Limit(Bound.UNDER, 0.33).crossedBy(0.2));
        assertFalse(new Limit(Bound.UNDER, 0.33).crossedBy(0.33));
        assertTrue(new Limit(Bound.AT_MOST, 5).crossedBy(5));
    }

    @Test
    void givenALimit_whenDescribed_thenItReadsAsWordsAfterFlagged() {
        assertEquals("over 5", new Limit(Bound.OVER, 5).describe());
        assertEquals("47 or more", new Limit(Bound.AT_LEAST, 47).describe());
        assertEquals("under 0.33", new Limit(Bound.UNDER, 0.33).describe());
        assertEquals("5 or fewer", new Limit(Bound.AT_MOST, 5).describe());
    }

    @Test
    void givenAMetric_whenAskedForItsPlainName_thenAbbreviationsAreSpelledOut() {
        assertEquals("complexity of all its methods", DisharmonyLimits.plainName("WMC"));
        assertEquals("uses of other classes' data", DisharmonyLimits.plainName("ATFD"));
        assertEquals("share of the parent's members it uses (0 to 1)", DisharmonyLimits.plainName("BUR"));
        assertEquals("SomethingNew", DisharmonyLimits.plainName("SomethingNew"), "an unknown metric keeps its name");
    }

    @Test
    void givenClassComplexity_whenItsLevelsAreRead_thenTheyAreTheDetectorsThreeInOrder() {
        java.util.List<DisharmonyLimits.Level> levels = DisharmonyLimits.levels("WMC");
        assertEquals(
                java.util.List.of("average", "high", "very high"),
                levels.stream().map(DisharmonyLimits.Level::name).toList());
        assertEquals(
                java.util.List.of(
                        (double) DisharmonyDetector.WMC_AVERAGE, (double) DisharmonyDetector.WMC_HIGH, (double)
                                DisharmonyDetector.WMC_VERY_HIGH),
                levels.stream().map(DisharmonyLimits.Level::value).toList());
    }

    @Test
    void givenAMeasureWithOneNamedPoint_whenItsLevelsAreRead_thenThereIsOne() {
        assertEquals(
                java.util.List.of(new DisharmonyLimits.Level("deep", DisharmonyDetector.MAXNESTING_DEEP)),
                DisharmonyLimits.levels("MAXNESTING"));
    }

    @Test
    void givenAMeasureWithNoNamedPoints_whenItsLevelsAreRead_thenThereAreNone() {
        assertTrue(DisharmonyLimits.levels("CDISP").isEmpty());
        assertTrue(DisharmonyLimits.levels(null).isEmpty());
    }

    @Test
    void normalTextIsTheOtherSideOfTheLimit() {
        assertEquals(
                "up to 65",
                DisharmonyLimits.of(DisharmonyTypes.BRAIN_METHOD, "LOC")
                        .orElseThrow()
                        .normalText());
        assertEquals(
                "under 4",
                DisharmonyLimits.of(DisharmonyTypes.BRAIN_METHOD, "CYCLO")
                        .orElseThrow()
                        .normalText());
        assertEquals(
                "0.33 or more",
                DisharmonyLimits.of(DisharmonyTypes.GOD_CLASS, "TCC")
                        .orElseThrow()
                        .normalText());
        assertEquals(
                "over 5",
                DisharmonyLimits.of(DisharmonyTypes.FEATURE_ENVY, "FDP")
                        .orElseThrow()
                        .normalText());
    }

    @Test
    void crossingIsBadOnlyWhereTheNumberHasAGoodDirection() {
        assertTrue(DisharmonyLimits.crossingIsBad(DisharmonyTypes.GOD_CLASS, "WMC"));
        assertTrue(DisharmonyLimits.crossingIsBad(DisharmonyTypes.GOD_CLASS, "TCC"));
        assertFalse(DisharmonyLimits.crossingIsBad(DisharmonyTypes.DATA_CLASS, "WMC"));
        assertFalse(DisharmonyLimits.crossingIsBad(DisharmonyTypes.FEATURE_ENVY, "FDP"));
        assertFalse(DisharmonyLimits.crossingIsBad(DisharmonyTypes.DISPERSED_COUPLING, "CDISP"));
        assertFalse(DisharmonyLimits.crossingIsBad(DisharmonyTypes.REFUSED_PARENT_BEQUEST, "NOM"));
    }

    @Test
    void higherIsBetterForCohesionNotComplexity() {
        assertTrue(DisharmonyLimits.higherIsBetter("TCC"));
        assertFalse(DisharmonyLimits.higherIsBetter("WMC"));
    }

    @Test
    void allListsEveryLimitStartingWithGodClass() {
        assertEquals(DisharmonyTypes.GOD_CLASS, DisharmonyLimits.all().get(0).disharmonyType());
        assertEquals(25, DisharmonyLimits.all().size());
    }

    @Test
    void givenSignificantDuplication_whenPlainName_thenSecAndSdcHaveWords() {
        assertEquals("longest copied block (lines)", DisharmonyLimits.plainName("SEC"));
        assertEquals("longest chain of copied blocks, short gaps included (lines)", DisharmonyLimits.plainName("SDC"));
    }
}
