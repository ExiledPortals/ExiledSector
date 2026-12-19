package exiledsector.items;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.impl.campaign.intel.misc.GateHaulerIntel;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.loot.DropType;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemUnlockTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final List<StarSystemAPI> systems = new ArrayList<>();
    private SectorAPI sector;
    private IntelManagerAPI intel;
    private MutableCharacterStatsAPI player;

    @BeforeEach
    void setUp() throws Exception {
        sector = game.sector();
        intel = game.intelManager();
        when(sector.getStarSystems()).thenReturn(systems);
        player = mock(MutableCharacterStatsAPI.class);
        when(player.getLevel()).thenReturn(HullItemDropSetting.DEFAULT_UNLOCK_LEVEL);
        when(sector.getPlayerStats()).thenReturn(player);
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("basic", "bridge", "HULL_MULT:4:6"))
                .put(HullItemRows.uniqueRow("open_unique", "crew_quarters", "HULL_MULT:4:6"))
                .put(HullItemRows.uniqueRow("vambrace", "bridge", "HULL_MULT:4:6").put("unlock", "found_onslaught_mk1"))
                .put(HullItemRows.uniqueRow("coil", "bridge", "HULL_MULT:4:6").put("unlock", "found_gate_hauler"))
                .put(HullItemRows.uniqueRow("circuit", "bridge", "HULL_MULT:4:6").put("unlock", "found_planetkiller"))
                .put(HullItemRows.uniqueRow("survivor", "bridge", "HULL_MULT:4:6").put("unlock", "defeated_ziggurat"))
                .put(HullItemRows.uniqueRow("mystery", "bridge", "HULL_MULT:4:6").put("unlock", "found_something_else")));
    }

    private void unlockHullItemsAtLevel(int level) {
        game.luna().set(HullItemDropSetting.UNLOCK_LEVEL_FIELD_ID, level);
        HullItemDropSetting.reloadSettings();
    }

    private boolean canDrop(String id) {
        return ItemUnlock.canDrop(ItemDefinitions.get(id), sector);
    }

    @Test
    void hullItemDropsOpenFromPlayerLevelOneUnlessTheSkillTreeIsSwitchedOff() {
        assertFalse(HullItemDropSetting.hullItemDropsOpen(0));
        assertTrue(HullItemDropSetting.hullItemDropsOpen(1));
        assertFalse(HullItemDropSetting.hullItemDropsOpen((SectorAPI) null));

        SkillTreeSetting.setEnabledForTests(false);
        assertFalse(HullItemDropSetting.hullItemDropsOpen(50));
    }

    @Test
    void theDropLevelSettingMovesTheGate() {
        unlockHullItemsAtLevel(5);
        assertFalse(HullItemDropSetting.hullItemDropsOpen(4));
        assertTrue(HullItemDropSetting.hullItemDropsOpen(5));
    }

    @Test
    void theOneDropLevelGatesEveryHullItemTypeWithUniqueSubroutinesIncluded() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.uniqueRow("open_unique", "crew_quarters", "HULL_MULT:4:6"))
                .put(ItemFixtures.subroutineRow("unique_subroutine", SubroutineKind.UNIQUE).put("unique", "true")));
        unlockHullItemsAtLevel(5);

        when(player.getLevel()).thenReturn(4);
        for (HullItemType hullItemType : HullItemType.values()) {
            assertFalse(ItemTypes.supportOf(hullItemType).available(sector), hullItemType.name());
            assertEquals(5, ItemTypes.supportOf(hullItemType).uniqueMinPlayerLevel(), hullItemType.name());
        }
        assertFalse(ItemUnlock.hullItemsAvailable(sector));
        assertFalse(DropType.SUBROUTINE.canDrop(sector));
        assertFalse(DropType.DOCTRINE_ARCHIVE.canDrop(sector));
        assertFalse(canDrop("open_unique"));
        assertFalse(canDrop("unique_subroutine"));

        when(player.getLevel()).thenReturn(5);
        for (HullItemType hullItemType : HullItemType.values()) {
            assertTrue(ItemTypes.supportOf(hullItemType).available(sector), hullItemType.name());
        }
        assertTrue(ItemUnlock.hullItemsAvailable(sector));
        assertTrue(canDrop("open_unique"));
        assertTrue(canDrop("unique_subroutine"));
    }

    @Test
    void uniqueSubroutinesDropFromLevelOneByDefaultLikeEveryOtherHullItem() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.uniqueRow("open_unique", "crew_quarters", "HULL_MULT:4:6"))
                .put(HullItemRows.row("basic", "bridge", "HULL_MULT:4:6"))
                .put(ItemFixtures.subroutineRow("unique_subroutine", SubroutineKind.UNIQUE).put("unique", "true")));
        when(player.getLevel()).thenReturn(1);

        assertTrue(canDrop("open_unique"));
        assertTrue(canDrop("basic"));
        assertTrue(canDrop("unique_subroutine"));
    }

    @Test
    void theStoryUnlockCheckIgnoresThePlayerLevelGate() {
        unlockHullItemsAtLevel(15);
        when(player.getLevel()).thenReturn(1);

        assertTrue(ItemUnlock.unlockConditionMet(ItemDefinitions.get("open_unique"), sector));
        assertFalse(ItemUnlock.unlockConditionMet(ItemDefinitions.get("mystery"), sector));
        assertFalse(canDrop("open_unique"));
    }

    @Test
    void withNoSectorNoUniqueCanDrop() {
        assertFalse(ItemUnlock.canDrop(ItemDefinitions.get("open_unique"), null));
    }

    static Stream<Arguments> memoryFlagUnlocks() {
        return Stream.of(
                Arguments.of("vambrace", "$foundOneslaught"),
                Arguments.of("circuit", "$pk_recovered"),
                Arguments.of("survivor", "$defeatedZiggurat"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("memoryFlagUnlocks")
    void aUniqueWaitsForItsStoryFlag(String definitionId, String memoryFlag) {
        assertFalse(canDrop(definitionId));

        game.memory().set(memoryFlag, true);

        assertTrue(canDrop(definitionId));
    }

    @Test
    void theGateHaulerCoilUnlocksFromItsIntelAndStaysUnlockedOnceTheIntelEnds() {
        assertFalse(canDrop("coil"));

        when(intel.hasIntelOfClass(GateHaulerIntel.class)).thenReturn(true);
        assertTrue(canDrop("coil"));

        when(intel.hasIntelOfClass(GateHaulerIntel.class)).thenReturn(false);
        assertTrue(canDrop("coil"));
    }

    @Test
    void aSystemWhereTheGateHaulerDeployedAGateAlsoCountsAsFindingIt() {
        StarSystemAPI system = mock(StarSystemAPI.class);
        MemoryAPI systemMemory = new Memory();
        when(system.getMemoryWithoutUpdate()).thenReturn(systemMemory);
        systems.add(system);
        assertFalse(canDrop("coil"));

        systemMemory.set("$deployedGateHaulerHere", true);

        assertTrue(canDrop("coil"));
    }

    @Test
    void anUnknownConditionNeverUnlocks() {
        game.memory().set("$foundOneslaught", true);
        game.memory().set("$pk_recovered", true);
        when(intel.hasIntelOfClass(GateHaulerIntel.class)).thenReturn(true);

        assertFalse(canDrop("mystery"));
    }

    @Test
    void clearingAStarChartTierUnlocksUniquesThatAskForItAndStaysLatched() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("basic", "bridge", "HULL_MULT:4:6"))
                .put(HullItemRows.uniqueRow("charted", "bridge", "HULL_MULT:4:6").put("unlock", "cleared_chart_tier_4")));
        ItemDefinition charted = ItemDefinitions.get("charted");

        assertFalse(ItemUnlock.unlockConditionMet(charted, sector));
        assertTrue(ItemUnlock.recordChartCleared(sector, 3));
        assertFalse(ItemUnlock.unlockConditionMet(charted, sector));
        assertTrue(ItemUnlock.recordChartCleared(sector, 4));
        assertTrue(ItemUnlock.unlockConditionMet(charted, sector));
        assertFalse(ItemUnlock.recordChartCleared(sector, 2));
        assertEquals(4, ItemUnlock.highestClearedChartTier(sector));
        assertFalse(ItemUnlock.unlockConditionMet(charted, null));
        assertFalse(ItemUnlock.recordChartCleared(null, 5));
        assertEquals(0, ItemUnlock.highestClearedChartTier(null));
    }

    @Test
    void onlyKnownUnlockIdsAndChartTiersFromOneToFifteenAreRecognised() {
        assertTrue(ItemUnlock.isKnownUnlock(""));
        assertTrue(ItemUnlock.isKnownUnlock("found_onslaught_mk1"));
        assertTrue(ItemUnlock.isKnownUnlock("cleared_chart_tier_1"));
        assertTrue(ItemUnlock.isKnownUnlock("cleared_chart_tier_15"));
        assertFalse(ItemUnlock.isKnownUnlock("cleared_chart_tier_16"));
        assertFalse(ItemUnlock.isKnownUnlock("cleared_chart_tier_0"));
        assertFalse(ItemUnlock.isKnownUnlock("cleared_chart_tier_x"));
        assertFalse(ItemUnlock.isKnownUnlock("found_something_else"));
    }
}
