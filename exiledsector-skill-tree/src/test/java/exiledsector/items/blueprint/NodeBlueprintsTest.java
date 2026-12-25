package exiledsector.items.blueprint;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.impl.campaign.submarkets.BaseSubmarketPlugin;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.i18n.Translation;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NodeBlueprintsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        game.global().when(Global::getSoundPlayer).thenReturn(mock(SoundPlayerAPI.class));
        when(game.settings().getColor(anyString())).thenReturn(Color.WHITE);
    }

    private static SkillType blueprintNode(String id, UnlockCondition... conditions) {
        SkillType type = TestTrees.registered(TestTrees.type(id, SkillTier.NOTABLE).unlockConditions(List.of(conditions)).build());
        TestTrees.node(id + "_node", type);
        return type;
    }

    private static NodeBlueprintItemPlugin plugin(String blueprintId) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(NodeBlueprints.item(blueprintId));
        NodeBlueprintItemPlugin plugin = new NodeBlueprintItemPlugin();
        plugin.init(stack);
        return plugin;
    }

    @Test
    void aLearnedBlueprintIsKnownAndOthersAreNot() {
        NodeBlueprints.learn("rationing");

        assertTrue(NodeBlueprints.isKnown("rationing"));
        assertFalse(NodeBlueprints.isKnown("telemetry_uplink"));
    }

    @Test
    void dropsOnlyRollNodeBlueprintsThePlayerHasNotLearned() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        blueprintNode("escort", UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        blueprintNode("telemetry_uplink", UnlockCondition.blueprint(BlueprintCategory.NODE, "telemetry_uplink"));
        NodeBlueprints.learn("rationing");

        for (int seed = 0; seed < 20; seed++) {
            assertEquals("telemetry_uplink", NodeBlueprints.pickUnknown(new Random(seed)));
        }
        NodeBlueprints.learn("telemetry_uplink");
        assertNull(NodeBlueprints.pickUnknown(new Random(0)));
    }

    @Test
    void noBlueprintDropsWhileTheSkillTreeIsSwitchedOff() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        SkillTreeSetting.setEnabledForTests(false);

        assertNull(NodeBlueprints.pickUnknown(new Random(0)));
    }

    @Test
    void rightClickingAnUnknownBlueprintLearnsItAndUsesItUp() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        NodeBlueprintItemPlugin blueprint = plugin("rationing");

        assertTrue(blueprint.hasRightClickAction());
        assertTrue(blueprint.shouldRemoveOnRightClickAction());
        blueprint.performRightClickAction();

        assertTrue(NodeBlueprints.isKnown("rationing"));
        assertFalse(blueprint.shouldRemoveOnRightClickAction());
    }

    @Test
    void aBlueprintForAMissingNodeCannotBeLearned() {
        NodeBlueprintItemPlugin blueprint = plugin("removed_node");

        assertFalse(blueprint.hasRightClickAction());
        blueprint.performRightClickAction();

        assertFalse(NodeBlueprints.isKnown("removed_node"));
    }

    @Test
    void aRestockedMilitaryMarketReplacesItsOldBlueprintListingWithAnUnknownOne() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        blueprintNode("telemetry_uplink", UnlockCondition.blueprint(BlueprintCategory.NODE, "telemetry_uplink"));
        NodeBlueprints.learn("rationing");
        CargoStackAPI oldListing = specialStack(NodeBlueprints.marketListing("rationing"), 1f);
        SubmarketAPI military = restockedSubmarket(Submarkets.GENERIC_MILITARY, oldListing);
        game.clock();
        Random alwaysLists = mock(Random.class);
        when(alwaysLists.nextFloat()).thenReturn(0f);

        new NodeBlueprintStock(alwaysLists).reportSubmarketCargoAndShipsUpdated(military);

        CargoAPI cargo = military.getCargo();
        verify(cargo).removeStack(oldListing);
        verify(cargo).addSpecial(NodeBlueprints.marketListing("telemetry_uplink"), 1f);
    }

    @Test
    void aRestockKeepsBlueprintsThePlayerSoldToTheMarket() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        CargoStackAPI soldByPlayer = specialStack(NodeBlueprints.item("rationing"), 1f);
        SubmarketAPI military = restockedSubmarket(Submarkets.GENERIC_MILITARY, soldByPlayer);
        game.clock();

        new NodeBlueprintStock(new Random(0)).reportSubmarketCargoAndShipsUpdated(military);

        verify(military.getCargo(), never()).removeStack(soldByPlayer);
    }

    @Test
    void aBoughtBlueprintListingBecomesAnOrdinaryBlueprintInThePlayersCargo() {
        CargoStackAPI bought = specialStack(NodeBlueprints.marketListing("rationing"), 2f);
        CargoStackAPI owned = specialStack(NodeBlueprints.item("rationing"), 1f);
        CargoAPI playerCargo = mock(CargoAPI.class);
        when(playerCargo.getStacksCopy()).thenReturn(List.of(bought, owned));

        NodeBlueprintStock.unlistBought(playerCargo);

        verify(playerCargo).removeStack(bought);
        verify(playerCargo, never()).removeStack(owned);
        verify(playerCargo).addSpecial(NodeBlueprints.item("rationing"), 2f);
    }

    @Test
    void closingAMarketConvertsListingsMovedIntoItsStorage() {
        CargoStackAPI bought = specialStack(NodeBlueprints.marketListing("rationing"), 1f);
        CargoAPI storage = cargoWith(bought);
        MarketAPI market = marketWithStorage(storage);

        new NodeBlueprintStock(new Random(0)).reportPlayerClosedMarket(market);

        verify(storage).removeStack(bought);
        verify(storage).addSpecial(NodeBlueprints.item("rationing"), 1f);
    }

    @Test
    void loadingConvertsListingsLeftInAnyStorage() {
        CargoStackAPI bought = specialStack(NodeBlueprints.marketListing("rationing"), 3f);
        CargoAPI storage = cargoWith(bought);
        MarketAPI market = marketWithStorage(storage);
        EconomyAPI economy = mock(EconomyAPI.class);
        when(economy.getMarketsCopy()).thenReturn(List.of(market));
        when(game.sector().getEconomy()).thenReturn(economy);

        NodeBlueprintStock.unlistHeld(game.sector());

        verify(storage).removeStack(bought);
        verify(storage).addSpecial(NodeBlueprints.item("rationing"), 3f);
    }

    private static CargoAPI cargoWith(CargoStackAPI... stacks) {
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getStacksCopy()).thenReturn(List.of(stacks));
        return cargo;
    }

    private static MarketAPI marketWithStorage(CargoAPI storage) {
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        when(submarket.getSpecId()).thenReturn(Submarkets.SUBMARKET_STORAGE);
        when(submarket.getCargoNullOk()).thenReturn(storage);
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSubmarketsCopy()).thenReturn(List.of(submarket));
        return market;
    }
    private static CargoStackAPI specialStack(SpecialItemData special, float size) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.isSpecialStack()).thenReturn(true);
        when(stack.getSpecialDataIfSpecial()).thenReturn(special);
        when(stack.getSize()).thenReturn(size);
        return stack;
    }

    @Test
    void anOpenMarketNeverListsBlueprints() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        SubmarketAPI open = restockedSubmarket(Submarkets.SUBMARKET_OPEN);

        new NodeBlueprintStock(new Random(0)).reportSubmarketCargoAndShipsUpdated(open);

        verify(open.getCargo(), never()).addSpecial(any(SpecialItemData.class), anyFloat());
    }

    @Test
    void theCodexEntryListsEveryNodeABlueprintCanCarryWithoutATitle() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        blueprintNode("escort", UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package"));
        SpecialItemSpecAPI blueprintSpec = mock(SpecialItemSpecAPI.class);
        when(blueprintSpec.getName()).thenReturn("Node Blueprint");
        when(game.settings().getSpecialItemSpec(NodeBlueprints.ITEM_ID)).thenReturn(blueprintSpec);
        NodeBlueprintItemPlugin codexBlueprint = new NodeBlueprintItemPlugin();
        codexBlueprint.setId(NodeBlueprints.ITEM_ID);
        CargoStackAPI codexStack = mock(CargoStackAPI.class);
        when(codexStack.getSpecialDataIfSpecial()).thenReturn(NodeBlueprints.item(null));
        codexBlueprint.init(codexStack);
        TooltipMakerAPI tooltip = mock(TooltipMakerAPI.class);

        Global.CODEX_TOOLTIP_MODE = true;
        try {
            codexBlueprint.createTooltip(tooltip, false, null, null);
        } finally {
            Global.CODEX_TOOLTIP_MODE = false;
        }

        verify(tooltip, never()).addTitle(anyString());
        verify(tooltip).addSectionHeading(eq(Translation.text("nodeBlueprint.codex.nodes")), any(Alignment.class), anyFloat());
        verify(tooltip).addPara(eq("%s"), anyFloat(), any(Color.class), any(Color.class), eq("rationing name"));
        verify(tooltip).addPara(eq("%s"), anyFloat(), any(Color.class), any(Color.class), eq(Translation.text("nodeBlueprint.tooltip.learn")));
        verify(tooltip, never()).addPara(eq("%s"), anyFloat(), any(Color.class), any(Color.class), eq("escort name"));
    }

    private static SubmarketAPI restockedSubmarket(String specId, CargoStackAPI... stacks) {
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        MemoryAPI marketMemory = new Memory();
        when(market.getMemoryWithoutUpdate()).thenReturn(marketMemory);
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getStacksCopy()).thenReturn(List.of(stacks));
        BaseSubmarketPlugin plugin = mock(BaseSubmarketPlugin.class);
        when(plugin.getSinceSWUpdate()).thenReturn(0f);
        when(submarket.getSpecId()).thenReturn(specId);
        when(submarket.getMarket()).thenReturn(market);
        when(submarket.getCargo()).thenReturn(cargo);
        when(submarket.getPlugin()).thenReturn(plugin);
        return submarket;
    }
}
