package exiledsector.charts.content;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartColonyItemsTest {

    private static final int PICKS = 5000;

    private static JSONObject row(String id, String value) throws Exception {
        return new JSONObject().put("id", id).put("value", value);
    }

    static void use(SettingsAPI settings, JSONArray rows, String... loadedItemIds) {
        TestCsv.serve(settings, ChartColonyItems.ID_COLUMN, ChartColonyItems.PATH, rows);
        for (String itemId : loadedItemIds) {
            when(settings.getSpecialItemSpec(itemId)).thenReturn(mock(SpecialItemSpecAPI.class));
        }
        ChartColonyItems.load();
    }

    private static void use(JSONArray rows, String... loadedItemIds) {
        try (TestGame game = TestGame.open()) {
            use(game.settings(), rows, loadedItemIds);
        }
    }

    static int firstColonyItemTier() {
        for (int tier = ChartTiers.LOWEST_TIER; tier <= ChartTiers.HIGHEST_TIER; tier++) {
            if (ChartTiers.colonyItemChance(tier) > 0f) {
                return tier;
            }
        }
        return 0;
    }

    private static float ceiling() {
        return ChartColonyItems.chance(1f, 1_000_000f);
    }

    private static Set<String> pickedItems() {
        Set<String> picked = new HashSet<>();
        Random random = new Random(1L);
        for (int i = 0; i < PICKS; i++) {
            picked.add(ChartColonyItems.pick(random));
        }
        return picked;
    }

    @Test
    void theShippedTableParsesWithItsCeilingAndVanillaWeights() throws Exception {
        JSONArray rows = ChartTables.csvRows(ChartColonyItems.PATH);
        try (TestGame game = TestGame.open()) {
            when(game.settings().getSpecialItemSpec(anyString())).thenReturn(mock(SpecialItemSpecAPI.class));
            use(game.settings(), rows);
        }

        Set<String> shippedItems = new HashSet<>();
        float shippedCeiling = ChartColonyItems.DEFAULT_CEILING;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            if (ChartColonyItems.CEILING_ID.equals(row.getString(ChartColonyItems.ID_COLUMN))) {
                shippedCeiling = (float) row.getDouble("value");
            } else {
                shippedItems.add(row.getString(ChartColonyItems.ID_COLUMN));
            }
        }
        assertEquals(shippedCeiling, ceiling(), 1e-6f);
        assertEquals(shippedItems, pickedItems());
    }

    @Test
    void badRowsAreSkippedAndABadCeilingFallsBackToTheDefault() throws Exception {
        use(new JSONArray().put(row("ceiling", "2")).put(row("synchrotron", "0")).put(row("missing_item", "10")).put(row("mantle_bore", "10")),
                "synchrotron", "mantle_bore");

        assertEquals(ChartColonyItems.DEFAULT_CEILING, ceiling(), 1e-6f);
        assertEquals(Set.of("mantle_bore"), pickedItems());
    }

    @Test
    void aCeilingOfOneWouldMakeAnItemCertainSoItIsRefused() throws Exception {
        use(new JSONArray().put(row("ceiling", "1")));

        assertEquals(ChartColonyItems.DEFAULT_CEILING, ceiling(), 1e-6f);
    }

    @Test
    void theSoftCeilingKeepsSmallChancesAndNeverReachesTheCeiling() throws Exception {
        use(new JSONArray().put(row("ceiling", "0.25")));

        assertEquals(0f, ChartColonyItems.chance(0f, 100f));
        assertEquals(0f, ChartColonyItems.chance(0.02f, 0f));
        assertEquals(0.01f, ChartColonyItems.chance(0.01f, 1f), 0.0003f);
        assertTrue(ChartColonyItems.chance(0.04f, 2f) > ChartColonyItems.chance(0.04f, 1f));
        assertTrue(ChartColonyItems.chance(0.04f, 1000f) <= 0.25f);
        assertTrue(ChartColonyItems.chance(0.04f, 4f) < 0.16f);
    }

    @Test
    void theColonyItemSuffixIsOnlyRollableFromTheFirstTierWithAChance() throws Exception {
        ChartTiers.register(ChartTables.csvRows(ChartTiers.PATH));
        int firstTier = firstColonyItemTier();

        assertTrue(firstTier > 1);
        assertEquals(0f, ChartTiers.colonyItemChance(firstTier - 1));
        assertTrue(ChartTiers.colonyItemChance(ChartTiers.HIGHEST_DROP_TIER) > ChartTiers.colonyItemChance(firstTier));
        String chartModifiers = Files.readString(exiledsector.ProjectFiles.projectRoot().resolve("data/config/exiledSector/star_chart_modifiers.csv"),
                StandardCharsets.UTF_8);
        int listed = 0;
        for (String row : chartModifiers.split("\n")) {
            if (row.startsWith("CHART_COLONY_ITEM_PERCENT,")) {
                ModifierLine line = ModifierLine.parse(row.split(",")[3]).line();
                assertFalse(line.rollsAtTier(firstTier - 1), row);
                assertTrue(line.rollsAtTier(firstTier), row);
                listed++;
            }
        }
        assertEquals(1, listed);
        String chartPools = Files.readString(exiledsector.ProjectFiles.projectRoot().resolve("data/config/exiledSector/star_charts.csv"),
                StandardCharsets.UTF_8);
        assertTrue(chartPools.matches("(?s).*@CHART_COLONY_ITEM_PERCENT:[0-9.]+[;,\"].*"), "the colony item suffix rolls from its tier groups, with no tier gate");
    }
}
