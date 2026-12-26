package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.integration.IntegratedEffects;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.level.NpcLevelCategory;
import exiledsector.skills.npc.level.NpcElite;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.level.TestLevelCaps;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Mockito;
import exiledsector.skills.npc.fleet.NpcFleetInflationListener;

import java.util.ArrayList;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerTest {

    private final AtomicLong sweepClockNanos = new AtomicLong();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MutableCharacterStatsAPI playerStats;
    private CampaignFleetAPI playerFleet;
    private LocationAPI location;

    @BeforeEach
    void setUp() {
        SkillTree.register(new SkillNode("root_1", type("root", SkillTier.ROOT).build(), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("a_1", type("a", SkillTier.SMALL).build(), List.of("root_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("armor_1", type("heavyarmor", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("heavyarmor")).build(), List.of("a_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));

        playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        location = mock(LocationAPI.class);
        playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(location);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("SEED-1");
        game.luna().set(NpcTreeConfig.LEVEL_CAPS_FIELD_ID, true);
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
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.isDefault()).thenReturn(!officered);
        return TestMember.member(id).variant(variant).captain(captain).build();
    }

    private static CampaignFleetAPI fleet(String id, List<FleetMemberAPI> members, LocationAPI location, Vector2f position) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getId()).thenReturn(id);
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(position);
        when(fleet.getVisibilityLevelToPlayerFleet()).thenReturn(SectorEntityToken.VisibilityLevel.SENSOR_CONTACT);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(members);
        when(fleet.getFleetData()).thenReturn(fleetData);
        FactionAPI faction = mock(FactionAPI.class);
        when(fleet.getFaction()).thenReturn(faction);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(Mockito.spy(new Memory()));
        return fleet;
    }

    private CampaignFleetAPI fleetOf(FleetMemberAPI... members) {
        return fleet("fleet-1", List.of(members), location, new Vector2f(100f, 0f));
    }

    private static Map<String, String> records(CampaignFleetAPI fleet) {
        return NpcTreeRecords.of(fleet.getMemoryWithoutUpdate());
    }

    private void setOtherShipChance(int percent) {
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, percent);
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
        game.luna().set(ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID, 2);
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        assertTrue(NpcTreeTag.find(officered.getVariant()).endsWith("|root_1,a_1"));
    }

    @Test
    void theTreeShareOfOpFreedByAStrippedHullmodIsSpentOnExtraTreeNodes() {
        String previous = "armor_1";
        for (String id : List.of("b_1", "c_1", "d_1", "e_1", "f_1", "g_1")) {
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
            previous = id;
        }
        when(playerStats.getLevel()).thenReturn(2);
        when(game.hullMod("heavyarmor").getCostFor(HullSize.DESTROYER)).thenReturn(10);
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor"));
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        String tag = NpcTreeTag.find(officered.getVariant());
        int opCostPerNode = SkillNodeOpCost.perNode(HullSize.DESTROYER);
        assertEquals((int) (NpcFreedOp.PAID_NODE_OP_SHARE * 10) / opCostPerNode * opCostPerNode, ShipTrees.getSpentOp(NpcTreeTag.decode(tag), opCostPerNode));
        assertFalse(hullMods.contains("heavyarmor"));
    }

    @Test
    void opLeftOverAfterWeaponsAndHullModsNeverBuysTreeNodes() {
        String previous = "armor_1";
        for (String id : List.of("b_1", "c_1", "d_1", "e_1", "f_1", "g_1")) {
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
            previous = id;
        }
        when(playerStats.getLevel()).thenReturn(2);
        ShipVariantAPI variant = statefulVariant(new LinkedHashSet<>(), new ArrayList<>());
        when(variant.getHullSpec().getOrdnancePoints(any())).thenReturn(100);
        FleetMemberAPI officered = member("m1", variant, true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        String tag = NpcTreeTag.find(officered.getVariant());
        assertEquals(0, ShipTrees.getSpentOp(NpcTreeTag.decode(tag), SkillNodeOpCost.perNode(HullSize.DESTROYER)));
    }

    @Test
    void theDecisionIsStoredInFleetMemoryAndNeverRerolled() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);

        NpcFleetLeveller.ensure(fleet);
        String firstRecord = records(fleet).get("m1");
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
    void aNodeClashingWithAnSModFromInflationIsDroppedFromTheTree() {
        Set<String> hullMods = new LinkedHashSet<>();
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = statefulVariant(hullMods, tags);
        FleetMemberAPI officered = member("m1", variant, true);
        CampaignFleetAPI fleet = fleetOf(officered);
        NpcFleetLeveller.ensure(fleet);
        assertTrue(NpcTreeTag.find(variant).endsWith("|root_1,a_1,armor_1"));

        hullMods.clear();
        hullMods.add("heavyarmor");
        when(variant.getSMods()).thenReturn(new LinkedHashSet<>(Set.of("heavyarmor")));
        tags.clear();
        new NpcFleetInflationListener().reportFleetInflated(fleet, null);

        String tag = NpcTreeTag.find(variant);
        assertTrue(tag.endsWith("|root_1,a_1"), tag);
        assertEquals(tag, records(fleet).get("m1"));
        assertTrue(hullMods.contains("heavyarmor"));
    }

    @Test
    void inflationReappliesGrownTreesAndLeavesMissingOnesToTheSweep() {
        List<String> grownTags = new ArrayList<>();
        FleetMemberAPI grown = member("grown", statefulVariant(new LinkedHashSet<>(), grownTags), true);
        List<FleetMemberAPI> members = new ArrayList<>(List.of(grown));
        CampaignFleetAPI fleet = fleet("inflating-fleet", members, location, new Vector2f(100f, 0f));
        NpcFleetLeveller.ensure(fleet);
        String grownTag = NpcTreeTag.find(grown.getVariant());
        FleetMemberAPI missing = member("missing", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        members.add(missing);
        grownTags.clear();

        new NpcFleetInflationListener().reportFleetInflated(fleet, null);

        assertEquals(grownTag, NpcTreeTag.find(grown.getVariant()));
        assertNull(NpcTreeTag.find(missing.getVariant()));
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));
        new NpcFleetSweepScript(() -> 0L).advance(0f);
        assertNotNull(NpcTreeTag.find(missing.getVariant()));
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
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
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

        game.luna().set(NpcTreeConfig.STATIONS_FIELD_ID, false);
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
    void theSweepOnlyLevelsFleetsThePlayerCanSense() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI far = member("far", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(near), location, new Vector2f(3000f, 0f));
        CampaignFleetAPI farFleet = fleet("far-fleet", List.of(far), location, new Vector2f(5000f, 0f));
        when(farFleet.getVisibilityLevelToPlayerFleet()).thenReturn(SectorEntityToken.VisibilityLevel.NONE);
        when(location.getFleets()).thenReturn(List.of(playerFleet, nearFleet, farFleet));

        new NpcFleetSweepScript(() -> 0L).advance(0f);

        assertNotNull(NpcTreeTag.find(near.getVariant()));
        assertNull(NpcTreeTag.find(far.getVariant()));
    }

    @Test
    void aDialogWithAnNpcFleetLevelsItAtOnceAndLeavesTheFleetsAroundItToTheTimedSweep() {
        FleetMemberAPI met = member("met", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI nearby = member("nearby", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI metFleet = fleet("met-fleet", List.of(met), location, new Vector2f(100f, 0f));
        CampaignFleetAPI nearbyFleet = fleet("nearby-fleet", List.of(nearby), location, new Vector2f(200f, 0f));
        NpcFleetSweepScript sweep = sweepPastItsFirstCheck();
        when(location.getFleets()).thenReturn(List.of(playerFleet, metFleet, nearbyFleet));

        new NpcFleetDialogListener(sweep).reportShownInteractionDialog(dialogWith(metFleet));

        assertNotNull(NpcTreeTag.find(met.getVariant()));
        assertNull(NpcTreeTag.find(nearby.getVariant()));
        sweep.advance(0f);
        assertNotNull(NpcTreeTag.find(nearby.getVariant()));
    }

    @Test
    void aDialogAimedAtThePlayerFleetLevelsNothing() {
        FleetMemberAPI nearby = member("nearby", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearbyFleet = fleet("nearby-fleet", List.of(nearby), location, new Vector2f(200f, 0f));
        NpcFleetSweepScript sweep = sweepPastItsFirstCheck();
        when(location.getFleets()).thenReturn(List.of(playerFleet, nearbyFleet));

        new NpcFleetDialogListener(sweep).reportShownInteractionDialog(dialogWith(playerFleet));
        sweep.advance(0f);

        assertNull(NpcTreeTag.find(nearby.getVariant()));
    }

    private NpcFleetSweepScript sweepPastItsFirstCheck() {
        when(location.getFleets()).thenReturn(List.of(playerFleet));
        NpcFleetSweepScript sweep = new NpcFleetSweepScript(() -> 0L);
        sweep.advance(0f);
        return sweep;
    }

    private static InteractionDialogAPI dialogWith(CampaignFleetAPI target) {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(target);
        return dialog;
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
        assertTrue(script.runWhilePaused());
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

    private NpcFleetSweepScript oneStepPerFrameSweep() {
        return new NpcFleetSweepScript(() -> sweepClockNanos.addAndGet(NpcFleetSweepScript.GENERATION_BUDGET_NANOS));
    }

    private int advanceUntilTagged(NpcFleetSweepScript script, FleetMemberAPI member) {
        int frames = 0;
        while (NpcTreeTag.find(member.getVariant()) == null) {
            assertTrue(frames < 10_000, "tree never finished growing");
            sweepClockNanos.addAndGet(NpcFleetSweepScript.BUDGET_REFILL_NANOS);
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
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
        script.advance(0f);
        assertNull(NpcTreeTag.find(near.getVariant()));
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, true);
        NpcTreeConfig.reloadSettings();

        script.advance(NpcFleetSweepScript.CHECK_INTERVAL_SECONDS);

        assertNotNull(NpcTreeTag.find(near.getVariant()));
    }

    @Test
    void openingADialogWithSomethingOtherThanAFleetDoesNothing() {
        FleetMemberAPI near = member("near", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearby = fleet("nearby", List.of(near), location, new Vector2f(50f, 0f));
        NpcFleetSweepScript sweep = sweepPastItsFirstCheck();
        when(location.getFleets()).thenReturn(List.of(nearby));
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(mock(SectorEntityToken.class));

        new NpcFleetDialogListener(sweep).reportShownInteractionDialog(dialog);
        sweep.advance(0f);

        assertNull(NpcTreeTag.find(near.getVariant()));
    }

    private static void registerHegemonyVolume() {
        for (String notableId : List.of("heg_notable_a", "heg_notable_b", "heg_notable_c", "heg_notable_d")) {
            SkillTree.register(new SkillNode(notableId, type(notableId + "_type", SkillTier.NOTABLE).build(), List.of(), 0f, 0f,
                    SkillNodeDecoration.NONE, List.of("hegemony")));
            SkillTree.register(new SkillNode(notableId + "_lead", type(notableId + "_lead_type", SkillTier.SMALL).build(), List.of(notableId), 0f, 0f,
                    SkillNodeDecoration.NONE, List.of("hegemony")));
        }
    }

    private static List<String> volumeGrants(CampaignFleetAPI fleet, String memberId) {
        NpcGrantSet set = NpcGrants.recorded(fleet).set(NpcVolumeGrants.originFor("hegemony"));
        return set == null ? List.of() : set.memberGrants(memberId).nodeIds();
    }

    private CampaignFleetAPI routeFleet(String fleetId, String memberId, String routeSeed) {
        PersonAPI captain = mock(PersonAPI.class);
        FleetMemberAPI officered = TestMember.member(memberId).shipName("HSS Constant").captain(captain)
                .variant(statefulVariant(new LinkedHashSet<>(), new ArrayList<>())).build();
        CampaignFleetAPI fleet = fleet(fleetId, List.of(officered), location, new Vector2f(100f, 0f));
        when(fleet.getFaction().getId()).thenReturn("hegemony");
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, routeSeed);
        return fleet;
    }

    @Test
    void aFactionShipIsGrantedItsVolumesNodesOutsideItsTreeAndNeverSocketsAnAnchor() throws Exception {
        registerHegemonyVolume();
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        when(fleet.getFaction().getId()).thenReturn("hegemony");

        NpcFleetLeveller.ensure(fleet);

        String tag = NpcTreeTag.find(officered.getVariant());
        List<String> granted = volumeGrants(fleet, "m1");
        assertFalse(granted.isEmpty());
        for (String nodeId : granted) {
            assertEquals("hegemony", SkillTree.get(nodeId).getVolume());
            assertFalse(tag.contains(nodeId), tag);
        }
        assertFalse(tag.contains("sockets:"), tag);
        assertTrue(officered.getVariant().hasHullMod(SkillTreeHullMod.ID));
    }

    @Test
    void aShipOfAFactionWithoutAVolumeIsGrantedNothing() throws Exception {
        registerHegemonyVolume();
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        when(fleet.getFaction().getId()).thenReturn(Factions.INDEPENDENT);

        NpcFleetLeveller.ensure(fleet);

        assertNotNull(NpcTreeTag.find(officered.getVariant()));
        assertTrue(NpcGrants.recorded(fleet).isEmpty());
    }

    @Test
    void aRespawnedRouteFleetIsGrantedTheSameVolumeNodesThoughItsShipsHaveNewIds() throws Exception {
        registerHegemonyVolume();
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        CampaignFleetAPI first = routeFleet("fleet-1", "m1", "route7");
        CampaignFleetAPI respawned = routeFleet("fleet-2", "m2", "route7");

        NpcFleetLeveller.ensure(first);
        NpcFleetLeveller.ensure(respawned);

        assertFalse(volumeGrants(first, "m1").isEmpty());
        assertEquals(volumeGrants(first, "m1"), volumeGrants(respawned, "m2"));
    }

    @Test
    void anOlderNpcTreeWithASocketedAnchorKeepsItUntilItsTreeIsRebuilt() throws Exception {
        registerHegemonyVolume();
        SkillTree.register(new SkillNode("stable_1", type("stable_location", SkillTier.STABLE_LOCATION).build(), List.of("a_1"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("core")));
        SkillTree.register(new SkillNode("gate_far", type("wormhole_exit", SkillTier.WORMHOLE_EXIT).build(), List.of(), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        SkillTree.register(new SkillNode("hegemony_notable", type("pride", SkillTier.NOTABLE).build(), List.of("gate_far"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        WormholeAnchorDefinitions.register(new JSONArray().put(new JSONObject().put("id", "wormhole_anchor_hegemony").put("volume", "hegemony")
                .put("exit_node", "gate_far").put("name", "Hegemony Anchor").put("icon", "graphics/exiledSector/tree/base/nav_relay.png").put("rarity", "10")
                .put("description", "Opens a wormhole.")));
        WormholeAnchorLinks.install();
        String olderTag = NpcTreeTag.PREFIX + "generated|5|root_1,a_1,stable_1,gate_far,hegemony_notable|sockets:stable_1=npc:wormhole_anchor_hegemony/0";
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        when(fleet.getFaction().getId()).thenReturn("hegemony");
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put("m1", olderTag);

        NpcFleetLeveller.ensure(fleet);

        assertEquals(olderTag, records(fleet).get("m1"));
        assertEquals(olderTag, NpcTreeTag.find(officered.getVariant()));
        assertTrue(volumeGrants(fleet, "m1").isEmpty());
        ShipSkillData decoded = NpcTreeTag.decode(olderTag);
        assertEquals("npc:wormhole_anchor_hegemony/0", decoded.getSocketedItems().get("stable_1"));
        assertTrue(NpcItems.isAnchor(decoded.getSocketedItems().get("stable_1")));
        assertEquals("gate_far", ShipTreeLinks.anchorExit(decoded, "stable_1"));
        assertTrue(decoded.isAllocated("hegemony_notable"));
    }

    @Test
    void aShipLeftWithoutATreeIsStillGrantedItsVolumesNodesAndCarriesTheHullModForThem() throws Exception {
        registerHegemonyVolume();
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        setOtherShipChance(0);
        Set<String> hullMods = new LinkedHashSet<>();
        FleetMemberAPI regular = member("m1", statefulVariant(hullMods, new ArrayList<>()), false);
        CampaignFleetAPI fleet = fleetOf(regular);
        when(fleet.getFaction().getId()).thenReturn("hegemony");

        NpcFleetLeveller.ensure(fleet);

        assertEquals(NpcTreeRecords.NOT_LEVELLED, records(fleet).get("m1"));
        assertNull(NpcTreeTag.find(regular.getVariant()));
        assertFalse(volumeGrants(fleet, "m1").isEmpty());
        assertTrue(hullMods.contains(SkillTreeHullMod.ID));
    }

    @Test
    void aCivilianShipIsNeverGrantedVolumeNodes() throws Exception {
        registerHegemonyVolume();
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        setOtherShipChance(0);
        Set<String> hullMods = new LinkedHashSet<>();
        FleetMemberAPI freighter = TestMember.member("m1").variant(statefulVariant(hullMods, new ArrayList<>())).civilian().build();
        CampaignFleetAPI fleet = fleetOf(freighter);
        when(fleet.getFaction().getId()).thenReturn("hegemony");

        NpcFleetLeveller.ensure(fleet);

        assertTrue(volumeGrants(fleet, "m1").isEmpty());
        assertFalse(hullMods.contains(SkillTreeHullMod.ID));
    }

    @Test
    void aHullmodWhoseNodeIsOutOfReachStaysOnTheShip() {
        game.luna().set(ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID, 2);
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
                .exclusiveHullModIds(List.of("converted_hangar")).build(), List.of("root_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        Set<String> hullMods = new LinkedHashSet<>(List.of("converted_hangar"));
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);
        officered.getStats().getNumFighterBays().modifyFlat("converted_hangar", 1f);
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
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(i % 2 == 0 ? "a_1" : previous), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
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
    void chartFleetsRollTheirTiersFixedLevelsWhateverThePlayerFleetIsAndBossesGrowThemTowardAnEliteTree() {
        String previous = "armor_1";
        for (int i = 0; i < 60; i++) {
            String id = "chain_" + i;
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
            previous = id;
        }
        when(playerStats.getLevel()).thenReturn(10);

        int tierOne = levelForChartTier(1, false);
        int tierFifteen = levelForChartTier(15, false);
        int tierFifteenBoss = levelForChartTier(15, true);

        ChartTier firstTier = ChartTiers.forTier(1);
        assertTrue(tierOne >= firstTier.levelMin() && tierOne <= firstTier.levelMax(), "tier 1 rolled level " + tierOne);
        assertTrue(tierFifteen >= ChartTiers.forTier(15).levelMin() && tierFifteen <= ShipLevelConfig.DEFAULT_MAX_LEVEL, "tier 15 rolled level " + tierFifteen);
        assertTrue(tierFifteenBoss > tierFifteen + 1, "tier 15 boss rolled level " + tierFifteenBoss + " against " + tierFifteen);
        game.luna().set(ShipLevelConfig.MAX_LEVEL_FIELD_ID, 20);
        int cappedBoss = levelForChartTier(15, true);
        assertEquals(20, levelForChartTier(15, false));
        assertTrue(cappedBoss >= 21 && cappedBoss <= NpcElite.nodeCap(ShipLevelConfig.maxAllocatedNodesBesidesRoot(), 1f), "capped boss level " + cappedBoss);
    }

    private void registerLongChain() {
        String previous = "armor_1";
        for (int i = 0; i < 50; i++) {
            String id = "chain_" + i;
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(previous), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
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

        assertEquals(NpcLevelCategory.PIRATE.defaultCap(), nodesBesidesRoot(treeForFaction(true, false)));
        assertEquals(NpcLevelCategory.FACTION.defaultCap(), nodesBesidesRoot(treeForFaction(false, false)));
        assertEquals(NpcLevelCategory.AI.defaultCap(), nodesBesidesRoot(treeForFaction(true, true)));
    }

    @Test
    void withLevelCapsSwitchedOffOpenWorldTreesFollowYourFleetPastTheCategoryCaps() {
        game.luna().set(NpcTreeConfig.LEVEL_CAPS_FIELD_ID, false);
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(45);

        assertTrue(nodesBesidesRoot(treeForFaction(true, false)) > NpcLevelCategory.PIRATE.defaultCap());
        assertTrue(nodesBesidesRoot(treeForFaction(false, false)) > NpcLevelCategory.FACTION.defaultCap());
    }

    @Test
    void aFixedRangeFactionIgnoresThePlayersFleetAndCarriesItsRecoveryRule() throws Exception {
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(1);
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"cap\": \"15\", \"min\": \"10\","
                + " \"mode\": \"fixed\", \"keep_tree\": \"wipe\"}]"));

        String pirateTree = treeForFaction(true, false);
        int pirateNodes = nodesBesidesRoot(pirateTree);

        assertTrue(pirateNodes >= 10 && pirateNodes <= 15, "rolled " + pirateNodes);
        assertTrue(nodesBesidesRoot(treeForFaction(false, false)) < 10);
    }

    @Test
    void aWipeRuleIsTaggedOnTheLevelledShip() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"keep_tree\": \"wipe\"}]"));
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI pirateFleet = fleetOf(officered);
        when(pirateFleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(true);

        NpcFleetLeveller.ensure(pirateFleet);

        assertFalse(NpcLevelCaps.keepsTreeOnRecovery(officered.getVariant()));
    }

    @Test
    void anEliteFactionGivesEveryShipATreeAndTagsItsShare() throws Exception {
        setOtherShipChance(0);
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]"));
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
    void withLevelCapsSwitchedOffAnEliteTreeGrowsPastYourNodeCap() throws Exception {
        game.luna().set(NpcTreeConfig.LEVEL_CAPS_FIELD_ID, false).set(ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID, 10);
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]"));
        registerLongChain();
        when(playerStats.getLevel()).thenReturn(45);
        int playerNodeCap = ShipLevelConfig.maxAllocatedNodesBesidesRoot();
        FleetMemberAPI eliteCrew = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI eliteFleet = fleetOf(eliteCrew);
        when(eliteFleet.getFaction().getId()).thenReturn("omega");

        NpcFleetLeveller.ensure(eliteFleet);

        assertEquals(playerNodeCap, nodesBesidesRoot(treeForFaction(false, false)));
        assertEquals(Math.round(playerNodeCap * (1f + NpcElite.DEFAULT_NODE_CAP_BONUS_PERCENT / 100f)),
                nodesBesidesRoot(NpcTreeTag.find(eliteCrew.getVariant())));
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

        assertEquals(NpcLevelCategory.PIRATE.defaultCap(), NpcLevelCaps.capFor(officered, officered.getVariant()));
        assertEquals(NpcLevelCategory.FACTION.defaultCap(), NpcLevelCaps.capFor(officered));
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

        int flagshipCap = NpcLevelCaps.BOUNTY_TOP_CAP + NpcLevelCaps.BOUNTY_FLAGSHIP_LEVELS;
        assertEquals(flagshipCap, nodesBesidesRoot(NpcTreeTag.find(flagship.getVariant())));
        assertEquals(NpcLevelCaps.BOUNTY_TOP_CAP, nodesBesidesRoot(NpcTreeTag.find(escort.getVariant())));
        assertEquals(flagshipCap, NpcLevelCaps.capFor(flagship, flagship.getVariant()));
        assertEquals(NpcLevelCaps.BOUNTY_TOP_CAP, NpcLevelCaps.capFor(escort, escort.getVariant()));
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

        assertTrue(nodesBesidesRoot(NpcTreeTag.find(officered.getVariant())) > NpcLevelCategory.PIRATE.defaultCap());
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
        game.luna().set(NpcTreeConfig.OFFICERED_SHIPS_FIELD_ID, false);
        game.luna().set(NpcTreeConfig.FLAGSHIP_FIELD_ID, false);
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

        assertEquals(NpcLevelCaps.TAG_PREFIX + NpcLevelCategory.AI.defaultCap(), capTag(nexus));
        assertEquals(NpcLevelCaps.TAG_PREFIX + NpcLevelCategory.FACTION.defaultCap(), capTag(marketStation));
    }

    @Test
    void turningStationsOffLeavesAStationFleetUntouched() {
        game.luna().set(NpcTreeConfig.STATIONS_FIELD_ID, false);
        FleetMemberAPI station = stationMember("orbital");

        NpcFleetLeveller.ensure(stationFleet(List.of(station), false));

        assertNull(NpcTreeTag.find(station.getVariant()));
    }

    private static final class FittingInflater extends NpcFleetInflater {

        private final Runnable autofit;

        FittingInflater(Runnable autofit) {
            super(persistentParams());
            this.autofit = autofit;
        }

        private static DefaultFleetInflaterParams persistentParams() {
            DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
            params.persistent = true;
            return params;
        }

        @Override
        protected void fitMembers(CampaignFleetAPI fleet) {
            autofit.run();
        }
    }

    @Test
    void theSweepFitsWeaponsOnOneFrameAndGrowsTheTreeFromTheFittedShipOnALaterOne() {
        Set<String> hullMods = new LinkedHashSet<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        TestFleet.inflatesThrough(fleet, new FittingInflater(() -> hullMods.add("heavyarmor")), new NpcFleetInflationListener());
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));
        NpcFleetSweepScript sweep = new NpcFleetSweepScript(() -> 0L);

        sweep.advance(0f);

        assertTrue(fleet.isInflated());
        assertNull(NpcTreeTag.find(officered.getVariant()));

        sweep.advance(0f);

        assertTrue(NpcTreeTag.find(officered.getVariant()).endsWith("root_1,a_1,armor_1"));
        assertFalse(hullMods.contains("heavyarmor"));
    }

    @Test
    void theSweepLeavesAFarFleetUnfittedUntilThePlayerComesNear() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleet("fleet-1", List.of(officered), location, new Vector2f(NpcFleetSweepScript.FITTING_RANGE * 2f, 0f));
        TestFleet.inflatesThrough(fleet, new FittingInflater(() -> { }), new NpcFleetInflationListener());
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));
        NpcFleetSweepScript sweep = new NpcFleetSweepScript(() -> 0L);

        sweep.advance(0f);

        assertFalse(fleet.isInflated());
        assertNull(NpcTreeTag.find(officered.getVariant()));

        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 0f));
        sweep.advance(0f);

        assertTrue(fleet.isInflated());
    }

    @Test
    void aFleetInABattleIsFittedWhereverItIs() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleet("fleet-1", List.of(officered), location, new Vector2f(NpcFleetSweepScript.FITTING_RANGE * 2f, 0f));
        TestFleet.inflatesThrough(fleet, new FittingInflater(() -> { }), new NpcFleetInflationListener());
        when(fleet.getBattle()).thenReturn(mock(BattleAPI.class));
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));

        new NpcFleetSweepScript(() -> 0L).advance(0f);

        assertTrue(fleet.isInflated());
    }

    @Test
    void aDialogFitsWeaponsBeforeBuildingTheTree() {
        Set<String> hullMods = new LinkedHashSet<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        TestFleet.inflatesThrough(fleet, new FittingInflater(() -> hullMods.add("heavyarmor")), new NpcFleetInflationListener());

        NpcFleetLeveller.ensure(fleet);

        assertTrue(fleet.isInflated());
        assertTrue(NpcTreeTag.find(officered.getVariant()).endsWith("root_1,a_1,armor_1"));
        assertFalse(hullMods.contains("heavyarmor"));
    }

    @Test
    void aDialogGivesEveryFleetInTheBattleItsTree() {
        FleetMemberAPI target = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI ally = member("m2", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI targetFleet = fleetOf(target);
        CampaignFleetAPI allyFleet = fleet("fleet-2", List.of(ally), location, new Vector2f(200f, 0f));
        BattleAPI battle = mock(BattleAPI.class);
        when(battle.getBothSides()).thenReturn(List.of(playerFleet, targetFleet, allyFleet));
        when(targetFleet.getBattle()).thenReturn(battle);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(targetFleet);

        new NpcFleetDialogListener(new NpcFleetSweepScript(() -> 0L)).reportShownInteractionDialog(dialog);

        assertNotNull(NpcTreeTag.find(target.getVariant()));
        assertNotNull(NpcTreeTag.find(ally.getVariant()));
    }

    @Test
    void aFleetWhoseInflationIsBlockedStillGetsItsTreeAndIsNeverFitted() {
        Set<String> hullMods = new LinkedHashSet<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        TestFleet.inflatesThrough(fleet, new FittingInflater(() -> hullMods.add("heavyarmor")), new NpcFleetInflationListener());
        fleet.setInflated(Boolean.FALSE);
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));
        NpcFleetSweepScript sweep = new NpcFleetSweepScript(() -> 0L);

        sweep.advance(0f);
        sweep.advance(0f);

        assertFalse(fleet.isInflated());
        assertFalse(hullMods.contains("heavyarmor"));
        assertNotNull(NpcTreeTag.find(officered.getVariant()));
    }

    @Test
    void aVanillaInflaterLeftFromBeforeTheUpdateIsSwappedForOursWithTheSameParams() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.averageSMods = 2;
        TestFleet.inflatesThrough(fleet, new DefaultFleetInflater(params), new NpcFleetInflationListener());

        NpcInflaterAdoption.adopt(fleet);

        assertTrue(fleet.getInflater() instanceof NpcFleetInflater);
        assertSame(params, ((NpcFleetInflater) fleet.getInflater()).getParams());
    }

    @Test
    void aFleetVariantsLibFittedWithoutAutofitGetsItsTreeWithoutBeingInflatedAgain() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        TestFleet.inflatesThrough(fleet, new FittingInflater(() -> { }), new NpcFleetInflationListener());
        fleet.getMemoryWithoutUpdate().set(VariantsLibCompat.NO_AUTOFIT_APPLIED_KEY, true);
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));

        new NpcFleetSweepScript(() -> 0L).advance(0f);

        assertNotNull(NpcTreeTag.find(officered.getVariant()));
        Mockito.verify(fleet, Mockito.never()).inflateIfNeeded();
    }

    @Test
    void aFleetWithAnotherModsInflaterGrowsItsTreeWithoutBeingInflatedEarly() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        TestFleet.inflatesThrough(fleet, mock(FleetInflater.class), new NpcFleetInflationListener());
        when(location.getFleets()).thenReturn(List.of(playerFleet, fleet));

        new NpcFleetSweepScript(() -> 0L).advance(0f);

        Mockito.verify(fleet, Mockito.never()).inflateIfNeeded();
        assertNotNull(NpcTreeTag.find(officered.getVariant()));
    }

    @Test
    void aShipInABuildaroundSlotTakesItsRequiredNodesEvenCampaignOnlyOnesAndIntegratesTheOnesMarkedIntegrated() throws Exception {
        SkillTree.register(new SkillNode("b_1", type("b", SkillTier.SMALL).build(), List.of("root_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("rift_1", type("rift", SkillTier.NOTABLE)
                .integratedEffects(new IntegratedEffects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)), List.of(), List.of())).build(),
                List.of("b_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("burn_1", type("burn", SkillTier.NOTABLE).tags(List.of("campaign_only", "logistics_cap")).build(), List.of("b_1"),
                0f, 0f, SkillNodeDecoration.NONE, List.of()));
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"gunship\", \"main\": \"ballistic\", \"range\": \"mid\"}]"));
        NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"rifts\", \"nodes\": \"rift (integrated); burn\"}]"));
        NpcBuildPlans.register(new JSONArray("[{\"plan\": \"rift_line\", \"slot\": \"rifters\", \"share\": \"rest\", \"builds\": \"gunship\","
                + " \"buildaround\": \"rifts\"}]"));
        ShipVariantAPI variant = statefulVariant(new LinkedHashSet<>(), new ArrayList<>());
        NpcShipSlot.store(variant, "rift_line", "rifters", "gunship");
        FleetMemberAPI officered = member("m1", variant, true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        ShipSkillData decoded = NpcTreeTag.decode(NpcTreeTag.find(variant));
        assertTrue(decoded.isAllocated("rift_1"));
        assertTrue(decoded.isIntegrated("rift_1"));
        assertTrue(decoded.isAllocated("burn_1"));
    }
}
