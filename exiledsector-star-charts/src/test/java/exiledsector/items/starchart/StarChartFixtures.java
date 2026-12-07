package exiledsector.items.starchart;

import exiledsector.Seeds;
import exiledsector.charts.effect.ChartEffects;
import exiledsector.charts.content.ChartFactions;
import exiledsector.items.HullItemRows;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.ItemNames;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class StarChartFixtures {

    static final String CHART_FACTIONS_PATH = "data/config/exiledSector/chart_factions.csv";
    public static final String TEST_FIXED = "test_fixed_chart";
    public static final String TEST_FIXED_NAME = "Test Fixed Chart";
    public static final String TEST_GATED = "test_gated_chart";
    public static final String TEST_GATED_NAME = "Test Gated Chart";
    public static final int TEST_GATED_MIN_TIER = 4;

    private StarChartFixtures() {
    }

    public static void registerShipped() throws Exception {
        ChartEffects.register();
        ChartFactions.register(HullItemRows.shippedRows(CHART_FACTIONS_PATH));
        ItemModifiers.registerPart(ModifierScope.STAR_CHART, withTestModifiers(HullItemRows.shippedRows(StarChartItems.MODIFIERS_PATH)),
                StarChartItems.MODIFIERS_PATH);
        StarChartImplicits.register(HullItemRows.shippedRows(StarChartImplicits.DATA_PATH));
        StarChartDefinitions.register(withTestCharts(HullItemRows.shippedRows(StarChartDefinitions.DATA_PATH)));
    }

    private static JSONArray withTestModifiers(JSONArray rows) throws JSONException {
        return rows.put(HullItemRows.modifierRow("TEST_SENSOR_RANGE", "prefix", "star_chart", "CHART_SENSOR_RANGE_PERCENT:low=-50/mid=-50/high=-50", ""))
                .put(HullItemRows.modifierRow("TEST_EXTRA_POIS", "suffix", "star_chart", "CHART_EXTRA_POIS:low=4/mid=6/high=6", ""))
                .put(HullItemRows.modifierRow("TEST_GATED_BOSS_SIZE", "prefix", "star_chart", "CHART_BOSS_SIZE_PERCENT:low=200/mid=700/high=700", ""))
                .put(HullItemRows.modifierRow("TEST_GATED_BOSS_SPOILS", "suffix", "star_chart", "CHART_BOSS_SPOILS_PERCENT:low=100/mid=150/high=150", ""));
    }

    private static JSONArray withTestCharts(JSONArray rows) throws JSONException {
        return rows.put(chartRow(TEST_FIXED, "BINARY_FAR", TEST_FIXED_NAME, 1, "@TEST_SENSOR_RANGE; @CHART_FLEET_QUALITY_PERCENT",
                        "@TEST_EXTRA_POIS; @CHART_ITEM_PERCENT"))
                .put(chartRow(TEST_GATED, "TRINARY_2FAR", TEST_GATED_NAME, TEST_GATED_MIN_TIER,
                        "@TEST_GATED_BOSS_SIZE; @CHART_OFFICER_LEVEL_BONUS", "@TEST_GATED_BOSS_SPOILS; @CHART_STAR_CHART_PERCENT"));
    }

    private static JSONObject chartRow(String id, String systemType, String name, int minTier, String prefixes, String suffixes)
            throws JSONException {
        return new JSONObject().put("id", id).put("system_type", systemType).put("name", name).put("icon", "graphics/exiledSector/items/charts/star_chart.png")
                .put("rarity", "1").put("min_tier", String.valueOf(minTier)).put("description", "")
                .put("prefixes", prefixes).put("suffixes", suffixes);
    }

    public static ItemDefinition definition(String definitionId) {
        return ItemDefinitions.get(definitionId);
    }

    public static StarChart chart(String definitionId, long seed, int tier) {
        return (StarChart) ItemData.rolled(ItemDefinitions.get(definitionId), seed, ItemRoll.atTier(tier)).preview();
    }

    public static ItemData withEveryModifier(String definitionId, long seed, int tier) {
        ItemDefinition definition = ItemDefinitions.get(definitionId);
        ItemData rolled = ItemData.rolled(definition, seed, ItemRoll.atTier(tier));
        Random random = Seeds.random(seed);
        List<RolledModifier> explicits = new ArrayList<>(definition.pool().size());
        for (PoolEntry entry : definition.pool()) {
            explicits.add(RolledModifier.roll(entry.modifier(), random));
        }
        return new ItemData(definition.id(), seed, explicits, ItemNames.freeze(definition, seed, explicits), rolled.traits());
    }

    public static StarChart fullChart(String definitionId, long seed, int tier) {
        return (StarChart) withEveryModifier(definitionId, seed, tier).preview();
    }

    public static void clear() throws JSONException {
        StarChartDefinitions.register(new JSONArray());
        StarChartImplicits.register(new JSONArray());
        ItemModifiers.registerPart(ModifierScope.STAR_CHART, new JSONArray(), StarChartItems.MODIFIERS_PATH);
    }

    public static void unregisterCraftingItems() {
        for (StarChartCipher craftingItem : StarChartCipher.values()) {
            CraftingMaterialFamilies.unregister(craftingItem);
        }
        for (Nanoswarm kernel : StarChartCipher.KERNELS_ON_CHARTS) {
            CraftingMaterialFamilies.retract(kernel, ItemType.STAR_CHART);
        }
    }
}
