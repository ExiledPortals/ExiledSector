package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.OptionId;
import com.fs.starfarer.api.impl.campaign.rulecmd.FireAll;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.debris.AnomalousDebris;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.loot.ChartLootContext;
import exiledsector.charts.run.ChartCampaignPlugin;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.material.Engrams;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.loot.Loot;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExcavationSiteDialogTest {

    private static final String RUN_ID = "run1";
    private static final String ENGRAM = "exiledSector_test_excavationEngram";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private StarSystemAPI system;
    private ChartRun run;

    @BeforeEach
    void setUp() {
        system = mock(StarSystemAPI.class);
        when(system.getId()).thenReturn("charted space");
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(RUN_ID));
        run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(4, "pirates", null, 3, 2, List.of(ExcavationSites.ANOMALY_ID)));
        ChartRuns.store(run);
    }

    private PlanetAPI planet(String id, StarSystemAPI location) {
        PlanetAPI planet = mock(PlanetAPI.class);
        when(planet.getId()).thenReturn(id);
        when(planet.getContainingLocation()).thenReturn(location);
        return planet;
    }

    @Test
    void eachSiteIsScoutedOnce() {
        ExcavationSite rock = new ExcavationSite(0, "rock", ExcavationSite.Access.OPEN, 1L, false);
        ExcavationSite ice = new ExcavationSite(1, "ice", ExcavationSite.Access.COLLAPSED, 2L, false);
        ExcavationStates.record(ExcavationStates.of(run), rock);
        ExcavationStates.record(ExcavationStates.of(run), ice);

        assertTrue(ExcavationStates.scout(ExcavationStates.of(run), rock));
        assertFalse(ExcavationStates.scout(ExcavationStates.of(run), rock));
        assertTrue(ExcavationStates.scout(ExcavationStates.of(run), ice));
        assertFalse(ExcavationStates.scout(ExcavationStates.of(run), ice));
        assertEquals(List.of(rock, ice), ExcavationStates.all(ExcavationStates.of(run)));
    }

    @Test
    void everyAccessHasScoutingText() {
        for (ExcavationSite.Access access : ExcavationSite.Access.values()) {
            assertTrue(Translation.has(ExcavationSiteDialog.scoutedKey(access)), access.name());
        }
        assertTrue(Translation.has("chart.anomaly.excavation_sites.dialog.stores"));
        assertTrue(Translation.has("chart.anomaly.excavation_sites.dialog.findsItems"));
    }

    @Test
    void everyShaftSizeHasItsOwnText() {
        for (int maxShipSize = ExcavationRules.FRIGATES_ONLY_SHIP_SIZE; maxShipSize <= ExcavationRules.WIDENED_SHIP_SIZE; maxShipSize++) {
            for (String key : List.of("chart.anomaly.excavation_sites.dialog.option.descend", "chart.anomaly.excavation_sites.dialog.descendTooltip",
                    ExcavationSiteDialog.NO_SHAFT_SHIPS_KEY)) {
                assertTrue(Translation.has(ExcavationSiteDialog.sizedKey(key, maxShipSize)), key + " " + maxShipSize);
            }
        }
        assertEquals(ExcavationSiteDialog.NO_SHAFT_SHIPS_KEY, ExcavationSiteDialog.sizedKey(ExcavationSiteDialog.NO_SHAFT_SHIPS_KEY, ExcavationRules.MAX_SHIP_SIZE));
        for (String key : List.of("secondCavern", "option.deeper", "deeperTooltip", "option.surface", "corruptTooltip")) {
            assertTrue(Translation.has("chart.anomaly.excavation_sites.dialog." + key), key);
        }
        assertTrue(Translation.has(ExcavationFleets.fleetNameKey(false, ExcavationGuardians.FIRST_CAVERN.asCorrupted())));
    }

    @Test
    void cavernFleetsAreOnlyCorruptibleWithAnomalousDebrisInTheChart() {
        PlanetAPI rock = planet("rock", system);
        Map<String, Object> stored = new HashMap<>();
        MemoryAPI memory = memory(stored);
        when(rock.getMemoryWithoutUpdate()).thenReturn(memory);
        ExcavationTuning corruptible = ExcavationTuning.of(ChartGenContext.of(List.of(
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_EXCAVATION_CORRUPTIBLE_GUARDIANS, 1f))));
        ChartRun withDebris = LiveAnomalyRuns.run(4, ExcavationSites.ANOMALY_ID, AnomalousDebris.ANOMALY_ID);

        assertFalse(offered(run, corruptible, rock));
        assertFalse(offered(withDebris, ExcavationTuning.NONE, rock));
        assertFalse(offered(null, corruptible, rock));
        assertTrue(offered(withDebris, corruptible, rock));

        CampaignFleetAPI held = mock(CampaignFleetAPI.class);
        stored.put(ExcavationFleets.SITE_FLEET_KEY, held);
        assertFalse(offered(withDebris, corruptible, rock));
        when(held.isEmpty()).thenReturn(true);
        assertTrue(offered(withDebris, corruptible, rock));
    }

    @Test
    void aCorruptedCavernFleetDropsItsEngramOnce() throws Exception {
        ItemModifiers.register(new JSONArray().put(new JSONObject().put("id", "HULL_PERCENT_EXCAVATION_TEST").put("affix", "prefix")
                .put("scopes", "hull_item").put("lines", "HULL_PERCENT:15:15").put("name", "Revenant")));
        Engrams.register(new JSONArray().put(new JSONObject().put("id", ENGRAM).put("name", "Engram")
                .put("modifier", "HULL_PERCENT_EXCAVATION_TEST").put("item_types", "hull_item").put("min_tier", "1").put("weight", "1")));
        Map<String, Object> stored = new HashMap<>();
        MemoryAPI memory = memory(stored);
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);
        when(fleet.hasTag(ExcavationFleets.FLEET_TAG)).thenReturn(true);

        assertEquals(ExcavationGuardians.FIRST_CAVERN, ExcavationFleets.guardiansOf(fleet));
        assertEquals(ExcavationGuardians.FIRST_CAVERN, ExcavationFleets.guardiansOf(null));
        stored.put(ExcavationFleets.SECOND_CAVERN_KEY, true);
        stored.put(ExcavationFleets.CORRUPTED_KEY, true);
        assertEquals(new ExcavationGuardians(true, true), ExcavationFleets.guardiansOf(fleet));

        Loot loot = ExcavationLoot.fleetItems(fleet, ChartLootContext.atTier(4), 0, 1f, new Random(1L));
        assertEquals(1, loot.materials().getOrDefault(ENGRAM, 0));
        Loot again = ExcavationLoot.fleetItems(fleet, ChartLootContext.atTier(4), 0, 1f, new Random(1L));
        assertTrue(!again.materials().containsKey(ENGRAM));
        assertNull(ExcavationLoot.engramOnce(null, 4, new Random(1L)));
    }

    private static MemoryAPI memory(Map<String, Object> stored) {
        MemoryAPI memory = mock(MemoryAPI.class);
        doAnswer(invocation -> stored.put(invocation.getArgument(0), invocation.getArgument(1))).when(memory).set(anyString(), any());
        when(memory.get(anyString())).thenAnswer(invocation -> stored.get((String) invocation.getArgument(0)));
        when(memory.getBoolean(anyString())).thenAnswer(invocation -> Boolean.TRUE.equals(stored.get((String) invocation.getArgument(0))));
        return memory;
    }

    private PlanetAPI surveyedPlanet(String id, SurveyLevel surveyLevel) {
        PlanetAPI planet = planet(id, system);
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSurveyLevel()).thenReturn(surveyLevel);
        when(planet.getMarket()).thenReturn(market);
        when(planet.getName()).thenReturn("Rock");
        when(planet.getFaction()).thenReturn(mock(FactionAPI.class));
        return planet;
    }

    private static InteractionDialogAPI planetDialog(SectorEntityToken planet) {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class, RETURNS_DEEP_STUBS);
        when(dialog.getInteractionTarget()).thenReturn(planet);
        return dialog;
    }

    private static void verifyPara(TextPanelAPI text, String paragraph) {
        verify(text).addPara(eq("%s"), ArgumentMatchers.<Color>any(), ArgumentMatchers.<Color>any(), eq(paragraph));
    }

    private static String planetText(String key) {
        return Translation.msg(key).arg("planet", "Rock").text();
    }

    @Test
    void theSiteIsOfferedInThePlanetMenuOnlyOnceThePlanetIsFullySurveyed() {
        game.settings();
        ExcavationSite site = new ExcavationSite(0, "rock", ExcavationSite.Access.OPEN, 1L, false);
        ExcavationStates.record(ExcavationStates.of(run), site);
        PlanetAPI rock = surveyedPlanet("rock", SurveyLevel.SEEN);

        assertNull(new ChartCampaignPlugin().pickInteractionDialogPlugin(rock));
        for (SurveyLevel unsurveyed : List.of(SurveyLevel.NONE, SurveyLevel.SEEN, SurveyLevel.PRELIMINARY)) {
            when(rock.getMarket().getSurveyLevel()).thenReturn(unsurveyed);
            InteractionDialogAPI dialog = planetDialog(rock);
            assertFalse(addPlanetOption(run, dialog), unsurveyed.name());
            assertFalse(openFromPlanet(run, dialog), unsurveyed.name());
            verify(dialog.getOptionPanel(), never()).addOption(anyString(), any());
        }

        when(rock.getMarket().getSurveyLevel()).thenReturn(SurveyLevel.FULL);
        InteractionDialogAPI justSurveyed = planetDialog(rock);
        assertTrue(addPlanetOption(run, justSurveyed));
        verifyPara(justSurveyed.getTextPanel(), planetText("chart.anomaly.excavation_sites.dialog.found"));
        verify(justSurveyed.getOptionPanel()).addOption(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.investigate"),
                ExcavationSiteDialog.PLANET_OPTION);

        ExcavationStates.scout(ExcavationStates.of(run), site);
        InteractionDialogAPI scouted = planetDialog(rock);
        assertTrue(addPlanetOption(run, scouted));
        verifyPara(scouted.getTextPanel(), planetText(ExcavationSiteDialog.descriptionKey(ExcavationSite.Access.OPEN)));
        verify(scouted.getOptionPanel()).addOption(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.explore"),
                ExcavationSiteDialog.PLANET_OPTION);

        assertFalse(addPlanetOption(run, planetDialog(surveyedPlanet("bare", SurveyLevel.FULL))));
        assertFalse(addPlanetOption(run, planetDialog(mock(CampaignFleetAPI.class))));
        assertFalse(addPlanetOption(null, planetDialog(rock)));

        ExcavationStates.clearShaft(ExcavationStates.of(run), site, ExcavationSite.Access.BOTH);
        InteractionDialogAPI cleared = planetDialog(rock);
        assertTrue(addPlanetOption(run, cleared));
        verifyPara(cleared.getTextPanel(), planetText("chart.anomaly.excavation_sites.dialog.cleared"));
        verify(cleared.getOptionPanel(), never()).addOption(anyString(), any());
        assertFalse(openFromPlanet(run, cleared));
        verify(cleared, never()).setPlugin(any());
    }

    @Test
    void theSiteOpensFromThePlanetMenuAndGoesBackToIt() {
        game.settings();
        when(game.sector().getCharacterData()).thenReturn(mock(CharacterDataAPI.class));
        ExcavationSite site = new ExcavationSite(0, "rock", ExcavationSite.Access.COLLAPSED, 1L, false);
        ExcavationStates.record(ExcavationStates.of(run), site);
        PlanetAPI rock = surveyedPlanet("rock", SurveyLevel.FULL);
        InteractionDialogAPI dialog = planetDialog(rock);
        InteractionDialogPlugin planetMenu = mock(InteractionDialogPlugin.class);
        Map<String, MemoryAPI> planetMemory = Map.of();
        when(planetMenu.getMemoryMap()).thenReturn(planetMemory);
        when(dialog.getPlugin()).thenReturn(planetMenu);

        assertTrue(openFromPlanet(run, dialog));
        ArgumentCaptor<InteractionDialogPlugin> opened = ArgumentCaptor.forClass(InteractionDialogPlugin.class);
        verify(dialog).setPlugin(opened.capture());
        ExcavationSiteDialog excavation = assertInstanceOf(ExcavationSiteDialog.class, opened.getValue());
        assertTrue(ExcavationStates.scouted(ExcavationStates.of(run), site));
        verifyPara(dialog.getTextPanel(), Translation.gameText(ExcavationSiteDialog.scoutedKey(ExcavationSite.Access.COLLAPSED)));
        verify(dialog.getOptionPanel()).addOption(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.raid"), ExcavationSiteDialog.RAID_OPTION);
        verify(dialog.getOptionPanel()).addOption(Translation.gameText("chart.anomaly.excavation_sites.dialog.option.back"), ExcavationSiteDialog.BACK);

        try (MockedStatic<FireAll> fireAll = Mockito.mockStatic(FireAll.class)) {
            excavation.optionSelected(null, ExcavationSiteDialog.BACK);

            verify(dialog).setPlugin(planetMenu);
            verify(dialog).setInteractionTarget(rock);
            verify(dialog.getOptionPanel(), times(2)).clearOptions();
            fireAll.verify(() -> FireAll.fire(null, dialog, planetMemory, ExcavationSiteDialog.POPULATE_OPTIONS));
        }
        verify(dialog, never()).dismiss();
    }

    @Test
    void goingDownTheShaftNeedsAFrigateOrDestroyerThatCanDeploy() {
        FleetMemberAPI cruiser = ExcavationBattleTest.ship(HullSize.CRUISER);
        FleetMemberAPI destroyer = ExcavationBattleTest.ship(HullSize.DESTROYER);
        FleetMemberAPI mothballedFrigate = ExcavationBattleTest.ship(HullSize.FRIGATE);
        when(mothballedFrigate.canBeDeployedForCombat()).thenReturn(false);

        FleetMemberAPI storedFrigate = ExcavationBattleTest.ship(HullSize.FRIGATE);
        when(storedFrigate.isMothballed()).thenReturn(true);
        FleetMemberAPI civilianDestroyer = ExcavationBattleTest.ship(HullSize.DESTROYER);
        when(civilianDestroyer.isCivilian()).thenReturn(true);

        assertTrue(ExcavationSiteDialog.hasExcavationShips(List.of(cruiser, destroyer), ExcavationRules.MAX_SHIP_SIZE));
        assertFalse(ExcavationSiteDialog.hasExcavationShips(List.of(cruiser, mothballedFrigate), ExcavationRules.MAX_SHIP_SIZE));
        assertFalse(ExcavationSiteDialog.hasExcavationShips(List.of(storedFrigate, civilianDestroyer), ExcavationRules.MAX_SHIP_SIZE));
        assertFalse(ExcavationSiteDialog.hasExcavationShips(List.of(), ExcavationRules.MAX_SHIP_SIZE));
        assertFalse(ExcavationSiteDialog.hasExcavationShips((CampaignFleetAPI) null, ExcavationRules.MAX_SHIP_SIZE));
    }

    @Test
    void pressingOnIsGreyedOutOnceNoFrigateOrDestroyerCanFight() {
        game.settings();
        FleetMemberAPI civilianDestroyer = ExcavationBattleTest.ship(HullSize.DESTROYER);
        when(civilianDestroyer.isCivilian()).thenReturn(true);
        OptionPanelAPI options = mock(OptionPanelAPI.class);
        when(options.hasOption(OptionId.ENGAGE)).thenReturn(true);

        ExcavationEncounterDialog.disableEngageWithoutExcavationShips(options, TestFleet.of(ExcavationBattleTest.ship(HullSize.FRIGATE)), ExcavationRules.MAX_SHIP_SIZE);
        verify(options, never()).setEnabled(OptionId.ENGAGE, false);

        ExcavationEncounterDialog.disableEngageWithoutExcavationShips(options, TestFleet.of(civilianDestroyer, ExcavationBattleTest.ship(HullSize.CAPITAL_SHIP)), ExcavationRules.MAX_SHIP_SIZE);
        verify(options).setEnabled(OptionId.ENGAGE, false);
    }

    @Test
    void theSiteFleetLosesAnyLargeHull() {
        FleetMemberAPI frigate = ExcavationBattleTest.ship(HullSize.FRIGATE);
        FleetMemberAPI capital = ExcavationBattleTest.ship(HullSize.CAPITAL_SHIP);
        CampaignFleetAPI fleet = TestFleet.of(frigate, capital);
        FleetDataAPI fleetData = fleet.getFleetData();
        when(fleet.isEmpty()).thenAnswer(invocation -> fleetData.getNumMembers() == 0);

        assertFalse(ExcavationFleets.dropLargeHulls(fleet, ExcavationRules.MAX_SHIP_SIZE));
        assertEquals(List.of(frigate), fleetData.getMembersListCopy());

        assertFalse(ExcavationFleets.isExcavationFleet(fleet));
        when(fleet.hasTag(ExcavationFleets.FLEET_TAG)).thenReturn(true);
        assertTrue(ExcavationFleets.isExcavationFleet(fleet));
    }

    private static AnomalyRun host(ChartRun run, InteractionDialogAPI dialog) {
        SectorEntityToken target = dialog.getInteractionTarget();
        return AnomalyRun.of(run, target == null ? null : target.getContainingLocation());
    }

    private static boolean addPlanetOption(ChartRun run, InteractionDialogAPI dialog) {
        return ExcavationSiteDialog.addPlanetOptionIn(host(run, dialog), dialog);
    }

    private static boolean openFromPlanet(ChartRun run, InteractionDialogAPI dialog) {
        return ExcavationSiteDialog.openFromPlanetIn(host(run, dialog), dialog);
    }

    private static boolean offered(ChartRun run, ExcavationTuning tuning, PlanetAPI planet) {
        return ExcavationCorruption.offeredBy(AnomalyRun.of(run, planet.getContainingLocation()), tuning, planet);
    }
}
