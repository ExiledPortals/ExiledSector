package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.logistics.FleetCrewLedger;
import exiledsector.effectsource.NpcFleetDialogListener;
import exiledsector.skills.npc.fleet.NpcFleetInflationListener;
import exiledsector.effectsource.NpcFleetSweepScript;
import exiledsector.effectsource.PlayerEngagementPipeline;
import exiledsector.effectsource.SkillTreeInstaller;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.custody.SocketLossListener;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.persistence.InMemoryTemplateFile;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.persistence.SkillTreeTemplateStore;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.level.NpcFleetCategory;
import exiledsector.skills.tags.RealThemeTags;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.unlock.GateBattleListener;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestVariant;
import exiledsector.ui.SkillTreeRefitButton;
import exiledsector.ui.inspect.NpcTreeInspectInput;
import exiledsector.ui.codex.SkillTreeCodexListener;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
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
        when(settings.getMergedSpreadsheetDataForMod("id", "data/config/exiledSector/npc_fleet_rules.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"id\": \"remnant\", \"category\": \"ai\"}]"));
        when(settings.getMergedSpreadsheetDataForMod("faction", "data/config/exiledSector/npc_faction_tech.csv", "exiledSector"))
                .thenReturn(new JSONArray("[{\"faction\": \"hegemony\", \"market\": \"yes\"}]"));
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
        StartingRoots.choose(data, SkillTree.get("root"));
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
        StartingRoots.choose(data, new SkillNode("removed_root", SkillTree.getType("root_type"), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        ShipTrees.allocate(data, SkillTree.get("armor"), 3);

        new ExiledSectorModPlugin().onGameLoad(false);

        assertTrue(data.getAllocatedNodeIds().isEmpty());

        new ExiledSectorModPlugin().onGameLoad(false);

        assertNull(ShipSkillDataManager.find("rootless"));
    }

    @Test
    void onGameLoadKeepsAChoiceNodeWhoseChosenOptionIsStillOffered() throws Exception {
        loadTree(TYPES.replace(" ] }", ", { \"id\": \"slot\", \"name\": \"Slot\", \"icon\": \"a.png\", \"options\": [\"armor\"] } ] }"),
                NODES + ", { \"id\": \"slot_1\", \"type\": \"slot\", \"connectedTo\": [\"root\"] }");
        ShipSkillData data = ShipSkillDataManager.get("ship");
        StartingRoots.choose(data, SkillTree.get("root"));
        ShipTrees.selectOption(data, SkillTree.get("slot_1"), SkillTree.getType("armor"), 3);

        new ExiledSectorModPlugin().onGameLoad(false);

        assertTrue(data.isAllocated("slot_1"));
        assertEquals("armor", data.getChoiceSelection("slot_1"));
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
    void onApplicationLoadRegistersTheSkillTreeRefitButton() throws Exception {
        new ExiledSectorModPlugin().onApplicationLoad();

        assertTrue(LunaRefitManager.hasButtonOfClass(SkillTreeRefitButton.class));
    }

    @Test
    void onApplicationLoadRefreshesLunaSettingsSoNewSettingsAreWrittenWithTheirDefaults() throws Exception {
        new ExiledSectorModPlugin().onApplicationLoad();

        settingsCreatorMock.verify(() -> LunaSettings.SettingsCreator.refresh("exiledSector"), Mockito.times(2));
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
    void onGameLoadRegistersTheInstallerScriptAsTransientSoItIsNeverSaved() {
        new ExiledSectorModPlugin().onGameLoad(true);

        verify(sector).addTransientScript(any(SkillTreeInstaller.class));
        verify(sector, never()).addScript(any(SkillTreeInstaller.class));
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
    void onGameLoadDropsBlankRecordsLeftByShipsWithNoProgress() {
        ShipSkillDataManager.get("temporary-copy");
        ShipSkillDataManager.get("levelled").addXp(5f);

        new ExiledSectorModPlugin().onGameLoad(false);

        assertNull(ShipSkillDataManager.find("temporary-copy"));
        assertNotNull(ShipSkillDataManager.find("levelled"));
    }

    @Test
    void onGameLoadRegistersOnePlayerEngagementPipelineAsTransientAndTheRecoveryListenerOnTheListenerManager() {
        new ExiledSectorModPlugin().onGameLoad(true);

        verify(sector).addTransientListener(any(PlayerEngagementPipeline.class));
        verify(listenerManager).addListener(any(SocketLossListener.class), eq(true));
    }

    @Test
    void onApplicationLoadLocalisesTheStarChartCiphersOnceTheyAreRegistered() throws Exception {
        SpecialItemSpecAPI cipherSpec = mock(SpecialItemSpecAPI.class);
        when(settings.getSpecialItemSpec(StarChartCipher.values()[0].itemId())).thenReturn(cipherSpec);

        new ExiledSectorModPlugin().onApplicationLoad();

        verify(cipherSpec).setName(any());
        verify(cipherSpec).setDesc(any());
    }

    @Test
    void onGameLoadAddsTheTreesBattleListenersAfterTheEngagementPipelineSoUnlocksLandAfterXp() {
        new ExiledSectorModPlugin().onGameLoad(false);

        InOrder order = inOrder(sector);
        order.verify(sector).addTransientListener(any(NpcFleetDialogListener.class));
        order.verify(sector).addTransientListener(any(PlayerEngagementPipeline.class));
        order.verify(sector).addTransientListener(any(GateBattleListener.class));
    }

    @Test
    void onGameLoadClearsTheNpcTreeCache() {
        ShipVariantAPI variant = TestVariant.variant().tags("exiledSector_npcTree|bulwark|0|missing_root").build();
        ShipSkillData before = SkillDataResolver.resolve(null, variant);

        new ExiledSectorModPlugin().onGameLoad(false);

        assertNotSame(before, SkillDataResolver.resolve(null, variant));
    }

    static Stream<Arguments> filesMergedAcrossMods() {
        return Stream.of(
                Arguments.of("item definitions", (Supplier<Object>) () -> ItemDefinitions.get("chip").hullItemType(), HullItemType.SUBROUTINE),
                Arguments.of("subroutine kinds", (Supplier<Object>) () -> SubroutineKind.of(ItemDefinitions.get("chip")), SubroutineKind.MODSPEC_CACHE),
                Arguments.of("NPC faction volumes", (Supplier<Object>) () -> NpcFactionVolumes.volumeFor("hegemony"), "hegemony"),
                Arguments.of("NPC focus", (Supplier<Object>) () -> NpcFocus.of("hegemony", "damper"), List.of(Map.of("armour", 2f), Map.of("armour", 2f))),
                Arguments.of("NPC fleet rules", (Supplier<Object>) () -> NpcFleetRules.categoryFor("remnant", false, false), NpcFleetCategory.AI),
                Arguments.of("NPC market factions", (Supplier<Object>) () -> NpcFactionTech.isMarketFaction("hegemony"), true),
                Arguments.of("aura reservations", (Supplier<Object>) () -> AuraReservations.percentOf(Aura.GRAVITY_DRAG), 12f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("filesMergedAcrossMods")
    void onApplicationLoadLoadsEachFileMergedAcrossMods(String file, Supplier<Object> loaded, Object expected) throws Exception {
        new ExiledSectorModPlugin().onApplicationLoad();

        assertEquals(expected, loaded.get());
    }

    @Test
    void onGameLoadRegistersTheNpcFleetHooksAndInspectionListenersAsTransient() {
        new ExiledSectorModPlugin().onGameLoad(false);

        verify(sector).addTransientScript(any(NpcFleetSweepScript.class));
        verify(sector, never()).addScript(any(NpcFleetSweepScript.class));
        verify(sector).addTransientListener(any(NpcFleetDialogListener.class));
        verify(listenerManager).addListener(any(NpcFleetInflationListener.class), eq(true));
        verify(listenerManager).addListener(any(NpcTreeInspectInput.class), eq(true));
        verify(listenerManager).addListener(any(SkillTreeCodexListener.class), eq(true));
    }
}
