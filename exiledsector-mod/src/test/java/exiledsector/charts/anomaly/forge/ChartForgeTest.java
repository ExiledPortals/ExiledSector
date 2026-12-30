package exiledsector.charts.anomaly.forge;

import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.TestItemRows;
import exiledsector.items.TestItems;
import exiledsector.items.crafting.ForgeChoice;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.crafting.material.InfusedFeedstock;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.RolledLine;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartForgeTest {

    private static final String RUN_ID = "run1";
    private static final String PLATE = "forge_test_plate";
    private static final String BIOME = "forge_test_biome";
    private static final String BIOME_MODIFIER = "TIMEFLOW_PERCENT_FORGE_TEST_BIOME";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final Map<String, Integer> storedMaterials = new HashMap<>();
    private final CraftingMaterials materials = TestCraftingMaterials.stored(storedMaterials);
    private ForgePrograms.Program excise;
    private ForgePrograms.Program biomeInfuse;

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray().put(new JSONObject().put("id", BIOME_MODIFIER).put("affix", "prefix").put("scopes", "hull_item")
                .put("lines", "TIMEFLOW_PERCENT:3:5").put("name", "Chronal")));
        BiomeModifiers.register(new JSONArray().put(new JSONObject().put("modifier", BIOME_MODIFIER).put("biome", BIOME).put("item", "armor_plating")));
        TestItemRows.register(new JSONArray().put(HullItemRows.row(PLATE, "armor_plating", "FLUX_CAPACITY_MULT:4:6; HULL_MULT:4:6", "ARMOR_PERCENT:6:9")));
        ForgePrograms.register(new JSONArray()
                .put(program("excise", "hull_item", 20, 0))
                .put(program("biome_infuse", "hull_item", 0, 30))
                .put(program("graft", "subroutine", 20, 0))
                .put(program("twice_corrupt", "hull_item;subroutine", 10, 0)));
        excise = ForgePrograms.byId("excise");
        biomeInfuse = ForgePrograms.byId("biome_infuse");
    }

    private static JSONObject program(String id, String itemTypes, int feedstock, int infusedFeedstockEach) throws Exception {
        return new JSONObject().put("id", id).put("item_types", itemTypes).put("feedstock", Integer.toString(feedstock))
                .put("infused_feedstock_each", Integer.toString(infusedFeedstockEach));
    }

    private static ChartRun liveForgeRun(List<ForgePrograms.Program> programs, int runs, String infusionBiome) {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(1, "pirates", "boss", 3, 2, List.of(DerelictForge.ANOMALY_ID)));
        run.recordArrival();
        ForgeStates.record(ForgeStates.of(run, ForgeSite.DERELICT_FORGE), programs, runs, infusionBiome);
        ChartRuns.store(run);
        return run;
    }

    private static ChartRun liveForgeRun(List<ForgePrograms.Program> programs, int runs) {
        return liveForgeRun(programs, runs, null);
    }

    private void owns(int feedstock, int infusedFeedstockEach) {
        storedMaterials.put(ChartForge.FEEDSTOCK_ITEM_ID, feedstock);
        for (InfusedFeedstock infused : InfusedFeedstock.values()) {
            storedMaterials.put(infused.itemId(), infusedFeedstockEach);
        }
    }

    private static Item plate() {
        return TestItems.withLines("plate", PLATE, 1L, List.of(new RolledLine("FLUX_CAPACITY_MULT", 5f), new RolledLine("ARMOR_PERCENT", 7f)));
    }

    @Test
    void biomeInfusionNeedsEveryInfusedFeedstockAndRefusesWhatAbyssalInfusionRefuses() {
        ChartRun run = liveForgeRun(List.of(biomeInfuse), 2, BIOME);
        owns(0, 30);
        storedMaterials.put(InfusedFeedstock.PHASE.itemId(), 29);

        assertSame(ChartForge.COST, ChartForge.verdict(run, ForgeSite.DERELICT_FORGE, biomeInfuse, plate(), materials));
        storedMaterials.put(InfusedFeedstock.PHASE.itemId(), 30);
        Item item = plate();
        assertTrue(ChartForge.verdict(run, ForgeSite.DERELICT_FORGE, biomeInfuse, item, materials).allowed());
        assertNotNull(ChartForge.run(run, ForgeSite.DERELICT_FORGE, biomeInfuse, item, ForgeChoice.WHOLE_ITEM, materials, new Random(1L)));
        assertEquals("ui.forge.refused.biome_infuse.present", ChartForge.verdict(run, ForgeSite.DERELICT_FORGE, biomeInfuse, item, materials).refusalKey());
    }
}
