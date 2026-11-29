package exiledsector.charts.anomaly.sector;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SectorAnomaliesTest {

    private static final class PlacesNothing implements SectorAnomaly {

        private final String anomalyId;
        private final ToIntFunction<List<StarSystemAPI>> counter;
        private final List<StarSystemAPI> offered = new ArrayList<>();
        private final List<StarSystemAPI> cleared = new ArrayList<>();
        private int requested = -1;

        private PlacesNothing(String anomalyId, ToIntFunction<List<StarSystemAPI>> counter) {
            this.anomalyId = anomalyId;
            this.counter = counter;
        }

        @Override
        public String anomalyId() {
            return anomalyId;
        }

        @Override
        public int featureCount(List<StarSystemAPI> systems) {
            return counter.applyAsInt(systems);
        }

        @Override
        public List<StarSystemAPI> place(List<StarSystemAPI> available, int count, Random random) {
            offered.addAll(available);
            requested = count;
            return available.subList(0, count);
        }

        @Override
        public void clearFrom(StarSystemAPI system) {
            cleared.add(system);
        }
    }

    @AfterEach
    void tearDown() {
        SectorAnomalies.resetForTests();
        StarChartSettings.setEnabledForTests(StarChartSettings.DEFAULT_ENABLED);
    }

    @Test
    void onlyUninhabitedProcgenSystemsOutsideTheCoreAndChartsAreEligible() {
        assertTrue(SectorEligibility.isEligible(SectorSystems.eligible("open")));

        StarSystemAPI handmade = SectorSystems.eligible("handmade");
        when(handmade.isProcgen()).thenReturn(false);
        assertFalse(SectorEligibility.isEligible(handmade));

        StarSystemAPI anchorless = SectorSystems.eligible("anchorless");
        when(anchorless.getHyperspaceAnchor()).thenReturn(null);
        assertFalse(SectorEligibility.isEligible(anchorless));

        StarSystemAPI chart = SectorSystems.eligible("chart");
        chart.addTag(ChartIds.SYSTEM_TAG);
        assertFalse(SectorEligibility.isEligible(chart));

        for (String excludedTag : SectorEligibility.EXCLUDED_TAGS) {
            StarSystemAPI tagged = SectorSystems.eligible(excludedTag);
            tagged.addTag(excludedTag);
            assertFalse(SectorEligibility.isEligible(tagged), excludedTag);
        }

        PlanetAPI colony = SectorSystems.planet();
        MarketAPI colonyMarket = colony.getMarket();
        when(colonyMarket.isPlanetConditionMarketOnly()).thenReturn(false);
        assertFalse(SectorEligibility.isEligible(SectorSystems.eligible("inhabited", List.of(colony), List.of())));
        assertTrue(SectorEligibility.isEligible(SectorSystems.eligible("surveyed", List.of(SectorSystems.planet(Conditions.RUINS_VAST)), List.of())));
    }

    @Test
    void countsFollowTheSectorsRuinsRemnantSystemsAndGates() {
        StarSystemAPI ruined = SectorSystems.eligible("ruined", List.of(SectorSystems.planet(Conditions.RUINS_WIDESPREAD),
                SectorSystems.planet(Conditions.RUINS_WIDESPREAD), SectorSystems.planet(Conditions.RUINS_VAST)), List.of(SectorSystems.customEntity(Entities.INACTIVE_GATE)));
        StarSystemAPI remnant = SectorSystems.eligible("remnant", List.of(SectorSystems.planet(Conditions.RUINS_SCATTERED)),
                List.of(SectorSystems.customEntity(Entities.INACTIVE_GATE), SectorSystems.customEntity("derelict_probe")));
        remnant.addTag(Tags.THEME_REMNANT);
        StarSystemAPI core = SectorSystems.eligible("core", List.of(SectorSystems.planet(Conditions.RUINS_WIDESPREAD)), List.of());
        core.addTag(Tags.THEME_CORE_POPULATED);
        core.addTag(Tags.THEME_REMNANT);
        List<StarSystemAPI> sector = List.of(ruined, remnant, core);

        assertEquals(3, SectorFeatures.widespreadRuins(sector));
        assertEquals(2, SectorFeatures.remnantSystems(sector));
        assertEquals(2, SectorFeatures.inactiveGates(sector));
        assertTrue(SectorFeatures.hasRuins(SectorSystems.planet(Conditions.RUINS_SCATTERED)));
        assertFalse(SectorFeatures.hasRuins(SectorSystems.planet(Conditions.HABITABLE)));
    }

    @Test
    void countsAreCappedByTheEligibleSystemsAndEachAnomalyTakesItsOwnSystems() {
        StarSystemAPI first = SectorSystems.eligible("first");
        StarSystemAPI second = SectorSystems.eligible("second");
        StarSystemAPI third = SectorSystems.eligible("third");
        StarSystemAPI core = SectorSystems.eligible("core");
        core.addTag(Tags.THEME_CORE);
        PlacesNothing greedy = new PlacesNothing("greedy", systems -> 5);
        PlacesNothing later = new PlacesNothing("later", systems -> systems.size());
        SectorAnomalies.useForTests(List.of(greedy, later));

        Map<String, List<StarSystemAPI>> hosts = SectorAnomalies.generate(List.of(first, core, second), 7L);

        assertEquals(2, greedy.requested);
        assertEquals(List.of(first, second), greedy.offered);
        assertEquals(List.of(first, second), hosts.get("greedy"));
        assertEquals(-1, later.requested);
        assertEquals(List.of(), hosts.get("later"));

        PlacesNothing small = new PlacesNothing("small", systems -> 1);
        PlacesNothing rest = new PlacesNothing("rest", systems -> 9);
        SectorAnomalies.useForTests(List.of(small, rest));

        SectorAnomalies.generate(List.of(first, second, third), 7L);

        assertEquals(1, small.requested);
        assertEquals(2, rest.requested);
        assertEquals(List.of(second, third), rest.offered);
    }

    @Test
    void togglesAndTheDomainSwitchGateGeneration() {
        StarSystemAPI open = SectorSystems.eligible("open");
        PlacesNothing on = new PlacesNothing("on", systems -> 1);
        PlacesNothing off = new PlacesNothing("off", systems -> 1);
        SectorAnomalies.useForTests(List.of(off, on));
        SectorAnomalies.setEnabledForTests("off", false);

        Map<String, List<StarSystemAPI>> hosts = SectorAnomalies.generate(List.of(open), 3L);

        assertEquals(-1, off.requested);
        assertFalse(hosts.containsKey("off"));
        assertEquals(List.of(open), hosts.get("on"));

        PlacesNothing domainOff = new PlacesNothing("domainOff", systems -> 1);
        SectorAnomalies.useForTests(List.of(domainOff));
        StarChartSettings.setEnabledForTests(false);

        assertTrue(SectorAnomalies.generate(List.of(open), 3L).isEmpty());
        assertEquals(-1, domainOff.requested);
    }

    @Test
    void anomaliesArePlacedOnlyOnTheFirstLoadOfANewGame() {
        StarSystemAPI open = SectorSystems.eligible("open");
        PlacesNothing anomaly = new PlacesNothing("placed", systems -> 1);
        SectorAnomalies.useForTests(List.of(anomaly));
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getStarSystems()).thenReturn(List.of(open));
        when(sector.getSeedString()).thenReturn("seed");

        SectorAnomalies.onGameLoad(sector, false);

        assertEquals(-1, anomaly.requested);

        SectorAnomalies.onGameLoad(sector, true);

        assertEquals(1, anomaly.requested);
        assertEquals(List.of(open), anomaly.offered);
    }

    @Test
    void systemsAnotherModThemedStayOutWhileVanillaThemesQualify() {
        for (String vanillaTheme : SectorEligibility.VANILLA_THEME_TAGS) {
            StarSystemAPI themed = SectorSystems.eligible(vanillaTheme);
            themed.addTag(vanillaTheme);
            assertTrue(SectorEligibility.isEligible(themed), vanillaTheme);
        }

        StarSystemAPI otherMod = SectorSystems.eligible("nightcross");
        otherMod.addTag(Tags.THEME_MISC);
        otherMod.addTag("theme_na_nightcross");

        assertFalse(SectorEligibility.isEligible(otherMod));

        StarSystemAPI story = SectorSystems.eligible("story");
        story.addTag(Tags.SYSTEM_ALREADY_USED_FOR_STORY);

        assertFalse(SectorEligibility.isEligible(story));
    }

    @Test
    void spotsKeepClearOfEntitiesStationsAndStoryMarkedPois() {
        CustomCampaignEntityAPI gate = SectorSystems.customEntity(Entities.INACTIVE_GATE);
        when(gate.getLocation()).thenReturn(new Vector2f(5000f, 0f));
        when(gate.getRadius()).thenReturn(100f);
        CampaignFleetAPI station = mock(CampaignFleetAPI.class);
        when(station.isStationMode()).thenReturn(true);
        when(station.getLocation()).thenReturn(new Vector2f(-5000f, 0f));
        when(station.getRadius()).thenReturn(200f);
        CampaignFleetAPI patrol = mock(CampaignFleetAPI.class);
        when(patrol.getLocation()).thenReturn(new Vector2f(0f, 5000f));
        PlanetAPI storyPlanet = SectorSystems.planet();
        when(storyPlanet.hasTag(Tags.NOT_RANDOM_MISSION_TARGET)).thenReturn(true);
        when(storyPlanet.getLocation()).thenReturn(new Vector2f(0f, -9000f));
        PlanetAPI plainPlanet = SectorSystems.planet();
        when(plainPlanet.getLocation()).thenReturn(new Vector2f(0f, 9000f));
        StarSystemAPI system = SectorSystems.eligible("crowded", List.of(storyPlanet, plainPlanet), List.of(gate));
        when(system.getFleets()).thenReturn(List.of(station, patrol));
        List<SectorSites.Obstacle> obstacles = SectorSites.obstaclesIn(system);

        assertFalse(SectorSites.isClear(obstacles, new Vector2f(5000f + 100f + SectorSites.ENTITY_CLEARANCE - 1f, 0f)));
        assertTrue(SectorSites.isClear(obstacles, new Vector2f(5000f + 100f + SectorSites.ENTITY_CLEARANCE + 1f, 0f)));
        assertFalse(SectorSites.isClear(obstacles, new Vector2f(-5000f - 200f - SectorSites.STATION_CLEARANCE + 1f, 0f)));
        assertTrue(SectorSites.isClear(obstacles, new Vector2f(0f, 5000f)));
        assertEquals(List.of(plainPlanet), SectorSites.poisOf(system));
    }

    @Test
    void cleanupRemovesEverythingOfASwitchedOffAnomalyAndLeavesTheOthers() {
        StarSystemAPI system = SectorSystems.eligible("host");
        SectorEntityToken kept = SectorSystems.taggedEntity();
        SectorEntityToken removed = SectorSystems.taggedEntity();
        SectorEntityToken alsoRemoved = SectorSystems.taggedEntity();
        SectorEntityToken vanilla = SectorSystems.taggedEntity(Tags.SALVAGEABLE);
        List.of(kept, removed, alsoRemoved, vanilla).forEach(system::addEntity);
        SectorAnomalyHost.addAnomaly(system, "kept");
        SectorAnomalyHost.addAnomaly(system, "removed");
        SectorAnomalyHost.tagEntity(kept, "kept");
        SectorAnomalyHost.tagEntity(removed, "removed");
        SectorAnomalyHost.tagEntity(alsoRemoved, "removed");
        SectorAnomalyHost.state(system, "kept").put("site", "rock");
        SectorAnomalyHost.state(system, "removed").put("site", "dust");
        PlacesNothing keptAnomaly = new PlacesNothing("kept", systems -> 0);
        PlacesNothing removedAnomaly = new PlacesNothing("removed", systems -> 0);
        SectorAnomalies.useForTests(List.of(keptAnomaly, removedAnomaly));
        SectorAnomalies.setEnabledForTests("removed", false);
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getStarSystems()).thenReturn(List.of(system));

        SectorAnomalies.onGameLoad(sector, false);

        assertEquals(List.of(kept, vanilla), system.getAllEntities());
        assertEquals(List.of("kept"), SectorAnomalyHost.anomalyIds(system));
        assertEquals("rock", SectorAnomalyHost.state(system, "kept").text("site"));
        assertFalse(SectorAnomalyHost.state(system, "removed").has("site"));
        assertEquals(List.of(system), removedAnomaly.cleared);
        assertTrue(keptAnomaly.cleared.isEmpty());
        assertTrue(SectorAnomalyHost.isHost(system));

        StarChartSettings.setEnabledForTests(false);
        SectorAnomalies.onGameLoad(sector, false);

        assertEquals(List.of(vanilla), system.getAllEntities());
        assertFalse(SectorAnomalyHost.isHost(system));
    }

    @Test
    void cleanupRemovesAnomaliesThisVersionNoLongerKnows() {
        StarSystemAPI system = SectorSystems.eligible("host");
        SectorEntityToken orphan = SectorSystems.taggedEntity();
        system.addEntity(orphan);
        SectorAnomalyHost.addAnomaly(system, "retired");
        SectorAnomalyHost.tagEntity(orphan, "retired");
        SectorAnomalies.useForTests(List.of());
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getStarSystems()).thenReturn(List.of(system));

        SectorAnomalies.onGameLoad(sector, false);

        assertTrue(system.getAllEntities().isEmpty());
        assertFalse(SectorAnomalyHost.isHost(system));
    }
}
