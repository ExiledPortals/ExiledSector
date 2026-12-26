package exiledsector.charts.content;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.PersonalityAPI;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.charts.ChartIds;
import exiledsector.charts.ChartTables;
import exiledsector.charts.content.ChartContentPlan.FleetRole;
import exiledsector.charts.content.ChartContentPlan.PlannedFleet;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.i18n.Translation;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Random;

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

class ChartAnomalyFleetsTest {

    private static final String RUN_ID = "run1";

    @RegisterExtension
    final TestGame game = new TestGame();

    private FakeChartContentEngine engine;

    @BeforeEach
    void setUp() throws Exception {
        ChartTables.loadShipped();
        engine = FakeChartContentEngine.install(new FakeChartContentEngine());
    }

    @Test
    void anomalyCombatFleetsAskForTheTiersOfficerLevelBonus() {
        ChartTier tier = ChartTiers.forTier(15);

        FleetParamsV3 combat = ChartAnomalyFleets.params(ChartAnomalyFleets.combat(Factions.PIRATES, FleetTypes.PATROL_LARGE, tier, 200f), new Random(1));
        FleetParamsV3 boss = ChartAnomalyFleets.params(ChartAnomalyFleets.bossCombat(Factions.PIRATES, FleetTypes.TASK_FORCE, tier, 400f), new Random(1));

        assertEquals(tier.officerLevelBonus(), combat.officerLevelBonus);
        assertEquals(tier.officerLevelBonus() + ChartContentPlanner.BOSS_OFFICER_LEVEL_BONUS, boss.officerLevelBonus);
    }

    @Test
    void aNamedAnomalyFleetShowsOnlyItsOwnName() {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);

        ChartAnomalyFleets.named(fleet, "chart.anomaly.derelict_forge.guards.name");

        verify(fleet).setName(Translation.gameText("chart.anomaly.derelict_forge.guards.name"));
        verify(fleet).setNoFactionInName(true);
    }

    @Test
    void fleetParametersFollowThePlanWithoutAnyMarketOrHyperspaceLocation() {
        PlannedFleet planned = new PlannedFleet(FleetRole.BOSS, 0, new FleetStrength(250f, 0.9f, 3, 2, 0), 2);

        FleetParamsV3 params = ChartAnomalyFleets.fleetParams("hegemony", planned, new Random(5));

        assertEquals("hegemony", params.factionId);
        assertNull(params.source);
        assertNull(params.locInHyper);
        assertEquals(0.9f, params.qualityOverride);
        assertEquals(250f, params.combatPts);
        assertEquals(3, params.officerLevelBonus);
        assertEquals(2, params.officerNumberBonus);
        assertNull(params.averageSMods);
        assertEquals(Boolean.TRUE, params.ignoreMarketFleetSizeMult);
        assertEquals(Boolean.TRUE, params.doNotPrune);
        assertNotNull(params.random);
    }

    @Test
    void theBossIsRenamedAndMadeAggressive() {
        CampaignFleetAPI boss = taggedFleet();
        when(boss.hasAbility(anyString())).thenReturn(false);

        ChartAnomalyFleets.prepareForRole(boss, RUN_ID, 9, FleetRole.BOSS, 12, 77L);

        verify(boss).setName(anyString());
        verify(boss, never()).removeAbility(anyString());
        assertTrue(boss.getMemoryWithoutUpdate().getBoolean(MemFlags.FLEET_FIGHT_TO_THE_LAST));
        assertEquals(9, boss.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY));
        assertEquals(12, boss.getMemoryWithoutUpdate().get(ChartIds.STRENGTH_BONUS_MEMORY_KEY));
    }

    @Test
    void aFleetWithinItsSizeCapGetsNoStrengthBonus() {
        CampaignFleetAPI patrol = taggedFleet();

        ChartAnomalyFleets.prepareForRole(patrol, RUN_ID, 9, FleetRole.PATROL, 0, 78L);

        assertFalse(patrol.getMemoryWithoutUpdate().contains(ChartIds.STRENGTH_BONUS_MEMORY_KEY));
    }

    @Test
    void everyChartFleetGetsAnAggressiveCommanderSoItJoinsFightsAtTheOddsOtherFactionsDo() {
        PersonAPI steady = commanderWith(Personalities.STEADY);
        PersonAPI reckless = commanderWith(Personalities.RECKLESS);

        ChartAnomalyFleets.prepareForRole(fleetCommandedBy(steady), RUN_ID, 9, FleetRole.PATROL, 0, 78L);
        ChartAnomalyFleets.prepareForRole(fleetCommandedBy(reckless), RUN_ID, 9, FleetRole.GUARD, 0, 79L);

        verify(steady).setPersonality(Personalities.AGGRESSIVE);
        verify(reckless, never()).setPersonality(anyString());
    }

    private static PersonAPI commanderWith(String personalityId) {
        PersonalityAPI personality = mock(PersonalityAPI.class);
        when(personality.getId()).thenReturn(personalityId);
        PersonAPI commander = mock(PersonAPI.class);
        when(commander.getPersonalityAPI()).thenReturn(personality);
        return commander;
    }

    private CampaignFleetAPI fleetCommandedBy(PersonAPI commander) {
        CampaignFleetAPI fleet = taggedFleet();
        when(fleet.getCommander()).thenReturn(commander);
        return fleet;
    }

    private CampaignFleetAPI taggedFleet() {
        CampaignFleetAPI fleet = engine.tagged(mock(CampaignFleetAPI.class));
        MemoryAPI fleetMemory = FakeChartContentEngine.memory();
        when(fleet.getMemoryWithoutUpdate()).thenReturn(fleetMemory);
        return fleet;
    }
}
