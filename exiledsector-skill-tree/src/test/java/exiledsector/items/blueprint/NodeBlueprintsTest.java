package exiledsector.items.blueprint;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.impl.campaign.submarkets.BaseSubmarketPlugin;
import exiledsector.MockSector;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.UnlockCondition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(ClearedSkillTreeExtension.class)
class NodeBlueprintsTest {

    private MockSector mockSector;
    private final Map<String, Object> sectorValues = new HashMap<>();

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
        MemoryAPI sectorMemory = memory(sectorValues);
        when(mockSector.sector.getMemoryWithoutUpdate()).thenReturn(sectorMemory);
        SoundPlayerAPI soundPlayer = mock(SoundPlayerAPI.class);
        mockSector.global.when(Global::getSoundPlayer).thenReturn(soundPlayer);
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.getColor(anyString())).thenReturn(Color.WHITE);
        mockSector.global.when(Global::getSettings).thenReturn(settings);
        SkillTreeSetting.setEnabledForTests(true);
    }

    @AfterEach
    void tearDown() {
        SkillTreeSetting.setEnabledForTests(true);
        mockSector.close();
    }

    private static MemoryAPI memory(Map<String, Object> values) {
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.getBoolean(anyString())).thenAnswer(call -> Boolean.TRUE.equals(values.get(call.<String>getArgument(0))));
        when(memory.contains(anyString())).thenAnswer(call -> values.containsKey(call.<String>getArgument(0)));
        when(memory.getLong(anyString())).thenAnswer(call -> (Long) values.get(call.<String>getArgument(0)));
        doAnswer(call -> values.put(call.getArgument(0), call.getArgument(1))).when(memory).set(anyString(), any());
        return memory;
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
        CargoStackAPI oldListing = mock(CargoStackAPI.class);
        when(oldListing.isSpecialStack()).thenReturn(true);
        when(oldListing.getSpecialDataIfSpecial()).thenReturn(NodeBlueprints.item("rationing"));
        SubmarketAPI military = restockedSubmarket(Submarkets.GENERIC_MILITARY, oldListing);
        CampaignClockAPI clock = mock(CampaignClockAPI.class);
        when(mockSector.sector.getClock()).thenReturn(clock);
        Random alwaysLists = mock(Random.class);
        when(alwaysLists.nextFloat()).thenReturn(0f);

        new NodeBlueprintStock(alwaysLists).reportSubmarketCargoAndShipsUpdated(military);

        CargoAPI cargo = military.getCargo();
        verify(cargo).removeStack(oldListing);
        verify(cargo).addSpecial(NodeBlueprints.item("telemetry_uplink"), 1f);
    }

    @Test
    void anOpenMarketNeverListsBlueprints() {
        blueprintNode("rationing", UnlockCondition.blueprint(BlueprintCategory.NODE, "rationing"));
        SubmarketAPI open = restockedSubmarket(Submarkets.SUBMARKET_OPEN);

        new NodeBlueprintStock(new Random(0)).reportSubmarketCargoAndShipsUpdated(open);

        verify(open.getCargo(), never()).addSpecial(any(SpecialItemData.class), anyFloat());
    }

    private static SubmarketAPI restockedSubmarket(String specId, CargoStackAPI... stacks) {
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        MemoryAPI marketMemory = memory(new HashMap<>());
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
