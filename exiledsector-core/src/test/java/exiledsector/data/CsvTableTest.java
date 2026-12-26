package exiledsector.data;

import exiledsector.ModCsv;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CsvTableTest {

    private static final String PATH = "data/test.csv";

    private static Map<String, Float> weightsById(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, Float> weights = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, "id", (id, row) -> weights.put(id, csv.number(row, "weight", 1f, id)));
        return weights;
    }

    private static JSONArray rows(JSONObject... rows) {
        JSONArray array = new JSONArray();
        for (JSONObject row : rows) {
            array.put(row);
        }
        return array;
    }

    @Test
    void startsEmptyAndHoldsWhatRegisterParsed() throws Exception {
        CsvTable<Map<String, Float>> table = new CsvTable<>(PATH, "id", mock(Logger.class), Map.of(), CsvTableTest::weightsById);

        assertEquals(Map.of(), table.get());
        table.register(rows(new JSONObject().put("id", "a").put("weight", "2"), new JSONObject().put("id", "b")));

        assertEquals(Map.of("a", 2f, "b", 1f), table.get());
    }

    @Test
    void registerReturnsAndReportsTheRowProblems() throws Exception {
        Logger log = mock(Logger.class);
        CsvTable<Map<String, Float>> table = new CsvTable<>(PATH, "id", log, Map.of(), CsvTableTest::weightsById);

        List<String> problems = table.register(rows(new JSONObject().put("id", "a").put("weight", "heavy")));

        assertEquals(List.of("a weight = 'heavy'"), problems);
        assertEquals(Map.of("a", 1f), table.get());
        verify(log).warn(contains(PATH + " has 1 problem(s)"));
    }

    @Test
    void cleanRowsReportNothing() throws Exception {
        Logger log = mock(Logger.class);
        CsvTable<Map<String, Float>> table = new CsvTable<>(PATH, "id", log, Map.of(), CsvTableTest::weightsById);

        assertTrue(table.register(rows(new JSONObject().put("id", "a").put("weight", "3"))).isEmpty());

        verify(log, never()).warn(anyString());
    }

    @Test
    void aGivenParserReplacesTheDefaultForOneRegister() throws Exception {
        CsvTable<String> table = new CsvTable<>(PATH, "id", mock(Logger.class), "", (csv, rows) -> "default");

        table.register(new JSONArray(), (csv, rows) -> "other");
        assertEquals("other", table.get());

        table.register(new JSONArray());
        assertEquals("default", table.get());
    }

    @Test
    void clearRestoresTheEmptyValueAndSetReplacesTheValue() throws Exception {
        Map<String, Float> empty = Map.of();
        CsvTable<Map<String, Float>> table = new CsvTable<>(PATH, "id", mock(Logger.class), empty, CsvTableTest::weightsById);
        table.register(rows(new JSONObject().put("id", "a")));

        table.clear();
        assertSame(empty, table.get());

        table.set(Map.of("b", 4f));
        assertEquals(Map.of("b", 4f), table.get());
    }

    @Test
    void aNullEmptyValueMeansNotLoaded() throws Exception {
        CsvTable<Map<String, Float>> table = new CsvTable<>(PATH, "id", mock(Logger.class), null, CsvTableTest::weightsById);

        assertNull(table.get());
        table.register(null);
        assertEquals(Map.of(), table.get());
    }

    @Test
    void aParserThatThrowsKeepsTheEarlierValue() throws Exception {
        CsvTable<String> table = new CsvTable<>(PATH, "id", mock(Logger.class), "", (csv, rows) -> ModCsv.text(rows.getJSONObject(0), "id"));
        table.register(rows(new JSONObject().put("id", "kept")));

        assertThrows(JSONException.class, () -> table.register(new JSONArray()));

        assertEquals("kept", table.get());
    }

    @Test
    void anIdSetHoldsTheIdColumnAndAnswersNullIdsWithoutThrowing() throws Exception {
        CsvTable<Set<String>> table = CsvTable.idSet(PATH, "weapon", mock(Logger.class));

        assertFalse(table.get().contains(null));
        table.register(rows(new JSONObject().put("weapon", "a"), new JSONObject().put("weapon", "b"), new JSONObject().put("weapon", "a")));

        assertEquals(Set.of("a", "b"), table.get());
        assertFalse(table.get().contains(null));
    }
}
