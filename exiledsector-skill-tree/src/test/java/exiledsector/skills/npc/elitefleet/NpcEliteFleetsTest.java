package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.econ.impl.LionsGuardHQ;
import com.fs.starfarer.api.impl.campaign.fleets.PersonalFleetScript;
import com.fs.starfarer.api.impl.campaign.fleets.RouteManager;
import com.fs.starfarer.api.impl.campaign.fleets.RouteManager.RouteData;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.intel.events.SindrianDiktatHostileActivityFactor;
import com.fs.starfarer.api.impl.campaign.intel.group.PerseanLeagueBlockade;
import com.fs.starfarer.api.impl.campaign.missions.hub.MissionFleetAutoDespawn;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.TestCsv;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.level.TestFleetRules;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcPlanRows;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.unlock.FactionEncounterGate;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static exiledsector.skills.npc.elitefleet.TestElitePlans.PATROL_LARGE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class NpcEliteFleetsTest {

    private static final int ROLLS = 2000;
    private static final NpcBuildaroundFit.HullCheck EVERY_HULL = (buildaround, hullSpec) -> true;
    private static final String SIEGE_NAME = "Siege Line";
    private static final String PIRATE_RAIDER_NAME = "Raider Pack";
    private static final String LIONS_GUARD_PATROL_NAME = "Lion's Guard Patrol";
    private static final String LIONS_GUARD_PLAN_NAME = "Lion's Guard Retinue";
    private static final String LEVEL_ROWS = "[{\"id\": \"pirate\", \"category\": \"pirate\"}, {\"id\": \"faction\", \"category\": \"faction\"},"
            + " {\"id\": \"ai\", \"category\": \"ai\"}, {\"id\": \"hegemony\", \"elite\": \"100\"}, {\"id\": \"pirates\", \"elite\": \"100\"},"
            + " {\"id\": \"modded_navy\", \"elite\": \"100\"}, {\"id\": \"modded_drones\", \"category\": \"ai\", \"elite\": \"100\"},"
            + " {\"id\": \"sindrian_diktat\", \"elite\": \"100\"}]";
    private static final int ROUTES = 30;
    private static final String REMNANT_GATE = "gate_remnant_fought";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.loadSiegeAndRaiders(game.settings());
        TestFleetRules.load(game.settings(), new JSONArray(LEVEL_ROWS));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"},"
                + "{\"faction\": \"modded_navy\", \"volume\": \"hegemony\"}]"));
        TestCsv.serve(game.settings(), NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, new JSONArray("[{\"faction\": \"hegemony\", \"market\": \"yes\"},"
                + "{\"faction\": \"independent\", \"market\": \"yes\"}, {\"faction\": \"modded_navy\", \"market\": \"yes\"}]"));
        NpcFactionTech.load();
        Catalogue names = new Catalogue("en", Map.of("npcElitePlan.name.siege", SIEGE_NAME, "npcElitePlan.name.raiders.pirates", PIRATE_RAIDER_NAME));
        I18n.install(names, names);
    }

    private static Map<String, Integer> pickCounts(String factionId) {
        FactionAPI faction = mock(FactionAPI.class);
        Random random = new Random(11L);
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            NpcElitePlan plan = NpcEliteFleets.pick(factionId, faction, random);
            counts.merge(plan == null ? "none" : plan.id(), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void plansAreWeightedByFactionVolumeAndAnyCoversOnlyMarketFactions() {
        Map<String, Integer> hegemony = pickCounts("hegemony");
        Map<String, Integer> moddedNavy = pickCounts("modded_navy");

        assertEquals(ROLLS, hegemony.get("siege") + hegemony.get("raiders"));
        assertTrue(hegemony.get("siege") > hegemony.get("raiders") * 3);
        assertTrue(moddedNavy.get("siege") > 0 && moddedNavy.get("raiders") > 0);
        assertEquals(Map.of("raiders", ROLLS), pickCounts("independent"));
        assertEquals(Map.of("none", ROLLS), pickCounts("modded_drones"));
        assertEquals(Map.of("none", ROLLS), pickCounts("lions_guard"));
    }

    @Test
    void theSameSeedPicksTheSamePlan() {
        FactionAPI faction = mock(FactionAPI.class);
        for (long seed = 0; seed < 200; seed++) {
            assertEquals(NpcEliteFleets.pick("hegemony", faction, new Random(seed)), NpcEliteFleets.pick("hegemony", faction, new Random(seed)));
        }
    }

    @Test
    void aPlanRollsOnlyForAFactionThatKnowsAHullForEachSlotWithAMinimumShare() throws Exception {
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"carrier\", \"hulls\": \"bays\", \"main\": \"strikecraft\", \"range\": \"long\"}]"));
        NpcPlanRows.register("[{\"plan\": \"siege\", \"slot\": \"carriers\", \"share\": \"0.2\", \"builds\": \"carrier\"},"
                + "{\"plan\": \"siege\", \"slot\": \"escorts\", \"share\": \"0.25 optional\", \"builds\": \"carrier\"}]");
        NpcElitePlan siege = NpcElitePlans.byId("siege");
        ShipHullSpecAPI carrier = TestHullSpec.hullSpec("heron").fighterBays(2).build();
        ShipHullSpecAPI gunship = TestHullSpec.hullSpec("eagle").build();

        assertTrue(NpcEliteFleets.knowsHullsFor(siege, List.of(gunship, carrier), EVERY_HULL));
        assertFalse(NpcEliteFleets.knowsHullsFor(siege, List.of(gunship), EVERY_HULL));
        assertTrue(NpcEliteFleets.knowsHullsFor(NpcElitePlans.byId("raiders"), List.of(), EVERY_HULL));
    }

    @Test
    void aPlanDoesNotRollWhenNoKnownHullCanMeetTheBuildaroundOfASlotWithAMinimumShare() throws Exception {
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"gunship\", \"main\": \"ballistic\", \"range\": \"mid\"}]"));
        NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"overrides\", \"nodes\": \"safety_overrides\"}]"));
        NpcPlanRows.register("[{\"plan\": \"siege\", \"slot\": \"brawlers\", \"share\": \"0.2\", \"builds\": \"gunship\","
                + " \"buildaround\": \"overrides\"}]");
        NpcElitePlan siege = NpcElitePlans.byId("siege");
        ShipHullSpecAPI gunship = TestHullSpec.hullSpec("eagle").weaponSlots(TestWeaponSlot.slot("WS1").type(WeaponType.BALLISTIC).build()).build();

        assertTrue(NpcEliteFleets.knowsHullsFor(siege, List.of(gunship), EVERY_HULL));
        assertFalse(NpcEliteFleets.knowsHullsFor(siege, List.of(gunship), (buildaround, hullSpec) -> false));
    }

    @Test
    void aPlanWhoseMinimumShareSlotNeedsANodeBehindAnUnmetGateRollsOnlyOnceThePlayerMeetsTheGate() throws Exception {
        NodeGates.register(new JSONObject("{\"" + REMNANT_GATE + "\": {\"unlockConditions\": [{\"type\": \"remnantFought\"}]}}"));
        TestTrees.root("root_1", "Root");
        SkillTree.register(TestTrees.unregistered("spill_1", TestTrees.registered(TestTrees.type("spill", SkillTier.NOTABLE).build()),
                List.of(REMNANT_GATE), "root_1"));
        NpcShipBuilds.register(new JSONArray("[{\"build\": \"gunship\", \"main\": \"ballistic\", \"range\": \"mid\"}]"));
        NpcBuildarounds.register(new JSONArray("[{\"buildaround\": \"storm\", \"nodes\": \"spill\"}]"));
        NpcPlanRows.register("[{\"plan\": \"siege\", \"slot\": \"stormers\", \"share\": \"0.2\", \"builds\": \"gunship\","
                + " \"buildaround\": \"storm\"}]");
        NpcElitePlan siege = NpcElitePlans.byId("siege");
        ShipHullSpecAPI gunship = TestHullSpec.hullSpec("eagle").weaponSlots(TestWeaponSlot.slot("WS1").type(WeaponType.BALLISTIC).build()).build();
        NpcBuildaroundFit.HullCheck hullCheck = NpcBuildaroundFit.forFaction(null);

        assertFalse(NpcEliteFleets.knowsHullsFor(siege, List.of(gunship), hullCheck));

        game.sector().getPlayerMemoryWithoutUpdate().set(FactionEncounterGate.REMNANT.flagKey(), true);

        assertTrue(NpcEliteFleets.knowsHullsFor(siege, List.of(gunship), hullCheck));
    }

    @Test
    void anEliteFleetStoresItsSeedAndPlanAndIsRenamedByFactionAndPlan() {
        CampaignFleetAPI siegeFleet = plannedFleet("hegemony", "siege");
        CampaignFleetAPI raiderFleet = plannedFleet("pirates", "raiders");

        assertEquals(NpcEliteFleets.seedFor(siegeFleet), NpcElitePlanRecord.seedOf(siegeFleet.getMemoryWithoutUpdate()));
        verify(siegeFleet).setName(SIEGE_NAME);
        verify(raiderFleet).setName(PIRATE_RAIDER_NAME);
        assertEquals(SIEGE_NAME, NpcEliteFleets.planNameOf(siegeFleet));
    }

    @Test
    void aFleetThatIsNotEliteGetsNoPlanAndKeepsItsName() {
        for (int index = 0; index < 50; index++) {
            CampaignFleetAPI fleet = TestElitePlans.spawnedFleet(game, "independent", PATROL_LARGE, "independent_" + index);
            NpcEliteFleets.decide(fleet);

            assertTrue(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()));
            assertNull(NpcElitePlanRecord.planOf(fleet));
            verify(fleet, never()).setName(anyString());
        }
    }

    @Test
    void aPlanWithoutANameForTheFactionKeepsTheVanillaName() {
        I18n.install(new Catalogue("en", Map.of()), new Catalogue("en", Map.of()));

        CampaignFleetAPI fleet = plannedFleet("hegemony", "siege");

        verify(fleet, never()).setName(anyString());
    }

    @Test
    void aFleetDecidesOnlyOnce() {
        CampaignFleetAPI fleet = plannedFleet("hegemony", "siege");
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, "raiders");

        NpcEliteFleets.decide(fleet);

        assertEquals("raiders", NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()));
        assertFalse(NpcEliteFleets.mayDecide(fleet));
    }

    @Test
    void fleetsWithTheirOwnIdentityThatAreNotEliteAreLeftAlone() {
        CampaignFleetAPI renamed = spawned("independent", "renamed");
        when(renamed.getName()).thenReturn("Kesteven Grand Survey");
        CampaignFleetAPI untyped = spawned("independent", "untyped");
        untyped.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_FLEET_TYPE);
        CampaignFleetAPI missionFleet = spawned("independent", "mission");
        missionFleet.getMemoryWithoutUpdate().set(MemFlags.ENTITY_MISSION_IMPORTANT, true);
        CampaignFleetAPI blockadeArmada = spawned("independent", "armada");
        blockadeArmada.getMemoryWithoutUpdate().set(PerseanLeagueBlockade.ARMADA, true);
        CampaignFleetAPI raid = spawned("independent", "raid");
        raid.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_RAIDER, true);
        CampaignFleetAPI expedition = spawned("independent", "expedition");
        expedition.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_WAR_FLEET, true);
        CampaignFleetAPI hubMissionFleet = spawned("independent", "hub_mission");
        when(hubMissionFleet.hasScriptOfClass(MissionFleetAutoDespawn.class)).thenReturn(true);
        CampaignFleetAPI diktatCrisisRaider = spawned("independent", "diktat_crisis_raider");
        diktatCrisisRaider.getMemoryWithoutUpdate().set(SindrianDiktatHostileActivityFactor.RAIDER_FLEET, true);
        CampaignFleetAPI personalFleet = spawned("independent", "personal");
        when(personalFleet.getEventListeners()).thenReturn(List.of(mock(PersonalFleetScript.class)));

        for (CampaignFleetAPI fleet : new CampaignFleetAPI[]{renamed, untyped, missionFleet, blockadeArmada, raid, expedition, hubMissionFleet,
                diktatCrisisRaider, personalFleet}) {
            NpcEliteFleets.decide(fleet);
            assertFalse(NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate()), fleet.getId());
            verify(fleet, never()).setName(anyString());
        }
    }

    @Test
    void stationsAndThePlayerFleetNeverDecide() {
        CampaignFleetAPI station = spawned("hegemony", "station");
        when(station.isStationMode()).thenReturn(true);
        CampaignFleetAPI player = TestFleet.fleet().faction("hegemony").player().build();

        assertFalse(NpcEliteFleets.mayDecide(station));
        assertFalse(NpcEliteFleets.mayDecide(player));
        assertTrue(NpcEliteFleets.mayDecide(spawned("hegemony", "plain")));
    }

    @Test
    void anEliteBountyGetsAPlanButKeepsItsOwnName() {
        CampaignFleetAPI magicLibBounty = spawned("independent", "bounty");
        when(magicLibBounty.hasTag("MagicLib_Bounty_target_fleet")).thenReturn(true);
        when(magicLibBounty.getName()).thenReturn("The Butcher's Fleet");

        NpcEliteFleets.decide(magicLibBounty);

        assertNotNull(NpcElitePlanRecord.planOf(magicLibBounty));
        verify(magicLibBounty, never()).setName(anyString());
    }

    @Test
    void fleetsRespawnedFromOneRouteKeepOnePlan() throws Exception {
        game.clock();
        for (long routeSeed = 0; routeSeed < ROUTES; routeSeed++) {
            RouteData route = RouteManager.getInstance().addRoute("patrol_" + routeSeed, null, routeSeed, null, null);
            CampaignFleetAPI first = TestElitePlans.spawnedFleet(game, "hegemony", PATROL_LARGE, "first_" + routeSeed);
            CampaignFleetAPI respawned = TestElitePlans.spawnedFleet(game, "hegemony", PATROL_LARGE, "respawned_" + routeSeed);

            makeActive(route, first);
            NpcEliteFleets.decide(first);
            makeActive(route, respawned);
            NpcEliteFleets.decide(respawned);

            String planId = NpcElitePlanRecord.planIdOf(first.getMemoryWithoutUpdate());
            assertNotNull(planId);
            assertEquals(planId, NpcElitePlanRecord.planIdOf(respawned.getMemoryWithoutUpdate()), "route " + routeSeed);
            assertEquals(NpcElitePlanRecord.seedOf(first.getMemoryWithoutUpdate()), NpcElitePlanRecord.seedOf(respawned.getMemoryWithoutUpdate()));
        }
    }

    @Test
    void aLionsGuardFleetRollsAndIsNamedAsTheLionsGuard() throws Exception {
        TestElitePlans.load(game.settings(), new JSONArray("[{\"plan\": \"retinue\", \"factions\": \"lions_guard:1\"}]"));
        Catalogue names = new Catalogue("en", Map.of("npcElitePlan.name.retinue", "Retinue", "npcElitePlan.name.retinue.lions_guard", LIONS_GUARD_PLAN_NAME));
        I18n.install(names, names);

        CampaignFleetAPI fleet = lionsGuardFleet();

        assertEquals(Factions.LIONS_GUARD, NpcFleetIdentity.planFactionIdOf(fleet));
        assertEquals("retinue", NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()));
        verify(fleet).setName(LIONS_GUARD_PLAN_NAME);
    }

    @Test
    void aLionsGuardFleetKeepsItsNameWhenThePlanHasNoLionsGuardName() throws Exception {
        TestElitePlans.load(game.settings(), new JSONArray("[{\"plan\": \"retinue\", \"factions\": \"lions_guard:1\"}]"));
        Catalogue names = new Catalogue("en", Map.of("npcElitePlan.name.retinue", "Retinue"));
        I18n.install(names, names);

        CampaignFleetAPI fleet = lionsGuardFleet();

        assertEquals("retinue", NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()));
        verify(fleet, never()).setName(anyString());
    }

    private CampaignFleetAPI lionsGuardFleet() {
        FactionAPI lionsGuard = mock(FactionAPI.class);
        when(lionsGuard.getFleetTypeName(PATROL_LARGE)).thenReturn(LIONS_GUARD_PATROL_NAME);
        when(game.sector().getFaction(Factions.LIONS_GUARD)).thenReturn(lionsGuard);
        List<FleetEventListener> headquarters = List.of(mock(LionsGuardHQ.class));
        CampaignFleetAPI fleet = TestElitePlans.spawnedFleet(game, Factions.DIKTAT, PATROL_LARGE, "lions_guard");
        when(fleet.getName()).thenReturn(LIONS_GUARD_PATROL_NAME);
        when(fleet.getEventListeners()).thenReturn(headquarters);
        NpcEliteFleets.decide(fleet);
        return fleet;
    }

    private static void makeActive(RouteData route, CampaignFleetAPI fleet) throws ReflectiveOperationException {
        Field activeFleet = RouteData.class.getDeclaredField("activeFleet");
        activeFleet.setAccessible(true);
        activeFleet.set(route, fleet);
    }

    @Test
    void anOlderSavesFleetsReadAsDecidedWithoutAPlanAndKeepTheirNamesWhileFleetsSpawnedLaterDecideNormally() {
        List<CampaignFleetAPI> olderFleets = sectorWithFleets("older_", ROUTES);

        NpcEliteFleets.markOlderFleetsDecided(game.sector());

        for (CampaignFleetAPI olderFleet : olderFleets) {
            MemoryAPI memory = olderFleet.getMemoryWithoutUpdate();
            assertTrue(NpcElitePlanRecord.isRolled(memory), olderFleet.getId());
            assertNull(NpcElitePlanRecord.planIdOf(memory), olderFleet.getId());
            NpcEliteFleets.decide(olderFleet);
            assertNull(NpcElitePlanRecord.planIdOf(memory), olderFleet.getId());
            verify(olderFleet, never()).setName(anyString());
        }
        assertTrue(game.memory().getBoolean(NpcEliteFleets.DECIDED_SECTOR_MEMORY_KEY));
        assertNotNull(NpcElitePlanRecord.planOf(plannedFleet("hegemony", "siege")));
    }

    @Test
    void aSectorDecidedFromItsStartLeavesItsFleetsToDecideAndMarksNothingOnLoad() {
        NpcEliteFleets.markDecidedFromStart(game.sector());
        List<CampaignFleetAPI> fleets = sectorWithFleets("new_", ROUTES);

        NpcEliteFleets.markOlderFleetsDecided(game.sector());

        assertTrue(fleets.stream().noneMatch(fleet -> NpcElitePlanRecord.isRolled(fleet.getMemoryWithoutUpdate())));
        fleets.forEach(NpcEliteFleets::decide);
        assertTrue(fleets.stream().allMatch(fleet -> NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()) != null));
    }

    private List<CampaignFleetAPI> sectorWithFleets(String fleetIdPrefix, int count) {
        List<CampaignFleetAPI> fleets = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            fleets.add(spawned("hegemony", fleetIdPrefix + index));
        }
        LocationAPI location = mock(LocationAPI.class);
        when(location.getFleets()).thenReturn(fleets);
        List<LocationAPI> locations = List.of(location);
        when(game.sector().getAllLocations()).thenReturn(locations);
        return fleets;
    }

    private CampaignFleetAPI spawned(String factionId, String fleetId) {
        return TestElitePlans.spawnedFleet(game, factionId, PATROL_LARGE, fleetId);
    }

    private CampaignFleetAPI plannedFleet(String factionId, String planId) {
        for (int index = 0; index < 200; index++) {
            CampaignFleetAPI fleet = spawned(factionId, factionId + "_fleet_" + index);
            NpcEliteFleets.decide(fleet);
            if (planId.equals(NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()))) {
                return fleet;
            }
        }
        throw new AssertionError("No fleet rolled " + planId + " in 200 spawns");
    }
}
