package exiledsector.items;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.impl.campaign.intel.misc.GateHaulerIntel;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.ProjectFiles;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.items.subroutine.UniqueSubroutinesSetting;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
        when(player.getLevel()).thenReturn(15);
        when(sector.getPlayerStats()).thenReturn(player);
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("basic", "bridge", "HULL_MULT:4:6"))
                .put(HullItemRows.row("open_unique", "crew_quarters", "HULL_MULT:4:6").put("unique", "true"))
                .put(HullItemRows.row("vambrace", "bridge", "HULL_MULT:4:6").put("unique", "true").put("unlock", "found_onslaught_mk1"))
                .put(HullItemRows.row("coil", "bridge", "HULL_MULT:4:6").put("unique", "true").put("unlock", "found_gate_hauler"))
                .put(HullItemRows.row("circuit", "bridge", "HULL_MULT:4:6").put("unique", "true").put("unlock", "found_planetkiller"))
                .put(HullItemRows.row("survivor", "bridge", "HULL_MULT:4:6").put("unique", "true").put("unlock", "defeated_ziggurat"))
                .put(HullItemRows.row("mystery", "bridge", "HULL_MULT:4:6").put("unique", "true").put("unlock", "found_something_else")));
    }

    private void unlockHullItemsAtLevel(int level) {
        game.luna().set(HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID, level);
        HullUpgradesSetting.UNLOCK_LEVEL.reload();
    }

    private boolean canDrop(String id) {
        return ItemUnlock.canDrop(ItemDefinitions.get(id), sector);
    }

    @Test
    void hullSocketsOpenAtLevelFifteenUnlessHullUpgradesAreSwitchedOff() {
        assertFalse(HullUpgradesSetting.hullItemDropsOpen(14));
        assertTrue(HullUpgradesSetting.hullItemDropsOpen(15));

        game.luna().set(HullUpgradesSetting.ENABLED_FIELD_ID, false);
        HullUpgradesSetting.SWITCH.reload();
        assertFalse(HullUpgradesSetting.hullItemDropsOpen(50));
    }

    @Test
    void theHullUpgradesLevelSettingMovesTheSectionGate() {
        unlockHullItemsAtLevel(5);
        assertFalse(HullUpgradesSetting.hullItemDropsOpen(4));
        assertTrue(HullUpgradesSetting.hullItemDropsOpen(5));
    }

    @Test
    void uniqueHullItemsFollowTheHullUpgradesLevelAndUniqueSubroutinesTheirOwn() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("open_unique", "crew_quarters", "HULL_MULT:4:6").put("unique", "true"))
                .put(ItemFixtures.subroutineRow("unique_subroutine", SubroutineKind.UNIQUE).put("unique", "true")));
        when(player.getLevel()).thenReturn(5);
        unlockHullItemsAtLevel(5);
        assertTrue(canDrop("open_unique"));
        assertFalse(canDrop("unique_subroutine"));

        game.luna().set(UniqueSubroutinesSetting.UNLOCK_LEVEL_FIELD_ID, 5);
        UniqueSubroutinesSetting.reloadSettings();
        unlockHullItemsAtLevel(15);
        assertTrue(canDrop("unique_subroutine"));
        assertFalse(canDrop("open_unique"));
    }

    @Test
    void uniquesNeverDropBeforePlayerLevelFifteenButBasicsAlwaysCan() {
        when(player.getLevel()).thenReturn(14);

        assertFalse(canDrop("open_unique"));
        assertTrue(canDrop("basic"));

        when(player.getLevel()).thenReturn(15);
        assertTrue(canDrop("open_unique"));
    }

    @Test
    void theStoryUnlockCheckIgnoresThePlayerLevelGate() {
        when(player.getLevel()).thenReturn(1);

        assertTrue(ItemUnlock.unlockConditionMet(ItemDefinitions.get("open_unique"), sector));
        assertFalse(ItemUnlock.unlockConditionMet(ItemDefinitions.get("mystery"), sector));
        assertFalse(canDrop("open_unique"));
    }

    @Test
    void withNoSectorNoUniqueCanDrop() {
        assertFalse(ItemUnlock.canDrop(ItemDefinitions.get("open_unique"), null));
    }

    @Test
    void vambracePlatingWaitsForTheOnslaughtMkOneToBeFound() {
        assertFalse(canDrop("vambrace"));

        game.memory().set("$foundOneslaught", true);

        assertTrue(canDrop("vambrace"));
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
    void thePlanetkillerCircuitWaitsForTheFirstPlanetkillerToBeRecovered() {
        assertFalse(canDrop("circuit"));

        game.memory().set("$pk_recovered", true);

        assertTrue(canDrop("circuit"));
    }

    @Test
    void theAlphaSiteSurvivorWaitsForTheZigguratToBeDefeated() {
        assertFalse(canDrop("survivor"));

        game.memory().set("$defeatedZiggurat", true);

        assertTrue(canDrop("survivor"));
    }

    @Test
    void anUnknownConditionNeverUnlocks() {
        game.memory().set("$foundOneslaught", true);
        game.memory().set("$pk_recovered", true);
        when(intel.hasIntelOfClass(GateHaulerIntel.class)).thenReturn(true);

        assertFalse(canDrop("mystery"));
    }

    @Test
    void everyShippedConditionIsKnown() throws Exception {
        JSONArray rows = new JSONArray();
        for (String dataPath : List.of(SubroutineDefinitions.dataPath(), HullItem.definitionsPath())) {
            JSONArray fileRows = ProjectFiles.csvRows(ProjectFiles.projectRoot().resolve(dataPath));
            for (int i = 0; fileRows != null && i < fileRows.length(); i++) {
                rows.put(fileRows.getJSONObject(i));
            }
        }
        Map<String, String> unlocks = new HashMap<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String unlock = row.optString("unlock", "").trim();
            if (!unlock.isEmpty()) {
                assertNotNull(ItemUnlock.byId(unlock), unlock);
                unlocks.put(row.getString("id"), unlock);
            }
        }
        assertEquals(Map.of("unique_vambrace_plating", "found_onslaught_mk1", "unique_gate_hauler_coil", "found_gate_hauler",
                "unique_planetkiller_circuit", "found_planetkiller", "unique_alpha_site_survivor", "defeated_ziggurat"), unlocks);
    }

    @Test
    void clearingAStarChartTierUnlocksUniquesThatAskForItAndStaysLatched() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("basic", "bridge", "HULL_MULT:4:6"))
                .put(HullItemRows.row("charted", "bridge", "HULL_MULT:4:6").put("unique", "true").put("unlock", "cleared_chart_tier_4")));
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
