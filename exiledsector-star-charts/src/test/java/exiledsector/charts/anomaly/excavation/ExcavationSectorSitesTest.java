package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD.RaidDangerLevel;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.sector.SectorSystems;
import exiledsector.i18n.Translation;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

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

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static PlanetAPI world(String planetId, StarSystemAPI system, boolean gasGiant, String... conditions) {
        PlanetAPI planet = SectorSystems.planet(conditions);
        when(planet.getId()).thenReturn(planetId);
        when(planet.getName()).thenReturn(planetId);
        when(planet.isGasGiant()).thenReturn(gasGiant);
        when(planet.getFaction()).thenReturn(mock(FactionAPI.class));
        MemoryAPI memory = new Memory();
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
    void aSectorSiteOpensItsDialogAndClearingTheShaftsStaysClearedForGood() {
        game.settings();
        when(game.sector().getCharacterData()).thenReturn(mock(CharacterDataAPI.class));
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
        game.global().when(Global::getFactory).thenReturn(factory);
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
