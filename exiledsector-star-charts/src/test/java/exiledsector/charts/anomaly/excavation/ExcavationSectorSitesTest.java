package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD.RaidDangerLevel;
import exiledsector.MockSector;
import exiledsector.charts.MapMemory;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.sector.SectorSystems;
import exiledsector.i18n.Translation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExcavationSectorSitesTest {

    private MockSector mockSector;

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
    }

    private static PlanetAPI world(String planetId, StarSystemAPI system, boolean gasGiant, String... conditions) {
        PlanetAPI planet = SectorSystems.planet(conditions);
        when(planet.getId()).thenReturn(planetId);
        when(planet.getName()).thenReturn(planetId);
        when(planet.isGasGiant()).thenReturn(gasGiant);
        when(planet.getFaction()).thenReturn(mock(FactionAPI.class));
        MemoryAPI memory = MapMemory.create();
        when(planet.getMemoryWithoutUpdate()).thenReturn(memory);
        if (system != null) {
            when(planet.getContainingLocation()).thenReturn(system);
            when(system.getEntityById(planetId)).thenReturn(planet);
        }
        return planet;
    }

    private static List<PlanetAPI> planets(String... planetIds) {
        List<PlanetAPI> planets = new ArrayList<>();
        for (String planetId : planetIds) {
            PlanetAPI planet = mock(PlanetAPI.class);
            when(planet.getId()).thenReturn(planetId);
            planets.add(planet);
        }
        return planets;
    }

    private static List<String> ids(List<PlanetAPI> planets) {
        return planets.stream().map(PlanetAPI::getId).toList();
    }

    @Test
    void planetsMarkedForStoriesNeverHoldASite() {
        PlanetAPI story = world("story", null, false);
        when(story.hasTag(Tags.NOT_RANDOM_MISSION_TARGET)).thenReturn(true);
        PlanetAPI plain = world("plain", null, false);
        StarSystemAPI system = SectorSystems.eligible("host", List.of(story, plain), List.of());

        assertEquals(List.of("plain"), ids(ExcavationSectorSites.candidates(system)));
    }

    @Test
    void halfTheSitesGoOnRuinsWithTheExtraOffThemAndAShortGroupIsFilledByTheOther() {
        assertEquals(List.of("ruin1", "ruin2", "bare1", "bare2", "bare3"),
                ids(ExcavationSectorSites.choose(planets("ruin1", "ruin2", "ruin3"), planets("bare1", "bare2", "bare3", "bare4"), 5)));
        assertEquals(List.of("ruin1", "bare1", "bare2", "bare3"),
                ids(ExcavationSectorSites.choose(planets("ruin1"), planets("bare1", "bare2", "bare3"), 4)));
        assertEquals(List.of("ruin1", "ruin2", "ruin3", "bare1"),
                ids(ExcavationSectorSites.choose(planets("ruin1", "ruin2", "ruin3"), planets("bare1"), 4)));
        assertEquals(List.of("bare1"), ids(ExcavationSectorSites.choose(planets("ruin1"), planets("bare1"), 1)));
    }

    @Test
    void placingRecordsEachSiteOnTheSectorHostAndKeepsOffGasGiantsWhenASystemHasRock() {
        List<PlanetAPI> firstPlanets = new ArrayList<>();
        StarSystemAPI first = SectorSystems.eligible("first", firstPlanets, List.of());
        firstPlanets.add(world("ruinA", first, false, Conditions.RUINS_WIDESPREAD));
        firstPlanets.add(world("ruinB", first, false, Conditions.RUINS_SCATTERED));
        firstPlanets.add(world("giant", first, true));
        firstPlanets.add(world("bareA", first, false));
        List<PlanetAPI> secondPlanets = new ArrayList<>();
        StarSystemAPI second = SectorSystems.eligible("second", secondPlanets, List.of());
        secondPlanets.add(world("bareB", second, false));
        List<PlanetAPI> gasPlanets = new ArrayList<>();
        StarSystemAPI gasOnly = SectorSystems.eligible("gasOnly", gasPlanets, List.of());
        gasPlanets.add(world("lonelyGiant", gasOnly, true));
        List<StarSystemAPI> available = List.of(first, second, gasOnly);

        assertEquals(1, ExcavationSectorSites.INSTANCE.featureCount(available));
        assertEquals(5, ExcavationSectorSites.INSTANCE.capacity(available));
        List<StarSystemAPI> hosts = ExcavationSectorSites.INSTANCE.place(available, 5, new Random(3L));

        List<ExcavationSite> sites = new ArrayList<>();
        for (StarSystemAPI host : hosts) {
            assertTrue(SectorAnomalyHost.hosts(host, ExcavationSites.ANOMALY_ID), host.getId());
            List<ExcavationSite> hosted = ExcavationStates.standing(ExcavationStates.of(AnomalyRun.inSector(host)));
            for (int index = 0; index < hosted.size(); index++) {
                assertEquals(index, hosted.get(index).index());
            }
            sites.addAll(hosted);
        }
        assertEquals(3, hosts.size());
        assertEquals(Set.of("ruinA", "ruinB", "bareA", "bareB", "lonelyGiant"),
                sites.stream().map(ExcavationSite::planetId).collect(Collectors.toSet()));
        assertFalse(sites.stream().anyMatch(site -> site.planetId().equals("giant")));
    }

    @Test
    void guardiansAreRemnantsInRemnantSystemsAndDerelictsElsewhere() {
        StarSystemAPI remnant = SectorSystems.eligible("remnant");
        remnant.addTag(Tags.THEME_REMNANT);

        assertEquals(Factions.REMNANTS, ExcavationFleets.sectorGuardianFaction(remnant));
        assertNull(ExcavationFleets.sectorGuardianFaction(SectorSystems.eligible("plain")));
        assertNull(ExcavationFleets.sectorGuardianFaction(null));
    }

    @Test
    void aSectorSiteOpensItsDialogAndClearingTheShaftsStaysClearedForGood() {
        mockSector.global.when(Global::getSettings).thenReturn(mock(SettingsAPI.class));
        when(mockSector.sector.getCharacterData()).thenReturn(mock(CharacterDataAPI.class));
        List<PlanetAPI> planets = new ArrayList<>();
        StarSystemAPI system = SectorSystems.eligible("host", planets, List.of());
        PlanetAPI rock = world("rock", system, false);
        planets.add(rock);
        when(rock.getMarket().getSurveyLevel()).thenReturn(SurveyLevel.FULL);
        when(rock.getMarket().getPrimaryEntity()).thenReturn(rock);
        SectorAnomalyHost.addAnomaly(system, ExcavationSites.ANOMALY_ID);
        ExcavationSite site = new ExcavationSite(0, "rock", ExcavationSite.Access.BOTH, 5L, false);
        ExcavationStates.record(SectorAnomalyHost.state(system, ExcavationSites.ANOMALY_ID), site);
        AnomalyRun host = AnomalyRun.in(system);
        assertNotNull(host);
        assertFalse(host.inChart());

        InteractionDialogAPI menu = planetDialog(rock);
        assertTrue(ExcavationSiteDialog.addPlanetOptionIn(host, menu));
        verify(menu.getOptionPanel()).addOption(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.investigate"),
                ExcavationSiteDialog.PLANET_OPTION);

        InteractionDialogAPI dialog = planetDialog(rock);
        assertTrue(ExcavationSiteDialog.openFromPlanetIn(host, dialog));
        verify(dialog.getOptionPanel()).addOption(eq(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.descend")),
                eq(ExcavationSiteDialog.DESCEND), anyString());
        verify(dialog.getOptionPanel()).addOption(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.raid"), ExcavationSiteDialog.RAID_OPTION);
        assertTrue(ExcavationStates.scouted(ExcavationStates.of(host), site));
        ExcavationSiteDialog excavation = assertInstanceOf(ExcavationSiteDialog.class, opened(dialog));

        excavation.optionSelected(null, ExcavationSiteDialog.SURFACE);
        assertEquals(ExcavationSite.Access.COLLAPSED, ExcavationStates.at(ExcavationStates.of(host), "rock").access());

        CargoAPI raided = mock(CargoAPI.class);
        FactoryAPI factory = mock(FactoryAPI.class);
        mockSector.global.when(Global::getFactory).thenReturn(factory);
        when(factory.createCargo(true)).thenReturn(raided);
        ExcavationSiteObjective objective = new ExcavationSiteObjective(rock.getMarket(), ExcavationStates.at(ExcavationStates.of(host), "rock"),
                RaidDangerLevel.LOW, () -> 1d);
        assertEquals(raided, objective.take(new Random(1L)));
        assertTrue(ExcavationStates.at(SectorAnomalyHost.state(system, ExcavationSites.ANOMALY_ID), "rock").cleared());
        assertNull(objective.take(new Random(1L)));

        InteractionDialogAPI afterwards = planetDialog(rock);
        assertTrue(ExcavationSiteDialog.addPlanetOptionIn(AnomalyRun.in(system), afterwards));
        verify(afterwards.getOptionPanel(), never()).addOption(anyString(), any());
        assertFalse(ExcavationSiteDialog.openFromPlanetIn(AnomalyRun.in(system), afterwards));
    }

    @Test
    void switchingTheSitesOffForgetsTheirHeldGuardians() {
        List<PlanetAPI> planets = new ArrayList<>();
        StarSystemAPI system = SectorSystems.eligible("host", planets, List.of());
        PlanetAPI rock = world("rock", system, false);
        planets.add(rock);
        SectorAnomalyHost.addAnomaly(system, ExcavationSites.ANOMALY_ID);
        ExcavationStates.record(SectorAnomalyHost.state(system, ExcavationSites.ANOMALY_ID), new ExcavationSite(0, "rock", ExcavationSite.Access.OPEN, 5L, false));
        rock.getMemoryWithoutUpdate().set(ExcavationFleets.SITE_FLEET_KEY, mock(CampaignFleetAPI.class));

        ExcavationSectorSites.INSTANCE.clearFrom(system);

        assertFalse(rock.getMemoryWithoutUpdate().contains(ExcavationFleets.SITE_FLEET_KEY));
    }

    private static InteractionDialogAPI planetDialog(PlanetAPI planet) {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class, RETURNS_DEEP_STUBS);
        when(dialog.getInteractionTarget()).thenReturn(planet);
        when(dialog.getOptionPanel().hasOption(any())).thenReturn(false);
        return dialog;
    }

    private static InteractionDialogPlugin opened(InteractionDialogAPI dialog) {
        ArgumentCaptor<InteractionDialogPlugin> captor = ArgumentCaptor.forClass(InteractionDialogPlugin.class);
        verify(dialog).setPlugin(captor.capture());
        return captor.getValue();
    }
}
