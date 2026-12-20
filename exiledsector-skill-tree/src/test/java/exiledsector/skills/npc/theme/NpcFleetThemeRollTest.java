package exiledsector.skills.npc.theme;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.econ.impl.LionsGuardHQ;
import com.fs.starfarer.api.impl.campaign.fleets.PersonalFleetScript;
import com.fs.starfarer.api.impl.campaign.fleets.RouteManager;
import com.fs.starfarer.api.impl.campaign.fleets.RouteManager.RouteData;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.intel.events.SindrianDiktatHostileActivityFactor;
import com.fs.starfarer.api.impl.campaign.intel.group.PerseanLeagueBlockade;
import com.fs.starfarer.api.impl.campaign.missions.hub.MissionFleetAutoDespawn;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static exiledsector.skills.npc.theme.TestFleetThemes.PATROL_LARGE;
import static exiledsector.skills.npc.theme.TestFleetThemes.PATROL_SMALL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class NpcFleetThemeRollTest {

    private static final int ROLLS = 4000;
    private static final float RATE_TOLERANCE = 0.03f;
    private static final String SIEGE_NAME = "Siege Line";
    private static final String PIRATE_RAIDER_NAME = "Raider Pack";
    private static final String LIONS_GUARD_PATROL_NAME = "Lion's Guard Patrol";
    private static final String LIONS_GUARD_THEMED_NAME = "Lion's Guard Retinue";
    private static final int ROUTES = 60;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        TestFleetThemes.loadSiegeAndRaiders(game.settings());
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"},"
                + "{\"faction\": \"modded_navy\", \"volume\": \"hegemony\"}]"));
        Catalogue names = new Catalogue("en", Map.of("npcTheme.name.siege", SIEGE_NAME, "npcTheme.name.raiders.pirates", PIRATE_RAIDER_NAME));
        I18n.install(names, names);
    }

    private static Map<String, Integer> pickCounts(String factionId, String fleetType) {
        Random random = new Random(11L);
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < ROLLS; i++) {
            NpcFleetTheme theme = NpcFleetThemeRoll.pick(factionId, fleetType, random);
            counts.merge(theme == null ? "none" : theme.id(), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void aboutOneFleetInFourRollsATheme() {
        Map<String, Integer> counts = pickCounts("hegemony", PATROL_LARGE);

        float themedShare = counts.getOrDefault("siege", 0) / (float) ROLLS;
        assertEquals(NpcFleetThemeRoll.THEME_CHANCE, themedShare, RATE_TOLERANCE);
    }

    @Test
    void themesAreWeightedByFactionFleetTypeAndVolume() {
        assertEquals(0, pickCounts("hegemony", PATROL_LARGE).getOrDefault("raiders", 0));
        assertEquals(0, pickCounts("hegemony", PATROL_SMALL).getOrDefault("siege", 0));
        assertTrue(pickCounts("modded_navy", PATROL_LARGE).getOrDefault("siege", 0) > 0);
        assertEquals(ROLLS, pickCounts("independent", PATROL_LARGE).get("none"));
        assertEquals(ROLLS, pickCounts("hegemony", "trade").get("none"));
    }

    @Test
    void theSameSeedRollsTheSameTheme() {
        for (long seed = 0; seed < 200; seed++) {
            NpcFleetTheme first = NpcFleetThemeRoll.pick("pirates", PATROL_LARGE, new Random(seed));
            NpcFleetTheme second = NpcFleetThemeRoll.pick("pirates", PATROL_LARGE, new Random(seed));
            assertEquals(first, second);
        }
    }

    @Test
    void aSpawnedFleetRollsFromItsOwnStoredSeedAndRollsTheSameAgain() {
        CampaignFleetAPI first = TestFleetThemes.spawnedFleet(game, "hegemony", PATROL_LARGE, "fleet_7");
        CampaignFleetAPI second = TestFleetThemes.spawnedFleet(game, "hegemony", PATROL_LARGE, "fleet_7");

        NpcFleetThemeRoll.rollAndName(first);
        NpcFleetThemeRoll.rollAndName(second);

        Long seed = NpcFleetThemeRecord.seedOf(first.getMemoryWithoutUpdate());
        assertEquals(NpcFleetThemeRoll.seedFor(first), seed);
        assertEquals(seed, NpcFleetThemeRecord.seedOf(second.getMemoryWithoutUpdate()));
        assertEquals(NpcFleetThemeRecord.themeIdOf(first.getMemoryWithoutUpdate()), NpcFleetThemeRecord.themeIdOf(second.getMemoryWithoutUpdate()));
    }

    @Test
    void aThemedFleetIsRenamedByFactionAndTheme() {
        CampaignFleetAPI siegeFleet = themedFleet("hegemony", PATROL_LARGE, "siege");
        CampaignFleetAPI raiderFleet = themedFleet("pirates", PATROL_SMALL, "raiders");

        verify(siegeFleet).setName(SIEGE_NAME);
        verify(raiderFleet).setName(PIRATE_RAIDER_NAME);
    }

    @Test
    void aThemeWithoutANameForTheFactionKeepsTheVanillaName() {
        I18n.install(new Catalogue("en", Map.of()), new Catalogue("en", Map.of()));

        CampaignFleetAPI fleet = themedFleet("hegemony", PATROL_LARGE, "siege");

        verify(fleet, never()).setName(anyString());
    }

    @Test
    void anUnthemedRollStoresOnlyTheSeedAndKeepsTheName() {
        CampaignFleetAPI fleet = rolledFleet("independent", PATROL_LARGE, 0);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();

        assertTrue(NpcFleetThemeRecord.isRolled(memory));
        assertNull(NpcFleetThemeRecord.themeOf(fleet));
        verify(fleet, never()).setName(anyString());
    }

    @Test
    void aFleetRollsOnlyOnce() {
        CampaignFleetAPI fleet = themedFleet("hegemony", PATROL_LARGE, "siege");
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, "raiders");

        NpcFleetThemeRoll.rollAndName(fleet);

        assertEquals("raiders", NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()));
        assertFalse(NpcFleetThemeRoll.mayRoll(fleet));
    }

    @Test
    void fleetsWithTheirOwnIdentityRollNoTheme() {
        CampaignFleetAPI renamed = spawned("renamed");
        when(renamed.getName()).thenReturn("Kesteven Grand Survey");
        CampaignFleetAPI untyped = spawned("untyped");
        untyped.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_FLEET_TYPE);
        CampaignFleetAPI missionFleet = spawned("mission");
        missionFleet.getMemoryWithoutUpdate().set(MemFlags.ENTITY_MISSION_IMPORTANT, true);
        CampaignFleetAPI magicLibBounty = spawned("bounty");
        when(magicLibBounty.hasTag("MagicLib_Bounty_target_fleet")).thenReturn(true);
        CampaignFleetAPI station = spawned("station");
        when(station.isStationMode()).thenReturn(true);
        CampaignFleetAPI player = TestFleet.fleet().faction("hegemony").player().build();
        CampaignFleetAPI blockadeArmada = spawned("armada");
        blockadeArmada.getMemoryWithoutUpdate().set(PerseanLeagueBlockade.ARMADA, true);
        CampaignFleetAPI raid = spawned("raid");
        raid.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_RAIDER, true);
        CampaignFleetAPI expedition = spawned("expedition");
        expedition.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_WAR_FLEET, true);
        CampaignFleetAPI hubMissionFleet = spawned("hub_mission");
        when(hubMissionFleet.hasScriptOfClass(MissionFleetAutoDespawn.class)).thenReturn(true);
        CampaignFleetAPI diktatCrisisRaider = spawned("diktat_crisis_raider");
        diktatCrisisRaider.getMemoryWithoutUpdate().set(SindrianDiktatHostileActivityFactor.RAIDER_FLEET, true);
        CampaignFleetAPI personalFleet = spawned("personal");
        when(personalFleet.getEventListeners()).thenReturn(List.of(mock(PersonalFleetScript.class)));

        for (CampaignFleetAPI fleet : new CampaignFleetAPI[]{renamed, untyped, missionFleet, magicLibBounty, station, player, blockadeArmada, raid,
                expedition, hubMissionFleet, diktatCrisisRaider, personalFleet}) {
            assertFalse(NpcFleetThemeRoll.mayRoll(fleet), fleet.getId());
            NpcFleetThemeRoll.rollAndName(fleet);
            assertFalse(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()), fleet.getId());
            verify(fleet, never()).setName(anyString());
        }
        assertTrue(NpcFleetThemeRoll.mayRoll(spawned("plain")));
    }

    @Test
    void fleetsRespawnedFromOneRouteKeepOneTheme() throws Exception {
        game.clock();
        int themed = 0;
        for (long routeSeed = 0; routeSeed < ROUTES; routeSeed++) {
            RouteData route = RouteManager.getInstance().addRoute("patrol_" + routeSeed, null, routeSeed, null, null);
            CampaignFleetAPI first = TestFleetThemes.spawnedFleet(game, "hegemony", PATROL_LARGE, "first_" + routeSeed);
            CampaignFleetAPI respawned = TestFleetThemes.spawnedFleet(game, "hegemony", PATROL_LARGE, "respawned_" + routeSeed);

            makeActive(route, first);
            NpcFleetThemeRoll.rollAndName(first);
            makeActive(route, respawned);
            NpcFleetThemeRoll.rollAndName(respawned);

            String themeId = NpcFleetThemeRecord.themeIdOf(first.getMemoryWithoutUpdate());
            assertEquals(themeId, NpcFleetThemeRecord.themeIdOf(respawned.getMemoryWithoutUpdate()), "route " + routeSeed);
            assertEquals(NpcFleetThemeRecord.seedOf(first.getMemoryWithoutUpdate()), NpcFleetThemeRecord.seedOf(respawned.getMemoryWithoutUpdate()));
            themed += themeId == null ? 0 : 1;
        }
        assertTrue(themed > 0);
    }

    @Test
    void aLionsGuardFleetRollsAndIsNamedAsTheLionsGuard() throws Exception {
        TestFleetThemes.load(game.settings(), new JSONArray("[{\"theme\": \"retinue\", \"factions\": \"lions_guard:1\", \"fleet_types\": \"patrolLarge:1\"}]"));
        Catalogue names = new Catalogue("en", Map.of("npcTheme.name.retinue", "Retinue", "npcTheme.name.retinue.lions_guard", LIONS_GUARD_THEMED_NAME));
        I18n.install(names, names);

        CampaignFleetAPI fleet = lionsGuardFleetThatRolls("retinue");

        assertEquals(Factions.LIONS_GUARD, NpcFleetIdentity.themeFactionIdOf(fleet));
        verify(fleet).setName(LIONS_GUARD_THEMED_NAME);
    }

    @Test
    void aLionsGuardFleetKeepsItsNameWhenTheThemeHasNoLionsGuardName() throws Exception {
        TestFleetThemes.load(game.settings(), new JSONArray("[{\"theme\": \"retinue\", \"factions\": \"lions_guard:1\", \"fleet_types\": \"patrolLarge:1\"}]"));
        Catalogue names = new Catalogue("en", Map.of("npcTheme.name.retinue", "Retinue"));
        I18n.install(names, names);

        CampaignFleetAPI fleet = lionsGuardFleetThatRolls("retinue");

        verify(fleet, never()).setName(anyString());
    }

    private CampaignFleetAPI lionsGuardFleetThatRolls(String themeId) {
        FactionAPI lionsGuard = mock(FactionAPI.class);
        when(lionsGuard.getFleetTypeName(PATROL_LARGE)).thenReturn(LIONS_GUARD_PATROL_NAME);
        when(game.sector().getFaction(Factions.LIONS_GUARD)).thenReturn(lionsGuard);
        List<FleetEventListener> headquarters = List.of(mock(LionsGuardHQ.class));
        for (int index = 0; index < 200; index++) {
            CampaignFleetAPI fleet = TestFleetThemes.spawnedFleet(game, Factions.DIKTAT, PATROL_LARGE, "lions_guard_" + index);
            when(fleet.getName()).thenReturn(LIONS_GUARD_PATROL_NAME);
            when(fleet.getEventListeners()).thenReturn(headquarters);
            NpcFleetThemeRoll.rollAndName(fleet);
            if (themeId.equals(NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()))) {
                return fleet;
            }
        }
        throw new AssertionError("No Lion's Guard fleet rolled " + themeId + " in 200 spawns");
    }

    private static void makeActive(RouteData route, CampaignFleetAPI fleet) throws ReflectiveOperationException {
        Field activeFleet = RouteData.class.getDeclaredField("activeFleet");
        activeFleet.setAccessible(true);
        activeFleet.set(route, fleet);
    }

    @Test
    void anOlderSavesFleetsReadAsUnthemedAndKeepTheirNamesWhileFleetsSpawnedLaterRollNormally() {
        List<CampaignFleetAPI> olderFleets = sectorWithFleets("older_", ROUTES);

        NpcFleetThemeRoll.markOlderFleetsUnthemed(game.sector());

        for (CampaignFleetAPI olderFleet : olderFleets) {
            MemoryAPI memory = olderFleet.getMemoryWithoutUpdate();
            assertTrue(NpcFleetThemeRecord.isRolled(memory), olderFleet.getId());
            assertNull(NpcFleetThemeRecord.themeIdOf(memory), olderFleet.getId());
            NpcFleetThemeRoll.rollAndName(olderFleet);
            assertNull(NpcFleetThemeRecord.themeIdOf(memory), olderFleet.getId());
            verify(olderFleet, never()).setName(anyString());
        }
        assertTrue(game.memory().getBoolean(NpcFleetThemeRoll.THEMED_SECTOR_MEMORY_KEY));
        assertTrue(rolledFleets(ROUTES).stream().anyMatch(fleet -> NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()) != null));
    }

    @Test
    void aSectorThemedFromItsStartLeavesItsFleetsToRollAndMarksNothingOnLoad() {
        NpcFleetThemeRoll.markThemedFromStart(game.sector());
        List<CampaignFleetAPI> fleets = sectorWithFleets("new_", ROUTES);

        NpcFleetThemeRoll.markOlderFleetsUnthemed(game.sector());

        assertTrue(fleets.stream().noneMatch(fleet -> NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate())));
        fleets.forEach(NpcFleetThemeRoll::rollAndName);
        assertTrue(fleets.stream().anyMatch(fleet -> NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()) != null));
    }

    private List<CampaignFleetAPI> sectorWithFleets(String fleetIdPrefix, int count) {
        List<CampaignFleetAPI> fleets = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            fleets.add(spawned(fleetIdPrefix + index));
        }
        LocationAPI location = mock(LocationAPI.class);
        when(location.getFleets()).thenReturn(fleets);
        List<LocationAPI> locations = List.of(location);
        when(game.sector().getAllLocations()).thenReturn(locations);
        return fleets;
    }

    private List<CampaignFleetAPI> rolledFleets(int count) {
        List<CampaignFleetAPI> fleets = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            fleets.add(rolledFleet("hegemony", PATROL_LARGE, index));
        }
        return fleets;
    }

    private CampaignFleetAPI spawned(String fleetId) {
        return TestFleetThemes.spawnedFleet(game, "hegemony", PATROL_LARGE, fleetId);
    }

    private CampaignFleetAPI themedFleet(String factionId, String fleetType, String themeId) {
        for (int index = 0; index < 200; index++) {
            CampaignFleetAPI fleet = rolledFleet(factionId, fleetType, index);
            if (themeId.equals(NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()))) {
                return fleet;
            }
        }
        throw new AssertionError("No fleet rolled " + themeId + " in 200 spawns");
    }

    private CampaignFleetAPI rolledFleet(String factionId, String fleetType, int index) {
        CampaignFleetAPI fleet = TestFleetThemes.spawnedFleet(game, factionId, fleetType, factionId + "_fleet_" + index);
        NpcFleetThemeRoll.rollAndName(fleet);
        return fleet;
    }
}
