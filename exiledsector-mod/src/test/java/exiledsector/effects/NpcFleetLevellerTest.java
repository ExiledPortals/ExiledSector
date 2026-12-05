package exiledsector.effects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.MockSector;
import exiledsector.ExiledSector;
import exiledsector.MockShips;
import exiledsector.charts.ChartIds;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AnchorLinks;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTreeLinks;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillDataResolver;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.SkillNodeOpCost;
import lunalib.lunaSettings.LunaSettings;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(ClearedSkillTreeExtension.class)
class NpcFleetLevellerTest {

    private MockSector mockSector;
    private MockedStatic<LunaSettings> lunaSettingsMock;
    private MutableCharacterStatsAPI playerStats;
    private CampaignFleetAPI playerFleet;
    private LocationAPI location;

    @BeforeEach
    void setUp() {
        SkillDataResolver.clearCache();
        SkillTree.register(new SkillNode("root_1", type("root", SkillTier.ROOT).build(), List.of(), 0f, 0f));
        SkillTree.register(new SkillNode("a_1", type("a", SkillTier.SMALL).build(), List.of("root_1"), 0f, 0f));
        SkillTree.register(new SkillNode("armor_1", type("heavyarmor", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("heavyarmor")).build(), List.of("a_1"), 0f, 0f));

        playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        location = mock(LocationAPI.class);
        mockSector = new MockSector();
        playerFleet = mockSector.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(location);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(mockSector.sector.getPlayerStats()).thenReturn(playerStats);
        when(mockSector.sector.getSeedString()).thenReturn("SEED-1");
        lunaSettingsMock = Mockito.mockStatic(LunaSettings.class, invocation -> null);
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.LEVEL_CAPS_FIELD_ID)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        MasterSchematic.requiredWhen(null);
        NpcLevelCaps.clear();
        PlayerTreePower.invalidate();
        lunaSettingsMock.close();
        mockSector.close();
        NpcFactionVolumes.clear();
        SkillDataResolver.clearCache();
    }

    private static ShipVariantAPI statefulVariant(Set<String> hullMods, List<String> tags) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullSize()).thenReturn(HullSize.DESTROYER);
        when(hullSpec.getShieldType()).thenReturn(ShieldType.FRONT);
        when(variant.getHullSpec()).thenReturn(hullSpec);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        when(variant.getHullMods()).thenAnswer(invocation -> new LinkedHashSet<>(hullMods));
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains((String) invocation.getArgument(0)));
        doAnswer(invocation -> hullMods.add(invocation.getArgument(0))).when(variant).addMod(anyString());
        doAnswer(invocation -> hullMods.remove((String) invocation.getArgument(0))).when(variant).removeMod(anyString());
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());
        return variant;
    }

    private static FleetMemberAPI member(String id, ShipVariantAPI variant, boolean officered) {
        FleetMemberAPI member = MockShips.member(id).variant(variant).build();
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        when(member.getHullSpec()).thenReturn(hullSpec);
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.isDefault()).thenReturn(!officered);
        when(member.getCaptain()).thenReturn(captain);
        return member;
    }

    private static CampaignFleetAPI fleet(String id, List<FleetMemberAPI> members, LocationAPI location, Vector2f position) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getId()).thenReturn(id);
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(position);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(members);
        when(fleet.getFleetData()).thenReturn(fleetData);
        FactionAPI faction = mock(FactionAPI.class);
        when(fleet.getFaction()).thenReturn(faction);
        Map<String, Object> memoryStore = new HashMap<>();
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.get(anyString())).thenAnswer(invocation -> memoryStore.get((String) invocation.getArgument(0)));
        doAnswer(invocation -> memoryStore.put(invocation.getArgument(0), invocation.getArgument(1)))
                .when(memory).set(anyString(), org.mockito.ArgumentMatchers.any());
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);
        return fleet;
    }

    private CampaignFleetAPI fleetOf(FleetMemberAPI... members) {
        return fleet("fleet-1", List.of(members), location, new Vector2f(100f, 0f));
    }

    private static Map<String, String> records(CampaignFleetAPI fleet) {
        return NpcTreeRecords.of(fleet.getMemoryWithoutUpdate());
    }

    private void setOtherShipChance(int percent) {
        lunaSettingsMock.when(() -> LunaSettings.getInt("exiledSector", NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID)).thenReturn(percent);
    }

    @Test
    void anOfficeredNpcShipGetsItsTreeTaggedOnItsVariantAndItsConvertedHullmodStripped() {
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor", "hardenedshieldemitter"));
        List<String> tags = new ArrayList<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, tags), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        String tag = NpcTreeTag.find(officered.getVariant());
        assertNotNull(tag);
        assertTrue(tag.endsWith("root_1,a_1,armor_1"));
        assertTrue(hullMods.contains(SkillTreeHullMod.ID));
        assertFalse(hullMods.contains("heavyarmor"));
        assertTrue(hullMods.contains("hardenedshieldemitter"));
    }

    @Test
    void whileMasterSchematicsAreRequiredAShipMirroringOnlyLockedShipsGetsNoTree() {
        MasterSchematic.requiredWhen(() -> true);
        PlayerTreePower.invalidate();
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI npcFleet = fleetOf(officered);

        NpcFleetLeveller.ensure(npcFleet);

        assertNull(NpcTreeTag.find(officered.getVariant()));
        assertEquals(NpcTreeRecords.NOT_LEVELLED, records(npcFleet).get("m1"));
    }

    @Test
    void anNpcTreeHoldsNoMoreNodesThanAPlayersCountingTheRoot() {
        lunaSettingsMock.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID))
                .thenReturn(2);
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        assertTrue(NpcTreeTag.find(officered.getVariant()).endsWith("|root_1,a_1"));
    }

    @Test
    void opFreedByAStrippedHullmodIsSpentOnExtraTreeNodes() {
        String previous = "armor_1";
        for (String id : List.of("b_1", "c_1", "d_1", "e_1", "f_1", "g_1")) {
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f));
            previous = id;
        }
        when(playerStats.getLevel()).thenReturn(2);
        SettingsAPI settings = mock(SettingsAPI.class);
        HullModSpecAPI heavyArmor = mock(HullModSpecAPI.class);
        when(heavyArmor.getCostFor(HullSize.DESTROYER)).thenReturn(10);
        when(settings.getHullModSpec("heavyarmor")).thenReturn(heavyArmor);
        mockSector.global.when(Global::getSettings).thenReturn(settings);
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor"));
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        String tag = NpcTreeTag.find(officered.getVariant());
        int opCostPerNode = SkillNodeOpCost.perNode(HullSize.DESTROYER);
        assertEquals(10 / opCostPerNode * opCostPerNode, ShipTrees.getSpentOp(NpcTreeTag.decode(tag), opCostPerNode));
        assertFalse(hullMods.contains("heavyarmor"));
    }

    @Test
    void theDecisionIsStoredInFleetMemoryAndNeverRerolled() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);

        NpcFleetLeveller.ensure(fleet);
        String firstRecord = records(fleet).get("m1");
        NpcFactionVolumes.clear();
        when(playerStats.getLevel()).thenReturn(1);
        NpcFleetLeveller.ensure(fleet);

        assertTrue(NpcTreeRecords.isLevelled(firstRecord));
        assertEquals(firstRecord, records(fleet).get("m1"));
        assertEquals(firstRecord, NpcTreeTag.find(officered.getVariant()));
    }

    @Test
    void aVariantRebuiltByReinflationGetsTheSameTreeReapplied() {
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor"));
        List<String> tags = new ArrayList<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, tags), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        NpcFleetLeveller.ensure(fleet);
        String tag = NpcTreeTag.find(officered.getVariant());

        hullMods.clear();
        hullMods.add("heavyarmor");
        tags.clear();
        NpcFleetLeveller.ensure(fleet);

        assertEquals(tag, NpcTreeTag.find(officered.getVariant()));
        assertTrue(hullMods.contains(SkillTreeHullMod.ID));
        assertFalse(hullMods.contains("heavyarmor"));
    }

    @Test
    void anUnchosenShipIsRecordedAsNotLevelledAndLeftUntouched() {
        setOtherShipChance(0);
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor"));
        List<String> tags = new ArrayList<>();
        FleetMemberAPI regular = member("m1", statefulVariant(hullMods, tags), false);
        CampaignFleetAPI fleet = fleetOf(regular);

        NpcFleetLeveller.ensure(fleet);

        assertEquals(NpcTreeRecords.NOT_LEVELLED, records(fleet).get("m1"));
        assertTrue(tags.isEmpty());
        assertEquals(Set.of("heavyarmor"), hullMods);
    }

    @Test
    void everyOtherShipIsLevelledAtAHundredPercentChance() {
        setOtherShipChance(100);
        FleetMemberAPI regular = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);

        NpcFleetLeveller.ensure(fleetOf(regular));

        assertNotNull(NpcTreeTag.find(regular.getVariant()));
    }

    @Test
    void nothingHappensWhileNpcSkillTreesAreDisabled() {
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.ENABLED_FIELD_ID)).thenReturn(false);
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);

        NpcFleetLeveller.ensure(fleet);

        assertNull(fleet.getMemoryWithoutUpdate().get(NpcTreeRecords.MEMORY_KEY));
        assertNull(NpcTreeTag.find(officered.getVariant()));
    }

    @Test
    void identicalFleetsGetIdenticalTrees() {
        setOtherShipChance(100);
        FleetMemberAPI first = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);
        FleetMemberAPI second = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);

        NpcFleetLeveller.ensure(fleetOf(first));
        NpcFleetLeveller.ensure(fleetOf(second));

        assertEquals(NpcTreeTag.find(first.getVariant()), NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void playerAndLocationlessFleetsAreNeverLevelledAndStationsFollowTheirToggle() {
        CampaignFleetAPI ordinary = fleetOf();
        CampaignFleetAPI player = fleetOf();
        when(player.isPlayerFleet()).thenReturn(true);
        CampaignFleetAPI station = fleetOf();
        when(station.isStationMode()).thenReturn(true);
        CampaignFleetAPI temporary = fleet("temp", List.of(), null, new Vector2f());
        CampaignFleetAPI chartStationOutOfStationMode = fleetOf();
        MemoryAPI chartStationMemory = mock(MemoryAPI.class);
        when(chartStationMemory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE)).thenReturn(FleetTypes.BATTLESTATION);
        when(chartStationOutOfStationMode.getMemoryWithoutUpdate()).thenReturn(chartStationMemory);

        assertTrue(NpcFleetLeveller.isLevellable(ordinary));
        assertFalse(NpcFleetLeveller.isLevellable(player));
        assertTrue(NpcFleetLeveller.isLevellable(station));
        assertFalse(NpcFleetLeveller.isLevellable(temporary));
        assertFalse(NpcFleetLeveller.isLevellable(null));

        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.STATIONS_FIELD_ID)).thenReturn(false);
        assertFalse(NpcFleetLeveller.isLevellable(station));
        assertFalse(NpcFleetLeveller.isLevellable(chartStationOutOfStationMode));
        assertTrue(NpcFleetLeveller.isLevellable(ordinary));
    }

    @Test
    void yourShipsDetachedIntoATaskGroupKeepTheirOwnTreeAndHullMods() {
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor", SkillTreeHullMod.ID));
        ShipVariantAPI yourVariant = statefulVariant(hullMods, new ArrayList<>());
        when(yourVariant.getPermaMods()).thenReturn(new LinkedHashSet<>(List.of(SkillTreeHullMod.ID)));
        FleetMemberAPI yourShip = member("yours", yourVariant, true);
        ShipSkillData progress = new ShipSkillData();
        progress.addXp(10f);
        ShipSkillDataManager.put("levelled", progress);
        FleetMemberAPI yourLevelledShip = member("levelled", statefulVariant(new LinkedHashSet<>(List.of("heavyarmor")), new ArrayList<>()), true);
        CampaignFleetAPI taskGroup = fleetOf(yourShip, yourLevelledShip);
        when(taskGroup.getFaction().isPlayerFaction()).thenReturn(true);

        NpcFleetLeveller.ensure(taskGroup);

        assertNull(NpcTreeTag.find(yourShip.getVariant()));
        assertNull(NpcTreeTag.find(yourLevelledShip.getVariant()));
        assertTrue(hullMods.contains("heavyarmor"));
        assertTrue(yourLevelledShip.getVariant().hasHullMod("heavyarmor"));
        assertTrue(records(taskGroup).isEmpty());
    }

    @Test
    void anNpcTreeAlreadyGivenToOneOfYourShipsIsClearedAndForgotten() {
        List<String> tags = new ArrayList<>();
        ShipVariantAPI yourVariant = statefulVariant(new LinkedHashSet<>(), tags);
        FleetMemberAPI yourShip = member("yours", yourVariant, true);
        CampaignFleetAPI taskGroup = fleetOf(yourShip);
        NpcFleetLeveller.ensure(taskGroup);
        assertNotNull(NpcTreeTag.find(yourVariant));
        when(yourVariant.getPermaMods()).thenReturn(new LinkedHashSet<>(List.of(SkillTreeHullMod.ID)));

        NpcFleetLeveller.ensure(taskGroup);

        assertNull(NpcTreeTag.find(yourVariant));
        assertFalse(records(taskGroup).containsKey("yours"));
    }

    @Test
    void playerFactionFleetsAndShipsFightingAlongsideThePlayerAreLevelledToo() {
        FleetMemberAPI patrolOfficer = member("patrol", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI playerFactionPatrol = fleetOf(patrolOfficer);
        when(playerFactionPatrol.getFaction().isPlayerFaction()).thenReturn(true);
        FleetMemberAPI allyOfficer = member("ally", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        when(allyOfficer.isAlly()).thenReturn(true);

        NpcFleetLeveller.ensure(playerFactionPatrol);
        NpcFleetLeveller.ensure(fleetOf(allyOfficer));

        assertNotNull(NpcTreeTag.find(patrolOfficer.getVariant()));
        assertNotNull(NpcTreeTag.find(allyOfficer.getVariant()));
    }

    @Test
    void theSweepOnlyLevelsFleetsWithinRangeOfThePlayer() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI far = member("far", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(near), location, new Vector2f(3000f, 0f));
        CampaignFleetAPI farFleet = fleet("far-fleet", List.of(far), location, new Vector2f(5000f, 0f));
        when(location.getFleets()).thenReturn(List.of(playerFleet, nearFleet, farFleet));

        NpcFleetSweepScript.sweepAround(playerFleet, NpcFleetSweepScript.SWEEP_RANGE);

        assertNotNull(NpcTreeTag.find(near.getVariant()));
        assertNull(NpcTreeTag.find(far.getVariant()));
    }

    @Test
    void theSweepChecksStraightAwayAndKeepsRunningWithTheGamePaused() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(near), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = new NpcFleetSweepScript(() -> 0L);

        script.advance(0f);
        assertNotNull(NpcTreeTag.find(near.getVariant()));
        assertFalse(script.isDone());
        assertFalse(script.runWhilePaused());
    }

    @Test
    void theSweepSpreadsNewTreesOverFramesOnceAFramesTimeBudgetIsSpent() {
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = oneStepPerFrameSweep();

        int firstFrames = advanceUntilTagged(script, first);
        assertTrue(firstFrames > 1);
        assertNull(NpcTreeTag.find(second.getVariant()));

        assertTrue(advanceUntilTagged(script, second) > 1);
    }

    @Test
    void aTreeGrownOverManyFramesMatchesOneBuiltInASingleFrame() {
        String singleFrameTag = secondMemberTagOfAFreshlyLevelledFleet();
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));

        advanceUntilTagged(oneStepPerFrameSweep(), second);

        assertEquals(singleFrameTag, NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void aMemberThatLeavesWhileItsTreeIsGrowingDoesNotHoldUpTheRest() {
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        List<FleetMemberAPI> members = new ArrayList<>(List.of(first, second));
        CampaignFleetAPI nearFleet = fleet("near-fleet", members, location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = oneStepPerFrameSweep();
        script.advance(0f);
        script.advance(0.01f);
        members.remove(first);

        advanceUntilTagged(script, second);

        assertNull(NpcTreeTag.find(first.getVariant()));
        assertNotNull(NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void aMemberThatBecomesYourShipWhileItsTreeIsGrowingDoesNotHoldUpTheRest() {
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = oneStepPerFrameSweep();
        script.advance(0f);
        script.advance(0.01f);
        ShipSkillData progress = new ShipSkillData();
        progress.addXp(10f);
        ShipSkillDataManager.put("first", progress);

        advanceUntilTagged(script, second);

        assertNull(NpcTreeTag.find(first.getVariant()));
        assertNotNull(NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void aFleetLevelledOverSeveralFramesKeepsTheFleetContextItStartedWith() {
        String levelFifteenTag = secondMemberTagOfAFreshlyLevelledFleet();
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = oneStepPerFrameSweep();
        script.advance(0f);
        when(playerStats.getLevel()).thenReturn(1);
        PlayerTreePower.invalidate();

        advanceUntilTagged(script, second);

        assertEquals(levelFifteenTag, NpcTreeTag.find(second.getVariant()));
        assertNotEquals(levelFifteenTag, secondMemberTagOfAFreshlyLevelledFleet());
    }

    private static NpcFleetSweepScript oneStepPerFrameSweep() {
        AtomicLong clockNanos = new AtomicLong();
        return new NpcFleetSweepScript(() -> clockNanos.addAndGet(NpcFleetSweepScript.GENERATION_BUDGET_NANOS));
    }

    private static int advanceUntilTagged(NpcFleetSweepScript script, FleetMemberAPI member) {
        int frames = 0;
        while (NpcTreeTag.find(member.getVariant()) == null) {
            assertTrue(frames < 10_000, "tree never finished growing");
            script.advance(0.01f);
            frames++;
        }
        return frames;
    }

    private String secondMemberTagOfAFreshlyLevelledFleet() {
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        NpcFleetLeveller.ensure(fleet("near-fleet", List.of(member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true), second),
                location, new Vector2f(100f, 0f)));
        return NpcTreeTag.find(second.getVariant());
    }

    @Test
    void aFleetThatLeavesBeforeItsQueuedTreesAreBuiltIsDropped() {
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        AtomicLong clockNanos = new AtomicLong();
        NpcFleetSweepScript script = new NpcFleetSweepScript(() -> clockNanos.addAndGet(NpcFleetSweepScript.GENERATION_BUDGET_NANOS));
        script.advance(0f);
        when(nearFleet.getContainingLocation()).thenReturn(null);

        script.advance(0.01f);

        assertNull(NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void theSweepSkipsAFleetWhoseMembersAndVariantsAreUnchanged() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(near), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = new NpcFleetSweepScript(() -> 0L);
        script.advance(0f);
        Mockito.clearInvocations(nearFleet.getMemoryWithoutUpdate());

        script.advance(NpcFleetSweepScript.CHECK_INTERVAL_SECONDS);

        Mockito.verify(nearFleet.getMemoryWithoutUpdate(), Mockito.never()).get(NpcTreeRecords.MEMORY_KEY);
    }

    @Test
    void theSweepLevelsAMemberThatJoinedSinceTheLastSweep() {
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        List<FleetMemberAPI> members = new ArrayList<>(List.of(first));
        CampaignFleetAPI nearFleet = fleet("near-fleet", members, location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = new NpcFleetSweepScript(() -> 0L);
        script.advance(0f);
        FleetMemberAPI joined = member("joined", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        members.add(joined);

        script.advance(NpcFleetSweepScript.CHECK_INTERVAL_SECONDS);

        assertNotNull(NpcTreeTag.find(joined.getVariant()));
    }

    @Test
    void theSweepRetagsAMemberWhoseVariantWasSwappedOrStrippedOfItsTree() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(near), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = new NpcFleetSweepScript(() -> 0L);
        script.advance(0f);
        String treeTag = NpcTreeTag.find(near.getVariant());
        ShipVariantAPI swappedVariant = statefulVariant(new LinkedHashSet<>(), new ArrayList<>());
        when(near.getVariant()).thenReturn(swappedVariant);

        script.advance(NpcFleetSweepScript.CHECK_INTERVAL_SECONDS);

        assertEquals(treeTag, NpcTreeTag.find(swappedVariant));
        NpcTreeTag.removeAll(swappedVariant);
        swappedVariant.removeMod(SkillTreeHullMod.ID);

        script.advance(NpcFleetSweepScript.CHECK_INTERVAL_SECONDS);

        assertEquals(treeTag, NpcTreeTag.find(swappedVariant));
    }

    @Test
    void theSweepLevelsAFleetOnceNpcTreesAreSwitchedBackOn() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(near), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = new NpcFleetSweepScript(() -> 0L);
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.ENABLED_FIELD_ID)).thenReturn(false);
        script.advance(0f);
        assertNull(NpcTreeTag.find(near.getVariant()));
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.ENABLED_FIELD_ID)).thenReturn(true);

        script.advance(NpcFleetSweepScript.CHECK_INTERVAL_SECONDS);

        assertNotNull(NpcTreeTag.find(near.getVariant()));
    }

    @Test
    void openingAnEncounterDialogWithAFleetLevelsTheFleetsAroundThePlayer() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI target = fleet("target", List.of(near), location, new Vector2f(50f, 0f));
        when(location.getFleets()).thenReturn(List.of(target));
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(target);

        new NpcFleetDialogListener().reportShownInteractionDialog(dialog);

        assertNotNull(NpcTreeTag.find(near.getVariant()));
    }

    @Test
    void openingADialogWithSomethingOtherThanAFleetDoesNothing() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearby = fleet("nearby", List.of(near), location, new Vector2f(50f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearby));
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(mock(SectorEntityToken.class));

        new NpcFleetDialogListener().reportShownInteractionDialog(dialog);

        assertNull(NpcTreeTag.find(near.getVariant()));
    }

    @Test
    void theInflationListenerLevelsTheInflatedFleet() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);

        new NpcFleetInflationListener().reportFleetInflated(fleet, null);

        assertNotNull(NpcTreeTag.find(officered.getVariant()));
    }

    @Test
    void aFactionShipSocketsItsFactionsRealAnchorToReachANotableInItsVolume() throws Exception {
        SkillTree.register(new SkillNode("socket_1", type("socket", SkillTier.SOCKET).build(), List.of("a_1"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("core")));
        SkillTree.register(new SkillNode("gate_far", type("wormhole_exit", SkillTier.WORMHOLE_EXIT).build(), List.of(), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        SkillTree.register(new SkillNode("hegemony_notable", type("pride", SkillTier.NOTABLE).build(), List.of("gate_far"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        NpcFactionVolumes.register(new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        WormholeAnchorDefinitions.register(new JSONArray().put(new JSONObject().put("id", "wormhole_anchor_hegemony").put("volume", "hegemony")
                .put("exit_node", "gate_far").put("name", "Hegemony Anchor").put("icon", "graphics/exiledSector/tree/base/nav_relay.png").put("rarity", "10")
                .put("description", "Opens a wormhole.")));
        WormholeAnchorLinks.install();
        try {
            FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
            CampaignFleetAPI fleet = fleetOf(officered);
            when(fleet.getFaction().getId()).thenReturn("hegemony");

            NpcFleetLeveller.ensure(fleet);

            String tag = NpcTreeTag.find(officered.getVariant());
            assertTrue(tag.contains("socket_1") && tag.contains("gate_far") && tag.contains("hegemony_notable"), tag);
            assertTrue(tag.endsWith("|sockets:socket_1=npc:wormhole_anchor_hegemony/0"), tag);
            assertEquals("gate_far", ShipTreeLinks.anchorExit(NpcTreeTag.decode(tag), "socket_1"));
        } finally {
            AnchorLinks.install(null);
            WormholeAnchorDefinitions.clear();
            NpcItems.clearCache();
        }
    }

    @Test
    void aHullmodWhoseNodeIsOutOfReachStaysOnTheShip() {
        lunaSettingsMock.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID))
                .thenReturn(2);
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor"));
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        assertTrue(NpcTreeTag.find(officered.getVariant()).endsWith("|root_1,a_1"));
        assertTrue(hullMods.contains("heavyarmor"));
    }

    @Test
    void hullSkinsUseTheirBaseHullsDesignTypeWhenTheirOwnHasNoRoot() {
        ShipHullSpecAPI base = mock(ShipHullSpecAPI.class);
        when(base.getManufacturer()).thenReturn("Low Tech");
        ShipHullSpecAPI skin = mock(ShipHullSpecAPI.class);
        when(skin.getManufacturer()).thenReturn("Luddic Path");
        when(skin.getBaseHull()).thenReturn(base);
        ShipHullSpecAPI midline = mock(ShipHullSpecAPI.class);
        when(midline.getManufacturer()).thenReturn("Midline");
        when(midline.getBaseHull()).thenReturn(base);

        assertEquals("Low Tech", NpcFleetLeveller.designType(skin));
        assertEquals("Midline", NpcFleetLeveller.designType(midline));
        assertNull(NpcFleetLeveller.designType(null));
    }

    @Test
    void aShipFittedWithConvertedHangarSwapsItForTheHangarNode() {
        SkillTree.register(new SkillNode("hangar_1", type("hangar", SkillTier.KEYSTONE).tags(List.of("req_no_strikecraft_bays"))
                .exclusiveHullModIds(List.of("converted_hangar")).build(), List.of("root_1"), 0f, 0f));
        Set<String> hullMods = new LinkedHashSet<>(List.of("converted_hangar"));
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat bays = new MutableStat(0f);
        bays.modifyFlat("converted_hangar", 1f);
        when(stats.getNumFighterBays()).thenReturn(bays);
        when(officered.getStats()).thenReturn(stats);
        when(officered.getNumFlightDecks()).thenReturn(1);

        NpcFleetLeveller.ensure(fleetOf(officered));

        assertTrue(NpcTreeTag.find(officered.getVariant()).contains("hangar_1"));
        assertFalse(hullMods.contains("converted_hangar"));
    }

    private int levelForChartTier(int chartTier, boolean boss) {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        fleet.getMemoryWithoutUpdate().set(ChartIds.TIER_MEMORY_KEY, chartTier);
        if (boss) {
            fleet.getMemoryWithoutUpdate().set(ChartIds.BOSS_MEMORY_KEY, true);
        }
        NpcFleetLeveller.ensure(fleet);
        return NpcTreeTag.decode(NpcTreeTag.find(officered.getVariant())).getAllocatedNodeIds().size() - 1;
    }

    @Test
    void chartFleetsSeedTheirTreesFromTheChartNotFromRandomFleetAndShipIds() {
        String previous = "armor_1";
        for (int i = 0; i < 12; i++) {
            String id = "branch_" + i;
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(i % 2 == 0 ? "a_1" : previous), 0f, 0f));
            previous = id;
        }
        List<String> trees = new ArrayList<>();
        for (String ids : List.of("first", "second")) {
            FleetMemberAPI officered = member("ship_" + ids, statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
            CampaignFleetAPI fleet = fleet("fleet_" + ids, List.of(officered), location, new Vector2f(100f, 0f));
            fleet.getMemoryWithoutUpdate().set(ChartIds.TIER_MEMORY_KEY, 8);
            fleet.getMemoryWithoutUpdate().set(ChartIds.SEED_MEMORY_KEY, "chartseed");
            NpcFleetLeveller.ensure(fleet);
            trees.add(NpcTreeTag.find(officered.getVariant()));
        }

        assertNotNull(trees.get(0));
        assertEquals(trees.get(0), trees.get(1));
    }

    @Test
    void chartFleetsRollTheirTiersFixedLevelsWhateverThePlayerFleetIs() {
        String previous = "armor_1";
        for (int i = 0; i < 60; i++) {
            String id = "chain_" + i;
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f));
            previous = id;
        }
        when(playerStats.getLevel()).thenReturn(10);

        int tierOne = levelForChartTier(1, false);
        int tierFifteen = levelForChartTier(15, false);
        int tierFifteenBoss = levelForChartTier(15, true);

        assertTrue(tierOne >= 26 && tierOne <= 29, "tier 1 rolled level " + tierOne);
        assertTrue(tierFifteen >= 47 && tierFifteen <= ShipLevelConfig.DEFAULT_MAX_LEVEL, "tier 15 rolled level " + tierFifteen);
        assertEquals(tierFifteen + 1, tierFifteenBoss);
        lunaSettingsMock.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, ShipLevelConfig.MAX_LEVEL_FIELD_ID)).thenReturn(20);
        assertEquals(20, levelForChartTier(15, false));
        assertEquals(21, levelForChartTier(15, true));
    }

    private void registerLongChain() {
        String previous = "armor_1";
        for (int i = 0; i < 50; i++) {
            String id = "chain_" + i;
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f));
            previous = id;
        }
    }

    private String treeForFaction(boolean pirateBehavior, boolean aiCommander) {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        when(fleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(pirateBehavior);
        PersonAPI commander = mock(PersonAPI.class);
        when(commander.isAICore()).thenReturn(aiCommander);
        when(fleet.getCommander()).thenReturn(commander);
        NpcFleetLeveller.ensure(fleet);
        return NpcTreeTag.find(officered.getVariant());
    }

    private static int nodesBesidesRoot(String tag) {
        return NpcTreeTag.decode(tag).getAllocatedNodeIds().size() - 1;
    }

    @Test
    void openWorldTreesNeverGrowPastTheirCategoryCap() {
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(45);

        assertEquals(15, nodesBesidesRoot(treeForFaction(true, false)));
        assertEquals(25, nodesBesidesRoot(treeForFaction(false, false)));
        assertEquals(35, nodesBesidesRoot(treeForFaction(true, true)));
    }

    @Test
    void withLevelCapsSwitchedOffOpenWorldTreesFollowYourFleetPastTheCategoryCaps() {
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.LEVEL_CAPS_FIELD_ID)).thenReturn(false);
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(45);

        assertTrue(nodesBesidesRoot(treeForFaction(true, false)) > 15);
        assertTrue(nodesBesidesRoot(treeForFaction(false, false)) > 25);
    }

    @Test
    void aFixedRangeFactionIgnoresThePlayersFleetAndCarriesItsRecoveryRule() throws Exception {
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(1);
        NpcLevelCaps.register(new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"cap\": \"15\", \"min\": \"10\","
                + " \"mode\": \"fixed\", \"keep_tree\": \"wipe\"}]"));

        String pirateTree = treeForFaction(true, false);
        int pirateNodes = nodesBesidesRoot(pirateTree);

        assertTrue(pirateNodes >= 10 && pirateNodes <= 15, "rolled " + pirateNodes);
        assertTrue(nodesBesidesRoot(treeForFaction(false, false)) < 10);
    }

    @Test
    void aWipeRuleIsTaggedOnTheLevelledShip() throws Exception {
        NpcLevelCaps.register(new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"keep_tree\": \"wipe\"}]"));
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI pirateFleet = fleetOf(officered);
        when(pirateFleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(true);

        NpcFleetLeveller.ensure(pirateFleet);

        assertFalse(NpcLevelCaps.keepsTreeOnRecovery(officered.getVariant()));
    }

    @Test
    void anEliteFactionGivesEveryShipATreeAndTagsItsShare() throws Exception {
        setOtherShipChance(0);
        NpcLevelCaps.register(new JSONArray("[{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]"));
        FleetMemberAPI eliteCrew = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);
        CampaignFleetAPI eliteFleet = fleetOf(eliteCrew);
        when(eliteFleet.getFaction().getId()).thenReturn("omega");
        FleetMemberAPI regularCrew = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);
        CampaignFleetAPI regularFleet = fleetOf(regularCrew);
        when(regularFleet.getFaction().getId()).thenReturn("hegemony");

        NpcFleetLeveller.ensure(eliteFleet);
        NpcFleetLeveller.ensure(regularFleet);

        assertNotNull(NpcTreeTag.find(eliteCrew.getVariant()));
        assertEquals(1f, NpcLevelCaps.eliteShareOf(eliteCrew.getVariant()));
        assertEquals(NpcTreeRecords.NOT_LEVELLED, records(regularFleet).get("m1"));
        assertEquals(0f, NpcLevelCaps.eliteShareOf(regularCrew.getVariant()));
    }

    @Test
    void levelledShipsCarryTheirFleetsCapSoMergedBattleFleetsKeepIt() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI pirateFleet = fleetOf(officered);
        when(pirateFleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(true);
        NpcFleetLeveller.ensure(pirateFleet);
        CampaignFleetAPI combinedFleet = fleetOf();
        FleetDataAPI combinedFleetData = mock(FleetDataAPI.class);
        when(combinedFleetData.getFleet()).thenReturn(combinedFleet);
        when(officered.getFleetData()).thenReturn(combinedFleetData);

        assertEquals(15, NpcLevelCaps.capFor(officered, officered.getVariant()));
        assertEquals(25, NpcLevelCaps.capFor(officered));
    }

    @Test
    void aBountyFleetRisesToItsBountyCapAndItsFlagshipGetsThreeMoreLevels() {
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(45);
        FleetMemberAPI flagship = member("boss", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        when(flagship.isFlagship()).thenReturn(true);
        FleetMemberAPI escort = member("escort", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI bountyFleet = fleetOf(flagship, escort);
        when(bountyFleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(true);
        when(bountyFleet.hasTag("MagicLib_Bounty_target_fleet")).thenReturn(true);

        NpcFleetLeveller.ensure(bountyFleet);

        assertEquals(28, nodesBesidesRoot(NpcTreeTag.find(flagship.getVariant())));
        assertEquals(25, nodesBesidesRoot(NpcTreeTag.find(escort.getVariant())));
        assertEquals(28, NpcLevelCaps.capFor(flagship, flagship.getVariant()));
        assertEquals(25, NpcLevelCaps.capFor(escort, escort.getVariant()));
    }

    @Test
    void belowTheCapTheRollStillMirrorsThePlayer() {
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(10);

        String pirateTree = treeForFaction(true, false);

        assertEquals(pirateTree, treeForFaction(true, true));
        assertTrue(nodesBesidesRoot(pirateTree) >= 8 && nodesBesidesRoot(pirateTree) <= 12, pirateTree);
    }

    @Test
    void chartFleetsIgnoreTheCategoryCap() {
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(45);
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        when(fleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(true);
        fleet.getMemoryWithoutUpdate().set(ChartIds.TIER_MEMORY_KEY, 15);

        NpcFleetLeveller.ensure(fleet);

        assertTrue(nodesBesidesRoot(NpcTreeTag.find(officered.getVariant())) > 15);
    }

    private static FleetMemberAPI stationMember(String id) {
        FleetMemberAPI station = member(id, statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);
        when(station.isStation()).thenReturn(true);
        return station;
    }

    private CampaignFleetAPI stationFleet(List<FleetMemberAPI> members, boolean aiCommander) {
        CampaignFleetAPI stationFleet = fleet("station-1", members, location, new Vector2f(100f, 0f));
        when(stationFleet.isStationMode()).thenReturn(true);
        PersonAPI commander = mock(PersonAPI.class);
        when(commander.isAICore()).thenReturn(aiCommander);
        when(stationFleet.getCommander()).thenReturn(commander);
        return stationFleet;
    }

    private static String capTag(FleetMemberAPI member) {
        return member.getVariant().getTags().stream().filter(tag -> tag.startsWith(NpcLevelCaps.TAG_PREFIX)).findFirst().orElse(null);
    }

    @Test
    void aStationIsLevelledWhateverTheChoiceTogglesAndAnUpgradedStationGetsItsOwnTree() {
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.OFFICERED_SHIPS_FIELD_ID)).thenReturn(false);
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.FLAGSHIP_FIELD_ID)).thenReturn(false);
        setOtherShipChance(0);
        FleetMemberAPI orbitalStation = stationMember("orbital");
        List<FleetMemberAPI> members = new ArrayList<>(List.of(orbitalStation));
        CampaignFleetAPI stationFleet = stationFleet(members, false);

        NpcFleetLeveller.ensure(stationFleet);
        FleetMemberAPI battlestation = stationMember("battlestation");
        members.set(0, battlestation);
        NpcFleetLeveller.ensure(stationFleet);

        assertNotNull(NpcTreeTag.find(orbitalStation.getVariant()));
        assertNotNull(NpcTreeTag.find(battlestation.getVariant()));
        assertTrue(NpcTreeRecords.isLevelled(records(stationFleet).get("battlestation")));
    }

    @Test
    void anAiCommandedStationTakesTheAiCapAndAMarketStationItsFactions() {
        FleetMemberAPI nexus = stationMember("nexus");
        FleetMemberAPI marketStation = stationMember("market");

        NpcFleetLeveller.ensure(stationFleet(List.of(nexus), true));
        NpcFleetLeveller.ensure(stationFleet(List.of(marketStation), false));

        assertEquals(NpcLevelCaps.TAG_PREFIX + "35", capTag(nexus));
        assertEquals(NpcLevelCaps.TAG_PREFIX + "25", capTag(marketStation));
    }

    @Test
    void turningStationsOffLeavesAStationFleetUntouched() {
        lunaSettingsMock.when(() -> LunaSettings.getBoolean("exiledSector", NpcTreeConfig.STATIONS_FIELD_ID)).thenReturn(false);
        FleetMemberAPI station = stationMember("orbital");

        NpcFleetLeveller.ensure(stationFleet(List.of(station), false));

        assertNull(NpcTreeTag.find(station.getVariant()));
    }
}
