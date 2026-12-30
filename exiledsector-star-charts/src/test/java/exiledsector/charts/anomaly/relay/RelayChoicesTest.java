package exiledsector.charts.anomaly.relay;

import exiledsector.ExiledSector;
import exiledsector.TestCsv;
import exiledsector.charts.ChartIds;
import exiledsector.charts.ChartTables;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.officer.reward.CraftingTier;
import exiledsector.charts.officer.reward.OfficerRewardTable;
import exiledsector.charts.officer.reward.RewardContext;
import exiledsector.charts.officer.reward.RewardGroup;
import exiledsector.charts.officer.reward.RewardKind;
import exiledsector.charts.officer.scar.ScarTable;
import exiledsector.charts.run.ChartRun;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.loot.Loot;
import exiledsector.loot.LootMultipliers;
import exiledsector.modifiers.ModifierSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelayChoicesTest {
    private static final String SCARS_PATH = ExiledSector.configPath("atlas_officer_scars.csv");
    private static final String BRIDGE = "test_bridge";

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.load("id", OfficerRewardTable.PATH, ChartTables.csvRows(OfficerRewardTable.PATH), OfficerRewardTable::load);
        StarChartCipher.registerAll();
        TestCsv.load("item", CraftingDrops.DATA_PATH, ChartTables.csvRows(CraftingDrops.DATA_PATH), CraftingDrops::load);
        TestCsv.load("id", SCARS_PATH, ChartTables.csvRows(SCARS_PATH), ScarTable::load);
    }

    private static RewardContext context() {
        return new RewardContext(5, null, null, biomeId -> false, definition -> true, itemId -> true, LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(5)));
    }

    private static ChartRun wokenRun(String runId, RelayKind... woken) {
        ChartRun run = new ChartRun(runId, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(4, "pirates", "boss", 3, 2, List.of(RelayNetwork.ANOMALY_ID)));
        run.recordArrival();
        for (RelayKind kind : woken) {
            RelayStates.add(run, RelaySlot.of(kind), RelayStates.WOKEN);
        }
        return run;
    }

    @Test
    void theBossDropsAnItemOfEachPickedGroupAsAnOfficerRewardOfThatGroupDrops() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition(BRIDGE, ItemKind.BRIDGE)
                .prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 4f, 6f, 1f)).build()));
        ChartRun run = wokenRun("run1");
        List<RelayChoice> picks = List.of(new RelayChoice(RewardGroup.LOW_CRAFTING, "kited", List.of()), new RelayChoice(RewardGroup.FEEDSTOCK, "rammed", List.of()),
                new RelayChoice(RewardGroup.HULL_ITEM, "overloaded", List.of()));

        Loot loot = RelayBossReward.bossReward(picks, context(), run.tier(), RelayTuning.of(run), new Random(7L));

        assertEquals(loot.materials(), RelayBossReward.bossReward(picks, context(), run.tier(), RelayTuning.of(run), new Random(7L)).materials());
        assertEquals(2, loot.materials().size());
        assertTrue(loot.materials().keySet().stream().anyMatch(itemId -> OfficerRewardTable.categoryOf(itemId) == RewardKind.CRAFTING_ITEM
                && OfficerRewardTable.tierOf(itemId) == CraftingTier.LOW), loot.materials().toString());
        assertTrue(loot.materials().keySet().stream().anyMatch(itemId -> OfficerRewardTable.categoryOf(itemId) == RewardKind.FEEDSTOCK),
                loot.materials().toString());
        assertTrue(loot.materials().values().stream().allMatch(count -> count >= 1));
        assertEquals(List.of(BRIDGE), loot.items().stream().map(ItemData::definitionId).toList());
    }
}
