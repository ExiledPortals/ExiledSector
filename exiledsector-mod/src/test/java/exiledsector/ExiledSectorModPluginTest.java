package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.logistics.FleetCrewLedger;
import exiledsector.effects.NpcFleetDialogListener;
import exiledsector.effects.PlayerEngagementPipeline;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
import exiledsector.items.custody.SocketLossListener;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.persistence.InMemoryTemplateFile;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.persistence.SkillTreeTemplateStore;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.level.NpcLevelCategory;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.unlock.GateBattleListener;
import exiledsector.testkit.TestGame;
import exiledsector.ui.SkillTreeRefitButton;
import lunalib.lunaRefit.BaseRefitButton;
import lunalib.lunaRefit.LunaRefitManager;
import lunalib.lunaSettings.LunaSettings;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExiledSectorModPluginTest {

    private static final String TYPES = "{ \"skillTypes\": [ { \"id\": \"root_type\", \"name\": \"Root\", \"icon\": \"a.png\", \"tier\": \"ROOT\" },"
            + " { \"id\": \"armor\", \"name\": \"Armor\", \"icon\": \"a.png\" } ] }";
    private static final String NODES = "{ \"id\": \"root\", \"type\": \"root_type\" }, { \"id\": \"armor\", \"type\": \"armor\", \"connectedTo\": [\"root\"] }";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MockedStatic<LunaSettings.SettingsCreator> settingsCreatorMock;
    private SectorAPI sector;
    private ListenerManagerAPI listenerManager;
    private SettingsAPI settings;
    private Map<String, Object> persistentData;

    @BeforeEach
    void setUp() throws Exception {
        sector = game.sector();
        persistentData = game.persistentData();
        InMemoryTemplateFile.install(game.settings());
        listenerManager = mock(ListenerManagerAPI.class);
        when(sector.getListenerManager()).thenReturn(listenerManager);

        settings = game.settings();
        when(settings.loadJSON("data/skilltrees/skill_types.json")).thenReturn(new JSONObject("{ \"skillTypes\": [] }"));
        when(settings.loadJSON("data/skilltrees/ship_skill_tree.json")).thenReturn(new JSONObject("{ \"nodes\": [] }"));
        when(settings.getMergedSpreadsheetDataForMod("plugin", "data/config/exiledSector/split_beam_effect_blocklist.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/energy_chain_blocklist.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/ballistic_pierce_blocklist.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/drone_marker_hullmods.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/logistics_dmods.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("ability_id", "data/config/exiledSector/chart_blocked_abilities.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"ability_id\": \"fracture_jump\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("faction", "data/config/exiledSector/npc_faction_volumes.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("faction", "data/config/exiledSector/tree_fleet_factions.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"faction\": \"threat\", \"volume\": \"threat\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("tag", ThemeTags.PATH, "exiledSector")).thenReturn(RealThemeTags.rows());
        when(settings.getMergedSpreadsheetDataForMod("aura", "data/config/exiledSector/aura_reservation.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"aura\": \"gravity_drag\", \"percent\": \"12\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("faction", "data/config/exiledSector/npc_faction_focus.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"faction\": \"hegemony\", \"focus\": \"armour:2\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("system", "data/config/exiledSector/npc_ship_system_focus.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"system\": \"damper\", \"focus\": \"armour:2\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("id", "data/config/exiledSector/npc_levels.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"id\": \"remnant\", \"category\": \"ai\", \"cap\": \"\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("id", "data/config/exiledSector/subroutines.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"id\": \"chip\", \"kind\": \"MODSPEC_CACHE\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("id", "data/config/exiledSector/hull_items.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("section", "data/config/exiledSector/hull_item_implicits.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedJSONForMod("data/config/exiledSector/item_names.json", "exiledSector")).thenReturn(new JSONObject("{}"));
        when(settings.getMergedSpreadsheetDataForMod("id", "data/config/exiledSector/item_modifiers.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("old", "data/config/exiledSector/node_replacements.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("old", "data/config/exiledSector/node_id_renames.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("old", "data/config/exiledSector/type_id_renames.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("site", "data/config/exiledSector/item_salvage.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("site", "data/config/exiledSector/anchor_salvage.csv", "exiledSector"))
                .thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("item", "data/config/exiledSector/item_crafting.csv", "exiledSector"))
                .thenReturn(new JSONArray());

        Logger logger = mock(Logger.class);

        game.global().when(() -> Global.getLogger(any())).thenReturn(logger);
        settingsCreatorMock = Mockito.mockStatic(LunaSettings.SettingsCreator.class);
    }

    @AfterEach
    void tearDown() throws Exception {
        loadTree("");
        settingsCreatorMock.close();
        BaseRefitButton registered = LunaRefitManager.getFirstButtonOfClass(SkillTreeRefitButton.class);
        if (registered != null) {
            LunaRefitManager.INSTANCE.removeButton(registered);
        }
    }

    private void loadTree(String nodes) throws Exception {
        loadTree(TYPES, nodes);
    }

    private void loadTree(String types, String nodes) throws Exception {
        when(settings.loadJSON("data/skilltrees/skill_types.json")).thenReturn(new JSONObject(types));
        when(settings.loadJSON("data/skilltrees/ship_skill_tree.json")).thenReturn(new JSONObject("{ \"nodes\": [ " + nodes + " ] }"));
        SkillTree.load();
    }

    private static ShipSkillData shipWithARemovedNode() {
        ShipSkillData data = ShipSkillDataManager.get("ship");
        ShipTrees.chooseStartingRoot(data, SkillTree.get("root"));
        ShipTrees.allocate(data, SkillTree.get("armor"), 3);
        data.getAllocatedNodeIds().add("removed_by_update");
        return data;
    }

    @Test
    void onGameLoadForgetsSavedNodesTheSkillTreeNoLongerHas() throws Exception {
        loadTree(NODES);
        ShipSkillData data = shipWithARemovedNode();

        new ExiledSectorModPlugin().onGameLoad(false);

        assertEquals(List.of("root", "armor"), List.copyOf(data.getAllocatedNodeIds()));
    }

    @Test
    void aShipResetBecauseItsRootWasRemovedIsForgottenOnTheNextLoad() throws Exception {
        loadTree(NODES);
        ShipSkillData data = ShipSkillDataManager.get("rootless");
        ShipTrees.chooseStartingRoot(data, new SkillNode("removed_root", SkillTree.getType("root_type"), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        ShipTrees.allocate(data, SkillTree.get("armor"), 3);

        new ExiledSectorModPlugin().onGameLoad(false);

        assertTrue(data.getAllocatedNodeIds().isEmpty());

        new ExiledSectorModPlugin().onGameLoad(false);

        assertNull(ShipSkillDataManager.find("rootless"));
    }

    @Test
    void onGameLoadLeavesSavedNodesAloneWhenASkillTypeFailedToLoad() throws Exception {
        loadTree(TYPES.replace(" ] }", ", { \"id\": \"broken\", \"name\": \"Broken\", \"icon\": \"a.png\", \"tier\": \"BOGUS\" } ] }"), NODES);
        ShipSkillData data = shipWithARemovedNode();

        new ExiledSectorModPlugin().onGameLoad(false);

        assertTrue(data.isAllocated("removed_by_update"));
    }

    @Test
    void onGameLoadLeavesSavedNodesAloneWhenTheSkillTreeDidNotLoadCompletely() throws Exception {
        loadTree(NODES + ", { \"id\": \"broken\", \"type\": \"missing_type\" }");
        ShipSkillData data = shipWithARemovedNode();

        new ExiledSectorModPlugin().onGameLoad(false);

        assertTrue(data.isAllocated("removed_by_update"));
    }

    @Test
    void onGameLoadDiscardsCrewLeftPendingByABattleThatWasNeverSettled() throws Exception {
        loadTree(NODES);

        try (MockedStatic<FleetCrewLedger> crewLedger = Mockito.mockStatic(FleetCrewLedger.class)) {
            new ExiledSectorModPlugin().onGameLoad(false);

            crewLedger.verify(FleetCrewLedger::discardPending);
        }
    }

    @Test
    void onApplicationLoadLoadsEveryCombatListMergedAcrossMods() throws Exception {
        new ExiledSectorModPlugin().onApplicationLoad();

        verify(Global.getSettings()).getMergedSpreadsheetDataForMod("plugin", "data/config/exiledSector/split_beam_effect_blocklist.csv", "exiledSector");
        verify(Global.getSettings()).getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/energy_chain_blocklist.csv", "exiledSector");
        verify(Global.getSettings()).getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/ballistic_pierce_blocklist.csv", "exiledSector");
        verify(Global.getSettings()).getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/drone_marker_hullmods.csv", "exiledSector");
        verify(Global.getSettings()).getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/logistics_dmods.csv", "exiledSector");
        verify(Global.getSettings()).getMergedSpreadsheetDataForMod("ability_id", "data/config/exiledSector/chart_blocked_abilities.csv", "exiledSector");
    }

    @Test
    void onGameLoadDropsTemplateAssignmentsForShipsWithNoProgressOrDeletedTemplates() {
        String templateId = SkillTreeTemplateStore.save("Brawler", "root_low_tech_1", HullSize.CRUISER, List.of(), Map.of(), Set.of()).id();
        ShipSkillDataManager.get("kept").addXp(5f);
        SkillTreeTemplateStore.assign("kept", templateId);
        SkillTreeTemplateStore.assign("no-record", templateId);
        ShipSkillDataManager.get("levelled-but-dangling").addXp(5f);
        SkillTreeTemplateStore.assign("levelled-but-dangling", "deleted-template");

        new ExiledSectorModPlugin().onGameLoad(false);

        assertEquals(Map.of("kept", templateId), persistentData.get("exiledSector_skillTreeTemplateAssignments"));
    }

    @Test
    void onGameLoadRegistersOnePlayerEngagementPipelineAsTransientAndTheRecoveryListenerOnTheListenerManager() {
        new ExiledSectorModPlugin().onGameLoad(true);

        verify(sector).addTransientListener(any(PlayerEngagementPipeline.class));
        verify(listenerManager).addListener(any(SocketLossListener.class), eq(true));
    }

    @Test
    void onGameLoadAddsTheTreesBattleListenersAfterTheEngagementPipelineSoUnlocksLandAfterXp() {
        new ExiledSectorModPlugin().onGameLoad(false);

        InOrder order = inOrder(sector);
        order.verify(sector).addTransientListener(any(NpcFleetDialogListener.class));
        order.verify(sector).addTransientListener(any(PlayerEngagementPipeline.class));
        order.verify(sector).addTransientListener(any(GateBattleListener.class));
    }

    /*
     * @sps plugin.merged-data
     * @what Verify that a single application load populates all six registries from the merged tables.
     * @params none
     * @sideEffects Loads the plugin against the fixture's mocked game and updates its shared registries.
     * @throws Exception - Application initialization or a merged data load fails.
     */
    @Test
    void onApplicationLoadPopulatesTheMergedRegistriesTogether() throws Exception {
        new ExiledSectorModPlugin().onApplicationLoad();

        assertAll(
                () -> assertEquals(ItemKind.SUBROUTINE, ItemDefinitions.get("chip").kind(), "item definitions"),
                () -> assertEquals(SubroutineKind.MODSPEC_CACHE, SubroutineKind.of(ItemDefinitions.get("chip")), "subroutine kinds"),
                () -> assertEquals("hegemony", NpcFactionVolumes.volumeFor("hegemony"), "NPC faction volumes"),
                () -> assertEquals(List.of(Map.of("armour", 2f), Map.of("armour", 2f)), NpcFocus.of("hegemony", "damper"), "NPC focus"),
                () -> assertEquals(NpcLevelCategory.AI, NpcLevelCaps.categoryFor("remnant", false, false), "NPC level caps"),
                () -> assertEquals(12f, AuraReservations.percentOf(Aura.GRAVITY_DRAG), "aura reservations"));
    }
}
