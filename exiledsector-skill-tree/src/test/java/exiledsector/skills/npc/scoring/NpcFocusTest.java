package exiledsector.skills.npc.scoring;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFocusTest {

    @Test
    void focusEntriesNeedAShipThemeTagAndAPositiveWeight() {
        Map<String, Float> focus = NpcFocus.parseFocus("hegemony", "armour:2; region_core:3; ballistic:-1; hull; flux:x; mobility:1.5; enemy:2",
                NpcFocus.FACTION_PATH);

        assertEquals(Map.of("armour", 2f, "mobility", 1.5f), focus);
    }

    @Test
    void factionAndEachShipSystemAreSeparateFocusSources() throws JSONException {
        try (TestGame game = TestGame.open()) {
            TestCsv.serve(game.settings(), "faction", NpcFocus.FACTION_PATH, new JSONArray("[{\"faction\": \"hegemony\", \"focus\": \"armour:2; ballistic:2\"}]"));
            TestCsv.serve(game.settings(), "system", NpcFocus.SHIP_SYSTEM_PATH, new JSONArray("[{\"system\": \"damper\", \"focus\": \"armour:2\"}]"));
            TestCsv.serve(game.settings(), "personality", NpcFocus.PERSONALITY_PATH, new JSONArray());
            NpcFocus.load();
        }

        assertEquals(List.of(Map.of("armour", 2f, "ballistic", 2f), Map.of("armour", 2f)), NpcFocus.of("hegemony", "damper"));
        assertEquals(List.of(Map.of("armour", 2f)), NpcFocus.of("independent", null, "damper"));
        assertTrue(NpcFocus.of(null, null, null).isEmpty());
    }

    @Test
    void everyShippedFocusEntryIsValid() throws Exception {
        assertShippedRowsValid(NpcFocus.FACTION_PATH, "faction");
        assertShippedRowsValid(NpcFocus.SHIP_SYSTEM_PATH, "system");
    }

    private static void assertShippedRowsValid(String path, String idColumn) throws Exception {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve(path), StandardCharsets.UTF_8);
        JSONArray rows = CDL.toJSONArray(csv.replace("\r\n", "\n"));
        assertTrue(rows.length() > 0, path);
        for (int i = 0; i < rows.length(); i++) {
            String id = rows.getJSONObject(i).optString(idColumn, "");
            String focusText = rows.getJSONObject(i).optString("focus", "");
            long entryCount = Arrays.stream(focusText.split(";")).filter(entry -> !entry.isBlank()).count();
            assertEquals(entryCount, NpcFocus.parseFocus(id, focusText, path).size(), path + " row " + id);
        }
    }
}
