package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.TestCsv;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.drop.ItemChances;
import exiledsector.skills.skilleffect.logistics.FoundItemQuantity;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CraftingLootSourceTest {

    private static final String AUGMENTATION = Nanoswarm.AUGMENTATION.itemId();
    private static final String BEAM_INHIBITOR = CraftingInhibitor.BEAM.itemId();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("drop", BattleLootRates.CRAFTING_ITEM_RATE).put("per_100_dp", "1").put("curve", "linear")
                        .put("difficulty_scaling", "0"))
                .put(new JSONObject().put("drop", BattleLootRates.FEEDSTOCK_RATE).put("per_100_dp", "5").put("curve", "linear")
                        .put("difficulty_scaling", "1"))
                .put(new JSONObject().put("drop", "hull_item").put("per_100_dp", "5").put("curve", "linear")));
        BattleLootRates.load();
        TestCsv.serve(game.settings(), "item", CraftingDrops.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("item", AUGMENTATION).put("weight", "1").put("chart_only", "false"))
                .put(new JSONObject().put("item", BEAM_INHIBITOR).put("weight", "50").put("chart_only", "true")));
        CraftingDrops.load();
    }

    @Test
    void aFeedstockOnlyFleetDropsBaseFeedstockAndNoMaterials() {
        List<FleetLoss> regular = List.of(new FleetLoss(600f, 3f, 0f, FleetLootRules.LEVEL_SCALED, 1f));
        List<FleetLoss> feedstockOnly = List.of(new FleetLoss(600f, 3f, 0f, FleetLootRules.FEEDSTOCK_ONLY, 1f));

        assertEquals(3f * CraftingLootSource.feedstock(feedstockOnly), CraftingLootSource.feedstock(regular), 1e-4f);
        assertEquals(Map.of(AUGMENTATION, 3), CraftingLootSource.rollCraftingItems(regular, OutsideChartShare.current(), new Random(1L)));
        assertTrue(CraftingLootSource.rollCraftingItems(feedstockOnly, OutsideChartShare.current(), new Random(1L)).isEmpty());
    }

    @Test
    void aLinearCraftingRateWithoutDifficultyScalingIgnoresBattleDifficultyAndSize() {
        List<FleetLoss> hardBattle = List.of(new FleetLoss(10000f, 3f, 0f, FleetLootRules.LEVEL_SCALED, 1f));

        assertEquals(Map.of(AUGMENTATION, 100), CraftingLootSource.rollCraftingItems(hardBattle, 1f, new Random(1L)));
    }

    @Test
    void battleFeedstockScalesWithDeploymentPointsAndTheCappedDifficulty() {
        assertEquals(15f, CraftingLootSource.feedstock(List.of(new FleetLoss(300f, 1f, 0f, FleetLootRules.LEVEL_SCALED, 1f))), 1e-4f);
        assertEquals(30f, CraftingLootSource.feedstock(List.of(new FleetLoss(300f, 2f, 0f, FleetLootRules.LEVEL_SCALED, 1f))), 1e-4f);
        assertEquals(22.5f, CraftingLootSource.feedstock(List.of(new FleetLoss(300f, 1f, 0f, FleetLootRules.LEVEL_SCALED, 1.5f))), 1e-4f);
        float pastTheCap = BattleLootRates.DIFFICULTY_CAP + 2f;
        assertEquals(500f * BattleLootRates.DIFFICULTY_CAP,
                CraftingLootSource.feedstock(List.of(new FleetLoss(10000f, pastTheCap, 0f, FleetLootRules.LEVEL_SCALED, 1f))), 1e-4f);
    }

    @Test
    void theChartsFeedstockQuantityAndThePlayersFoundFeedstockQuantityAddIntoOnePercent() {
        LootMultipliers chartFeedstock = new LootMultipliers(ItemChances.BASE.plusPercent(DropType.FEEDSTOCK, 50f), CraftingDrops.BASE_RARITY);
        List<FleetLoss> chartFleet = List.of(new FleetLoss(100f, 1f, 0f, FleetLootRules.ownLedger(chartFeedstock), 1f));
        List<FleetLoss> stationFleet = List.of(new FleetLoss(100f, 3f, 0f, FleetLootRules.FEEDSTOCK_ONLY, 1f));

        try (MockedStatic<FoundItemQuantity> found = Mockito.mockStatic(FoundItemQuantity.class)) {
            found.when(() -> FoundItemQuantity.nodePercent(DropType.FEEDSTOCK)).thenReturn(50f);

            assertEquals(10f, CraftingLootSource.feedstock(chartFleet), 1e-4f);
            assertEquals(7.5f, CraftingLootSource.feedstock(stationFleet), 1e-4f);
        }
    }

    @Test
    void battleCraftingItemsReadThePlayersFoundCraftingItemQuantity() {
        List<FleetLoss> hardBattle = List.of(new FleetLoss(10000f, 3f, 0f, FleetLootRules.LEVEL_SCALED, 1f));

        try (MockedStatic<FoundItemQuantity> found = Mockito.mockStatic(FoundItemQuantity.class)) {
            found.when(() -> FoundItemQuantity.nodePercent(DropType.CRAFTING_ITEM)).thenReturn(150f);

            assertEquals(Map.of(AUGMENTATION, 250), CraftingLootSource.rollCraftingItems(hardBattle, 1f, new Random(1L)));
        }
    }

    @Test
    void thePlayersItemQuantityRaisesBattleFeedstockAndCraftingItemsWithTheirOwnStats() {
        List<FleetLoss> hardBattle = List.of(new FleetLoss(10000f, 3f, 0f, FleetLootRules.LEVEL_SCALED, 1f));
        List<FleetLoss> fleet = List.of(new FleetLoss(100f, 1f, 0f, FleetLootRules.LEVEL_SCALED, 1f));

        try (MockedStatic<FoundItemQuantity> found = Mockito.mockStatic(FoundItemQuantity.class)) {
            found.when(() -> FoundItemQuantity.nodePercent(DropType.ITEM)).thenReturn(50f);
            found.when(() -> FoundItemQuantity.nodePercent(DropType.CRAFTING_ITEM)).thenReturn(50f);
            found.when(() -> FoundItemQuantity.nodePercent(DropType.FEEDSTOCK)).thenReturn(10f);

            assertEquals(Map.of(AUGMENTATION, 200), CraftingLootSource.rollCraftingItems(hardBattle, 1f, new Random(1L)));
            assertEquals(8f, CraftingLootSource.feedstock(fleet), 1e-4f);
        }
    }

    @Test
    void aBattleDropsItsFeedstockButNoCraftingItemsWhileNoSwitchedOnFeatureHasItemsTheyWorkOn() {
        FleetMemberAPI lost = TestMember.member().deploymentPoints(10000f).build();
        CampaignFleetAPI enemy = TestFleet.of(lost);
        BattleLoot battle = new BattleLoot(new Random(1L), new Random(2L));
        battle.losses().record(new BattleEngagement(member -> enemy, 3f, 10000f, List.of(lost)), fleet -> FleetLootRules.LEVEL_SCALED);
        CargoAPI loot = mock(CargoAPI.class);

        CraftingLootSource.INSTANCE.addEncounterLoot(battle, loot);

        verify(loot).addSpecial(argThat(data -> data != null && ItemDisassembly.FEEDSTOCK_ITEM_ID.equals(data.getId())), anyFloat());
        verify(loot, never()).addSpecial(argThat(data -> data != null && AUGMENTATION.equals(data.getId())), anyFloat());
    }

    @Test
    void aFleetWhoseLootIsSpentDropsNoFeedstockOrMaterials() {
        List<FleetLoss> spent = List.of(new FleetLoss(200f, 3f, 0f, FleetLootRules.SPENT, 1f));

        assertEquals(0f, CraftingLootSource.feedstock(spent), 1e-6f);
        assertTrue(CraftingLootSource.rollCraftingItems(spent, OutsideChartShare.current(), new Random(1L)).isEmpty());
    }

    @Test
    void aFleetWhoseSourceRollsItsMaterialsDropsNothingHere() {
        List<FleetLoss> ownLedger = List.of(new FleetLoss(300f, 1f, 0f, FleetLootRules.ownLedger(LootMultipliers.NONE), 1f));

        assertTrue(CraftingLootSource.rollCraftingItems(ownLedger, OutsideChartShare.current(), new Random(1L)).isEmpty());
    }
}
