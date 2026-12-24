package exiledsector.charts.effect;

import exiledsector.ProjectFiles;
import exiledsector.data.CsvRows;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartNpcFocusTest {

    private static Map<ChartFleetStat, Float> mults(Object... statsAndMults) {
        Map<ChartFleetStat, Float> mults = new EnumMap<>(ChartFleetStat.class);
        for (int i = 0; i < statsAndMults.length; i += 2) {
            mults.put((ChartFleetStat) statsAndMults[i], (Float) statsAndMults[i + 1]);
        }
        return mults;
    }

    @Test
    void focusEntriesNeedATagAndAPositiveWeight() {
        assertEquals(Map.of("flux_pressure", 1.5f, "kinetic", 2f), ChartNpcFocus.parseFocus(new CsvRows(ChartNpcFocus.DATA_PATH), "SHIELD_UPKEEP", "raised", "flux_pressure:1.5; hull; armour:-1; kinetic:2"));
    }

    @Test
    void raisedAndLoweredStatsLeanBuildsAndOverlappingTagsKeepTheStrongestWeight() throws Exception {
        ChartNpcFocus.register(new JSONArray("["
                + "{\"stat\": \"SHIELD_UPKEEP\", \"raised\": \"flux_pressure:1.5\"},"
                + "{\"stat\": \"TOP_SPEED\", \"lowered\": \"long_range:1.5\"},"
                + "{\"stat\": \"ARMOR_DAMAGE_TAKEN\", \"raised\": \"high_explosive:1.5; flux_pressure:2\"},"
                + "{\"stat\": \"NOT_A_STAT\", \"raised\": \"kinetic:2\"}]"));

        assertEquals(Map.of("flux_pressure", 1.5f, "long_range", 1.5f),
                ChartNpcFocus.focusFor(mults(ChartFleetStat.SHIELD_UPKEEP, 1.2f, ChartFleetStat.TOP_SPEED, 0.8f, ChartFleetStat.ARMOR_DAMAGE_TAKEN, 1f)));
        assertEquals(Map.of("flux_pressure", 2f, "high_explosive", 1.5f),
                ChartNpcFocus.focusFor(mults(ChartFleetStat.SHIELD_UPKEEP, 1.2f, ChartFleetStat.ARMOR_DAMAGE_TAKEN, 1.3f)));
        assertTrue(ChartNpcFocus.focusFor(mults(ChartFleetStat.SHIELD_UPKEEP, 0.8f, ChartFleetStat.TOP_SPEED, 1.2f)).isEmpty());
    }

    @Test
    void theFocusSurvivesFleetMemoryEncoding() {
        Map<String, Float> focus = Map.of("flux_pressure", 1.5f, "long_range", 2f);

        assertEquals(focus, ChartNpcFocus.decode(ChartNpcFocus.encode(focus)));
        assertTrue(ChartNpcFocus.decode(null).isEmpty());
        assertEquals(Map.of("kinetic", 2f), ChartNpcFocus.decode("kinetic:2;broken;hull:-1"));
    }

    @Test
    void theFocusIsWrittenInItsOwnOrderAsTagAndWeight() {
        Map<String, Float> focus = new LinkedHashMap<>();
        focus.put("long_range", 2f);
        focus.put("flux_pressure", 1.5f);

        assertEquals("long_range:2.0;flux_pressure:1.5", ChartNpcFocus.encode(focus));
        assertEquals(Map.of("long_range", 2f, "flux_pressure", 1.5f), ChartNpcFocus.decode("long_range:2.0;;flux_pressure:1.5;:3;kinetic:;hull:0;a:b:1"));
    }

    @Test
    void everyShippedRowNamesAStatAndParsesFully() throws Exception {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve(ChartNpcFocus.DATA_PATH), StandardCharsets.UTF_8);
        JSONArray rows = CDL.toJSONArray(csv.replace("\r\n", "\n"));
        assertTrue(rows.length() > 0);
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String statId = row.optString("stat", "");
            ChartFleetStat.valueOf(statId);
            for (String column : new String[]{"raised", "lowered"}) {
                String focusText = row.optString(column, "");
                long entryCount = Arrays.stream(focusText.split(";")).filter(entry -> !entry.isBlank()).count();
                assertEquals(entryCount, ChartNpcFocus.parseFocus(new CsvRows(ChartNpcFocus.DATA_PATH), statId, column, focusText).size(), statId + " " + column);
            }
        }
    }
}
