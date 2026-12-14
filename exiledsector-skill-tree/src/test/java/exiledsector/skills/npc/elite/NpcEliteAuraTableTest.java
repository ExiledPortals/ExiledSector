package exiledsector.skills.npc.elite;

import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.data.CsvRows;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.theme.NpcFleetThemes;
import exiledsector.skills.npc.theme.TestFleetThemes;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcEliteAuraTableTest {

    private static final String HULL_ITEMS_PATH = ExiledSector.configPath("hull_items.csv");
    private static final String ITEM_MODIFIERS_PATH = ExiledSector.configPath("item_modifiers.csv");
    private static final String MODIFIER_REFERENCE = "@";
    private static final String AURA_TAG = "aura";

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void aShipWeighsItsDoctrineRowOrTheDefaultAndLeansTowardItsTheme() throws Exception {
        TestFleetThemes.load(game.settings(), new JSONArray("[{\"theme\": \"siege\", \"factions\": \"hegemony:1\", \"fleet_types\": \"patrolLarge:1\"}]"));
        List<String> problems = NpcEliteAuraTable.register(new JSONArray("["
                + "{\"source\": \"default\", \"auras\": \"unique_haste:1\"},"
                + "{\"source\": \"artillery\", \"auras\": \"unique_discipline:2; unique_clarity:1\"},"
                + "{\"source\": \"siege\", \"auras\": \"unique_clarity:1\"},"
                + "{\"source\": \"no_such_source\", \"auras\": \"unique_haste:1\"}]"));

        assertEquals(1, problems.size(), problems.toString());
        assertEquals(Map.of("unique_haste", 1f), NpcEliteAuraTable.weightsFor(null, null));
        assertEquals(Map.of("unique_haste", 1f), NpcEliteAuraTable.weightsFor("brawler", null));
        assertEquals(Map.of("unique_discipline", 2f, "unique_clarity", 1f + NpcEliteAuraTable.THEME_LEAN),
                NpcEliteAuraTable.weightsFor("artillery", "siege"));
        assertEquals(Map.of("unique_haste", 1f, "unique_clarity", NpcEliteAuraTable.THEME_LEAN), NpcEliteAuraTable.weightsFor(null, "siege"));
    }

    @Test
    void theShippedTableNamesOnlyRealDoctrinesThemesAndAuraHullItems() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcFleetThemes.THEME_COLUMN, NpcFleetThemes.DATA_PATH, ProjectFiles.csvRows(NpcFleetThemes.DATA_PATH));
        NpcRoles.load();
        NpcFleetThemes.load();
        JSONArray rows = ProjectFiles.csvRows(NpcEliteAuraTable.DATA_PATH);
        Map<String, String> linesByHullItemId = columnById(HULL_ITEMS_PATH, "lines");
        Map<String, String> tagsByModifierId = columnById(ITEM_MODIFIERS_PATH, "tags");

        List<String> problems = new ArrayList<>(NpcEliteAuraTable.register(rows));
        for (int index = 0; index < rows.length(); index++) {
            String sourceId = rows.getJSONObject(index).getString(NpcEliteAuraTable.SOURCE_COLUMN);
            Map<String, Float> weights = NpcEliteAuraTable.weightsFor(sourceId, null);
            for (String hullItemId : weights.keySet()) {
                String lines = linesByHullItemId.get(hullItemId);
                if (lines == null || CsvRows.entries(lines).stream().noneMatch(line -> isAuraModifier(line, tagsByModifierId))) {
                    problems.add(sourceId + " names " + hullItemId + ", which is not an aura hull item");
                }
            }
        }

        assertEquals(List.of(), problems);
        assertEquals(rows.length(), NpcRoles.all().size() + NpcFleetThemes.all().size() + 1);
    }

    private static boolean isAuraModifier(String line, Map<String, String> tagsByModifierId) {
        String tags = line.startsWith(MODIFIER_REFERENCE) ? tagsByModifierId.get(line.substring(MODIFIER_REFERENCE.length())) : null;
        return tags != null && CsvRows.entries(tags).contains(AURA_TAG);
    }

    private static Map<String, String> columnById(String path, String column) throws Exception {
        Map<String, String> valueById = new HashMap<>();
        JSONArray rows = ProjectFiles.csvRows(path);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            valueById.put(row.optString("id"), row.optString(column));
        }
        return valueById;
    }
}
