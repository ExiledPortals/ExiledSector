package exiledsector.data;

import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CsvRowsTest {

    @Test
    void aRowThatThrowsIsSkippedAndLoggedWhileTheOthersLoad() throws Exception {
        Logger log = mock(Logger.class);
        JSONArray rows = new JSONArray().put(new JSONObject().put("id", "a")).put(new JSONObject().put("id", "bad")).put(new JSONObject().put("id", "c"));
        List<String> loaded = new ArrayList<>();

        CsvRows.forEachRow(rows, "data/test.csv", log, (index, row) -> {
            if (row.getString("id").equals("bad")) {
                throw new IllegalArgumentException("bad is not allowed");
            }
            loaded.add(row.getString("id"));
        });

        assertEquals(List.of("a", "c"), loaded);
        verify(log).error(contains("Skipping row 2 of data/test.csv: bad is not allowed"));
    }

    @Test
    void missingRowsLoadNothing() throws Exception {
        List<String> loaded = new ArrayList<>();

        CsvRows.forEachRow(null, "data/test.csv", mock(Logger.class), (index, row) -> loaded.add("row"));

        assertEquals(List.of(), loaded);
    }

    @Test
    void entriesAreTrimmedAndBlanksDropped() {
        assertEquals(List.of("hegemony", "luddic_church"), CsvRows.entries(" hegemony ; ;luddic_church;"));
        assertEquals(List.of(), CsvRows.entries(""));
    }

    @Test
    void weightedEntriesSplitAtTheFirstSeparatorAndTrimBothSides() {
        List<CsvRows.WeightedEntry> parsed = CsvRows.weightedEntries(" armour : 2 ; hull; flux:x; :3; beam:; kinetic:1:2", 1f);

        assertEquals(List.of(
                new CsvRows.WeightedEntry("armour", 2f, "armour : 2"),
                new CsvRows.WeightedEntry("hull", 1f, "hull"),
                new CsvRows.WeightedEntry("flux", Float.NaN, "flux:x"),
                new CsvRows.WeightedEntry("", 3f, ":3"),
                new CsvRows.WeightedEntry("beam", Float.NaN, "beam:"),
                new CsvRows.WeightedEntry("kinetic", Float.NaN, "kinetic:1:2")), parsed);
    }

    @Test
    void aBareEntryTakesTheGivenWeight() {
        assertEquals(List.of(new CsvRows.WeightedEntry("hull", Float.NaN, "hull")), CsvRows.weightedEntries("hull", Float.NaN));
        assertEquals(List.of(), CsvRows.weightedEntries(" ; ", 1f));
    }

    @Test
    void weightsReportMalformedNegativeAndUnknownEntries() throws Exception {
        CsvRows csv = new CsvRows("data/test.csv");
        JSONObject row = new JSONObject().put("picks", "a:2; b; c:-1; d:x; e:3");

        assertEquals(Map.of("a", 2f, "b", 1f), csv.weights(row, "picks", "region", Set.of("a", "b", "c", "d")));
        assertEquals(List.of("region picks = 'c:-1'", "region picks = 'd:x'", "region picks = 'e:3 (unknown id)'"), csv.problems());
    }

    @Test
    void aChanceIsANumberOfZeroOrMoreAndAnythingElseCountsAsZero() {
        Logger log = mock(Logger.class);

        assertEquals(0.25f, CsvRows.chance("0.25", "anchor", "drop_chance", "data/test.csv", log));
        assertEquals(0f, CsvRows.chance("", "anchor", "drop_chance", "data/test.csv", log));
        assertEquals(0f, CsvRows.chance("6%", "anchor", "drop_chance", "data/test.csv", log));
        verify(log).error(contains("anchor in data/test.csv has the drop_chance \"6%\""));
        assertTrue(CsvRows.isValidChance(""));
        assertFalse(CsvRows.isValidChance("-1"));
        assertFalse(CsvRows.isValidChance("Infinity"));
    }

    @Test
    void aChanceProblemNamesTheRowTheChanceAndTheText() {
        assertNull(CsvRows.chanceProblem("anchor", "drop chance", "0.25"));
        assertNull(CsvRows.chanceProblem("anchor", "drop chance", ""));
        assertEquals("anchor has the drop chance \"6%\"; expected a number of 0 or more", CsvRows.chanceProblem("anchor", "drop chance", "6%"));
    }

    @Test
    void aTrueFalseFlagAcceptsEitherCaseOrBlankAndNothingElse() {
        assertTrue(CsvRows.isTrueFalseOrBlank(""));
        assertTrue(CsvRows.isTrueFalseOrBlank("TRUE"));
        assertTrue(CsvRows.isTrueFalseOrBlank("false"));
        assertFalse(CsvRows.isTrueFalseOrBlank("yes"));
        assertNull(CsvRows.trueFalseOrBlankProblem("anchor", "guaranteed drop", "true"));
        assertEquals("anchor has the guaranteed drop \"yes\"; expected true, false or blank",
                CsvRows.trueFalseOrBlankProblem("anchor", "guaranteed drop", "yes"));
    }

    @Test
    void aFractionOutsideZeroToOneIsKeptButReported() throws Exception {
        CsvRows csv = new CsvRows("data/test.csv");
        JSONObject row = new JSONObject().put("inside", "0.5").put("outside", "1.5");

        assertEquals(0.5f, csv.fraction(row, "inside", 0f, "region"));
        assertEquals(1.5f, csv.fraction(row, "outside", 0f, "region"));
        assertEquals(0.25f, csv.fraction(row, "missing", 0.25f, "region"));
        assertEquals(List.of("region outside = '1.5 (needs 0 to 1)'"), csv.problems());
    }

    @Test
    void rowsByIdKeepsTheFirstRowOfARepeatedIdAndLeavesOutRowsTheParserRefuses() throws Exception {
        CsvRows csv = new CsvRows("data/test.csv");
        JSONArray rows = new JSONArray().put(new JSONObject().put("slot", "line").put("size", "1")).put(new JSONObject().put("slot", "line").put("size", "2"))
                .put(new JSONObject().put("slot", "refused").put("size", "")).put(new JSONObject().put("slot", ""));

        Map<String, String> sizesById = csv.rowsById(rows, "slot", (id, row) -> row.getString("size").isEmpty() ? null : row.getString("size"));

        assertEquals(Map.of("line", "1"), sizesById);
        assertEquals(List.of("line skipped: another row already has this slot id"), csv.problems());
    }

    @Test
    void aWholeNumberOutsideItsRangeFallsBackAndNamesTheRange() throws Exception {
        CsvRows csv = new CsvRows("data/test.csv");
        JSONObject row = new JSONObject().put("good", "3").put("high", "6").put("text", "two").put("none", "0");

        assertEquals(3, csv.wholeNumber(row, "good", 1, 0, 5, "row"));
        assertEquals(1, csv.wholeNumber(row, "missing", 1, 0, 5, "row"));
        assertEquals(1, csv.wholeNumber(row, "high", 1, 0, 5, "row"));
        assertEquals(1, csv.wholeNumber(row, "text", 1, 0, 5, "row"));
        assertEquals(1, csv.wholeNumber(row, "none", 1, 1, Integer.MAX_VALUE, "row"));
        assertEquals(List.of("row high = '6 (needs a whole number from 0 to 5)'", "row text = 'two (needs a whole number from 0 to 5)'",
                "row none = '0 (needs a whole number of 1 or more)'"), csv.problems());
    }

    @Test
    void anUnknownIdIsNamedWithTheKnownOnesAndARepeatedIdCountsOnce() throws Exception {
        CsvRows csv = new CsvRows("data/test.csv");
        Map<String, String> knownIds = CsvRows.knownIds(List.of("steady", "reckless"));
        JSONObject row = new JSONObject().put("one", " reckless ").put("wrong", "brave").put("many", "steady; brave; steady; reckless");

        assertEquals("reckless", csv.oneOf(row, "one", "row", knownIds));
        assertNull(csv.oneOf(row, "wrong", "row", knownIds));
        assertNull(csv.oneOf(row, "missing", "row", knownIds));
        assertEquals(List.of("steady", "reckless"), csv.manyOf(row, "many", "row", knownIds));
        assertEquals(List.of("row wrong = 'brave (needs one of steady, reckless)'", "row many = 'brave (needs one of steady, reckless)'"), csv.problems());
    }

    @Test
    void aColourCellTakesSixOrEightHexDigitsAndReportsAnythingElse() throws Exception {
        CsvRows csv = new CsvRows("data/test.csv");
        JSONObject row = new JSONObject().put("opaque", "#FF3C50").put("translucent", "80FF3C50").put("short", "#FFF");

        assertEquals(new Color(255, 60, 80), csv.colour(row, "opaque", null, "engram"));
        assertEquals(new Color(255, 60, 80, 128), csv.colour(row, "translucent", null, "engram"));
        assertEquals(Color.WHITE, csv.colour(row, "short", Color.WHITE, "engram"));
        assertNull(csv.colour(row, "missing", null, "engram"));
        assertEquals(List.of("engram short = '#FFF'"), csv.problems());
    }
}
