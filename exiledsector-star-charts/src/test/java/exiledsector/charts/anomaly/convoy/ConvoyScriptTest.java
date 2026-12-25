package exiledsector.charts.anomaly.convoy;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.RecordedKitMocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ConvoyScriptTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private ConvoySystem convoySystem;
    private CampaignClockAPI clock;
    private CampaignFleetAPI playerFleet;
    private IntelManagerAPI intelManager;
    private float elapsedDays;

    @BeforeEach
    void setUp() {
        convoySystem = new ConvoySystem(5);
        clock = game.clock();
        when(clock.convertToDays(anyFloat())).thenAnswer(invocation -> invocation.getArgument(0));
        when(clock.getTimestamp()).thenReturn(1000L);
        when(clock.getElapsedDaysSince(anyLong())).thenAnswer(invocation -> elapsedDays);
        when(clock.getSecondsPerDay()).thenReturn(10f);
        intelManager = game.intelManager();
        when(game.sector().getStarSystem(ChartIds.systemId(ConvoySystem.RUN_ID))).thenReturn(convoySystem.system);
        playerFleet = game.playerFleet();
        ChartRuns.store(new ChartRun(ConvoySystem.RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1));
        SupplyConvoy.INSTANCE.generate(convoySystem.site(ChartGenContext.none()));
    }

    private ConvoyState convoy() {
        return convoySystem.script().convoys().get(0);
    }

    private List<FleetAssignment> orders() {
        List<FleetAssignment> orders = new ArrayList<>();
        for (FakeChartContentEngine.Assignment given : convoySystem.assignments(convoySystem.fleet(convoy()))) {
            orders.add(given.assignment());
        }
        return orders;
    }

    @Test
    void theScriptAddsOneIntelPerConvoyAndEndsWithTheRun() {
        ConvoyScript script = convoySystem.script();

        script.advance(0.01f);
        script.advance(0.01f);

        verify(intelManager, times(1)).addIntel(any(ConvoyIntel.class), anyBoolean());
        assertTrue(script.belongsToRun(ConvoySystem.RUN_ID));
        ChartRuns.delete(ConvoySystem.RUN_ID);
        script.advance(0.01f);
        assertTrue(script.isDone());
    }

    @Test
    void theConvoyWaitsAtTheEdgeUntilDaysAfterThePlayerArrives() {
        ConvoyScript script = convoySystem.script();
        script.advance(1f);
        assertEquals(ConvoyState.Phase.WAITING, convoy().phase());
        assertFalse(script.playerHasArrived());

        when(playerFleet.getContainingLocation()).thenReturn(convoySystem.system);
        script.advance(1f);
        assertTrue(script.playerHasArrived());
        elapsedDays = ConvoyRules.DEPARTURE_DAYS - 1f;
        script.advance(1f);
        assertEquals(ConvoyState.Phase.WAITING, convoy().phase());

        elapsedDays = ConvoyRules.DEPARTURE_DAYS;
        script.advance(1f);
        assertEquals(ConvoyState.Phase.EN_ROUTE, convoy().phase());
    }

    @Test
    void aDepartingConvoyVisitsEachWaypointThenUnloadsAtTheDestination() {
        ConvoyScript script = convoySystem.script();
        when(playerFleet.getContainingLocation()).thenReturn(convoySystem.system);
        script.advance(1f);
        elapsedDays = ConvoyRules.DEPARTURE_DAYS;
        script.advance(1f);

        List<FakeChartContentEngine.Assignment> given = convoySystem.assignments(convoySystem.fleet(convoy()));
        List<String> waypointIds = convoy().waypointIds();
        assertEquals(waypointIds.size() * 2 + 2, given.size());
        for (int i = 0; i < waypointIds.size(); i++) {
            assertEquals(FleetAssignment.GO_TO_LOCATION, given.get(i * 2).assignment());
            assertEquals(waypointIds.get(i), given.get(i * 2).target().getId());
            assertEquals(FleetAssignment.ORBIT_PASSIVE, given.get(i * 2 + 1).assignment());
        }
        SectorEntityToken destination = convoySystem.entities.get(convoy().destinationId());
        assertEquals(new FakeChartContentEngine.Assignment(FleetAssignment.GO_TO_LOCATION, destination), given.get(given.size() - 2));
        assertEquals(FleetAssignment.ORBIT_PASSIVE, given.get(given.size() - 1).assignment());
    }

    @Test
    void aConvoyAttackedAfterTheDeliveryLeavesThroughTheExit() {
        ConvoyScript script = convoySystem.script();
        convoy().setPhase(ConvoyState.Phase.DELIVERED);

        assertTrue(script.turnHostile(convoy()));

        List<FleetAssignment> given = orders();
        assertEquals(FleetAssignment.GO_TO_LOCATION_AND_DESPAWN, given.get(given.size() - 1));
    }

    @Test
    void attackingTheConvoyTurnsItHostileWithoutTouchingStanding() {
        ConvoyScript script = convoySystem.script();
        CampaignFleetAPI fleet = convoySystem.fleet(convoy());
        assertTrue(ConvoyEncounterDialog.wantsToHandle(fleet));

        assertTrue(script.turnHostile(convoy()));
        assertFalse(script.turnHostile(convoy()));

        assertTrue(convoy().isHostile());
        assertTrue(fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_HOSTILE));
        assertTrue(fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_IGNORE_PLAYER_COMMS));
        assertFalse(fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_NON_HOSTILE));
        assertTrue(fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_NO_REP_IMPACT));
        assertFalse(fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE));
        assertFalse(ConvoyEncounterDialog.wantsToHandle(fleet));
        verify(game.sector(), never()).adjustPlayerReputation(any(), any(String.class));
    }

    @Test
    void aPeacefulConvoyCannotSustainedBurnButFleesWithItOnceAttacked() {
        CampaignFleetAPI fleet = convoySystem.fleet(convoy());
        verify(fleet).removeAbility(Abilities.SUSTAINED_BURN);
        when(fleet.hasAbility(Abilities.SUSTAINED_BURN)).thenReturn(false);

        convoySystem.script().turnHostile(convoy());

        verify(fleet).addAbility(Abilities.SUSTAINED_BURN);
    }

    @Test
    void anInterdictionPulseThatReachesTheConvoyHoldsItAndTurnsItHostile() {
        ConvoyScript script = convoySystem.script();
        CampaignFleetAPI convoyFleet = convoySystem.fleet(convoy());
        SettingsAPI settings = game.settings();
        when(settings.getMaxSensorRange()).thenReturn(3000);
        StatBonus sensorRange = mock(StatBonus.class);
        when(sensorRange.computeEffective(anyFloat())).thenReturn(1000f);
        when(playerFleet.getSensorRangeMod()).thenReturn(sensorRange);
        when(convoyFleet.getSensorRangeMod()).thenReturn(sensorRange);
        MemoryAPI playerMemory = new Memory();
        when(playerFleet.getMemoryWithoutUpdate()).thenReturn(playerMemory);
        when(playerFleet.getContainingLocation()).thenReturn(convoySystem.system);
        Vector2f convoyFleetAt = convoyFleet.getLocation();
        when(playerFleet.getLocation()).thenReturn(new Vector2f(convoyFleetAt.x + 5000f, convoyFleetAt.y));

        playerMemory.set(MemFlags.JUST_DID_INTERDICTION_PULSE, true);
        script.check(game.sector());
        assertFalse(convoy().isHostile(), "a pulse out of range is no attack");

        elapsedDays = 1f;
        when(playerFleet.getLocation()).thenReturn(new Vector2f(convoyFleetAt.x + 100f, convoyFleetAt.y));
        script.check(game.sector());
        assertTrue(convoy().isHostile());
        script.advance(0.1f);
        verify(convoyFleet).goSlowOneFrame(true);
    }

    @Test
    void onlyABattleThePlayerFoughtAgainstTheConvoyCountsAsThePlayerBeatingIt() {
        CampaignFleetAPI convoy = mock(CampaignFleetAPI.class);
        BattleAPI againstConvoy = mock(BattleAPI.class);
        when(againstConvoy.isPlayerInvolved()).thenReturn(true);
        BattleAPI besideConvoy = mock(BattleAPI.class);
        when(besideConvoy.isPlayerInvolved()).thenReturn(true);
        when(besideConvoy.onPlayerSide(convoy)).thenReturn(true);

        assertTrue(ConvoyScript.playerBeat(convoy, againstConvoy));
        assertFalse(ConvoyScript.playerBeat(convoy, besideConvoy));
        assertFalse(ConvoyScript.playerBeat(convoy, mock(BattleAPI.class)));
        assertFalse(ConvoyScript.playerBeat(convoy, null));
    }

}
