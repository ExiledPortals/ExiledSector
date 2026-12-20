package exiledsector.charts.anomaly.relay;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.AbilityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.content.ChartFleetVisibility;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartRelaysTest {

    private static final float HUNDREDTHS = 100f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private CampaignClockAPI clock;
    private long now;

    @BeforeEach
    void setUp() {
        SettingsAPI settings = game.settings();
        when(settings.getBaseTravelSpeed()).thenReturn(10f);
        when(settings.getSpeedPerBurnLevel()).thenReturn(20f);
        clock = game.clock();
        when(clock.getTimestamp()).thenAnswer(invocation -> now);
        when(clock.getElapsedDaysSince(anyLong())).thenAnswer(invocation -> (now - (long) invocation.getArgument(0)) / HUNDREDTHS);
    }

    private static ChartRun run() {
        return new ChartRun("run1", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
    }

    static ChartRun liveRelayRun() {
        ChartRun run = run();
        run.recordContent(new ChartContent(4, "pirates", "boss", 3, 2, List.of(RelayNetwork.ANOMALY_ID)));
        run.recordArrival();
        return run;
    }

    @Test
    void aWokenNavBuoyOrSensorArrayIsHandedToThePlayerLikeAVanillaObjective() {
        ChartRun run = run();
        StarSystemAPI system = mock(StarSystemAPI.class);
        SectorEntityToken buoy = RelayFixtures.relay(RelayKind.NAV_BUOY, new Vector2f());
        buoy.getMemoryWithoutUpdate().set(MemFlags.OBJECTIVE_NON_FUNCTIONAL, true);

        assertTrue(ChartRelays.wake(run, system, buoy, RelaySlot.of(RelayKind.NAV_BUOY)));

        verify(buoy).setFaction(Factions.PLAYER);
        assertFalse(buoy.getMemoryWithoutUpdate().contains(MemFlags.OBJECTIVE_NON_FUNCTIONAL));
        assertTrue(RelayStates.isWoken(run, RelaySlot.of(RelayKind.NAV_BUOY)));
        assertFalse(RelayStates.isWoken(run, RelaySlot.of(RelayKind.SENSOR_ARRAY)));
        assertFalse(ChartRelays.wake(run, system, buoy, RelaySlot.of(RelayKind.NAV_BUOY)));
        verify(system, never()).getFleets();
    }

    static ChartRun fullArrayRun() {
        ChartRun run = liveRelayRun();
        run.recordAtlasTreeLines(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_RELAY_FULL_ARRAY, 1f)));
        return run;
    }

    @Test
    void aWokenCommRelayNoLongerRevealsFleetsOnItsOwn() {
        ChartRun run = liveRelayRun();
        StarSystemAPI system = mock(StarSystemAPI.class);
        CampaignFleetAPI enemy = RelayFixtures.fleet(false, new Vector2f(9000f, 0f));
        when(system.getFleets()).thenReturn(List.of(enemy));
        SectorEntityToken relay = RelayFixtures.relay(RelayKind.COMM_RELAY, new Vector2f());
        relay.getMemoryWithoutUpdate().set(MemFlags.OBJECTIVE_NON_FUNCTIONAL, true);
        RelayStates.add(run, RelaySlot.of(RelayKind.NAV_BUOY), RelayStates.WOKEN);
        RelayStates.add(run, RelaySlot.of(RelayKind.SENSOR_ARRAY), RelayStates.WOKEN);

        assertTrue(ChartRelays.wake(run, system, relay, RelaySlot.of(RelayKind.COMM_RELAY)));

        assertTrue(RelayStates.allWoken(run));
        verify(enemy, never()).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);
        assertTrue(relay.getMemoryWithoutUpdate().getBoolean(MemFlags.OBJECTIVE_NON_FUNCTIONAL));
    }

    @Test
    void fullArrayRevealsEveryOtherFleetToThePlayerOnlyOnceTheLastRelayWakes() {
        ChartRun run = fullArrayRun();
        StarSystemAPI system = mock(StarSystemAPI.class);
        CampaignFleetAPI player = RelayFixtures.fleet(true, new Vector2f());
        CampaignFleetAPI enemy = RelayFixtures.fleet(false, new Vector2f(9000f, 0f));
        when(system.getFleets()).thenReturn(List.of(player, enemy));

        assertTrue(ChartRelays.wake(run, system, RelayFixtures.relay(RelayKind.COMM_RELAY, new Vector2f()), RelaySlot.of(RelayKind.COMM_RELAY)));
        assertTrue(ChartRelays.wake(run, system, RelayFixtures.relay(RelayKind.NAV_BUOY, new Vector2f()), RelaySlot.of(RelayKind.NAV_BUOY)));
        assertFalse(ChartRelays.fullArrayRevealing(run));
        verify(enemy, never()).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);

        assertTrue(ChartRelays.wake(run, system, RelayFixtures.relay(RelayKind.SENSOR_ARRAY, new Vector2f()), RelaySlot.of(RelayKind.SENSOR_ARRAY)));

        assertTrue(ChartRelays.fullArrayRevealing(run));
        assertEquals(ChartFleetVisibility.REVEAL_RANGE_MULT, enemy.getStats().getDynamic().getStat(Stats.DETECTED_BY_PLAYER_RANGE_MULT).getModifiedValue(), 0.001f);
        verify(enemy).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);
        assertEquals(1f, player.getStats().getDynamic().getStat(Stats.DETECTED_BY_PLAYER_RANGE_MULT).getModifiedValue(), 0.001f);
        verify(player, never()).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);
    }

    @Test
    void withAnExtraRelayFullArrayWaitsForTheFourth() {
        ChartRun run = fullArrayRun();
        RelayStates.recordExtraRelay(RelayStates.of(run), RelayKind.NAV_BUOY);
        StarSystemAPI system = mock(StarSystemAPI.class);
        CampaignFleetAPI enemy = RelayFixtures.fleet(false, new Vector2f(9000f, 0f));
        when(system.getFleets()).thenReturn(List.of(enemy));
        for (RelayKind kind : RelayKind.values()) {
            ChartRelays.wake(run, system, RelayFixtures.relay(kind, new Vector2f()), RelaySlot.of(kind));
        }

        assertEquals(4, RelayStates.slots(run).size());
        assertFalse(RelayStates.allWoken(run));
        verify(enemy, never()).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);

        assertTrue(ChartRelays.wake(run, system, RelayFixtures.relay(RelayKind.NAV_BUOY, new Vector2f()), RelaySlot.extraOf(RelayKind.NAV_BUOY)));

        assertTrue(RelayStates.allWoken(run));
        verify(enemy).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);
    }

    @Test
    void relayFlagsLiveOnTheRunRecord() {
        ChartRun run = run();
        assertEquals(0, RelayStates.flags(run, RelaySlot.of(RelayKind.COMM_RELAY)));

        RelayStates.add(run, RelaySlot.of(RelayKind.COMM_RELAY), RelayStates.PAID);
        assertFalse(RelayStates.readyToWake(run, RelaySlot.of(RelayKind.COMM_RELAY)));
        RelayStates.add(run, RelaySlot.of(RelayKind.COMM_RELAY), RelayStates.SYNCED);
        assertTrue(RelayStates.readyToWake(run, RelaySlot.of(RelayKind.COMM_RELAY)));
        assertEquals(RelayStates.PAID | RelayStates.SYNCED, RelayStates.flags(run, RelaySlot.of(RelayKind.COMM_RELAY)));
        assertEquals(0, RelayStates.flags(run, RelaySlot.of(RelayKind.NAV_BUOY)));
        assertFalse(RelayStates.allWoken(run));
    }

    @Test
    void stationKeepingNeedsTheFleetCloseAndSlowForTheWholeHold() {
        CampaignFleetAPI player = RelayFixtures.fleet(true, new Vector2f(100f, 0f));
        SectorEntityToken buoy = RelayFixtures.relay(RelayKind.NAV_BUOY, new Vector2f());

        assertFalse(ChartRelays.synced(clock, player, buoy, RelayKind.NAV_BUOY));
        assertFalse(advanceAndSync(10L, player, buoy, RelayKind.NAV_BUOY));
        assertFalse(advanceAndSync(10L, player, buoy, RelayKind.NAV_BUOY));
        assertTrue(advanceAndSync(10L, player, buoy, RelayKind.NAV_BUOY));

        player.getVelocity().set(200f, 0f);
        assertFalse(ChartRelays.synced(clock, player, buoy, RelayKind.NAV_BUOY));
        player.getVelocity().set(0f, 0f);
        assertFalse(ChartRelays.synced(clock, player, buoy, RelayKind.NAV_BUOY));

        CampaignFleetAPI far = RelayFixtures.fleet(true, new Vector2f(RelayRules.STATION_KEEPING_RANGE + 50f, 0f));
        assertFalse(ChartRelays.synced(clock, far, buoy, RelayKind.NAV_BUOY));
    }

    private boolean advanceAndSync(long hundredthsOfADay, CampaignFleetAPI player, SectorEntityToken relay, RelayKind kind) {
        now += hundredthsOfADay;
        return ChartRelays.synced(clock, player, relay, kind);
    }

    @Test
    void aHoldThatWentUncheckedStartsOver() {
        CampaignFleetAPI player = RelayFixtures.fleet(true, new Vector2f(100f, 0f));
        SectorEntityToken buoy = RelayFixtures.relay(RelayKind.NAV_BUOY, new Vector2f());

        assertFalse(ChartRelays.synced(clock, player, buoy, RelayKind.NAV_BUOY));
        assertFalse(advanceAndSync(30L, player, buoy, RelayKind.NAV_BUOY));
        assertFalse(advanceAndSync(10L, player, buoy, RelayKind.NAV_BUOY));
        assertFalse(advanceAndSync(10L, player, buoy, RelayKind.NAV_BUOY));
        assertTrue(advanceAndSync(10L, player, buoy, RelayKind.NAV_BUOY));
    }

    @Test
    void theCommRelayNeedsTheTransponderOnInRangeAndTheSensorArrayASensorBurst() {
        CampaignFleetAPI player = RelayFixtures.fleet(true, new Vector2f(RelayRules.WAKE_RANGE - 100f, 0f));
        SectorEntityToken relay = RelayFixtures.relay(RelayKind.COMM_RELAY, new Vector2f());
        SectorEntityToken array = RelayFixtures.relay(RelayKind.SENSOR_ARRAY, new Vector2f());
        AbilityPlugin burst = mock(AbilityPlugin.class);
        when(player.getAbility(Abilities.SENSOR_BURST)).thenReturn(burst);

        assertFalse(ChartRelays.synced(clock, player, relay, RelayKind.COMM_RELAY));
        when(player.isTransponderOn()).thenReturn(true);
        assertFalse(ChartRelays.synced(clock, player, relay, RelayKind.COMM_RELAY));
        assertFalse(advanceAndSync(15L, player, relay, RelayKind.COMM_RELAY));
        assertTrue(advanceAndSync(15L, player, relay, RelayKind.COMM_RELAY));

        assertFalse(ChartRelays.synced(clock, player, array, RelayKind.SENSOR_ARRAY));
        when(burst.isActiveOrInProgress()).thenReturn(true);
        assertTrue(ChartRelays.synced(clock, player, array, RelayKind.SENSOR_ARRAY));
        CampaignFleetAPI far = RelayFixtures.fleet(true, new Vector2f(RelayRules.WAKE_RANGE + 100f, 0f));
        when(far.getAbility(Abilities.SENSOR_BURST)).thenReturn(burst);
        assertFalse(ChartRelays.synced(clock, far, array, RelayKind.SENSOR_ARRAY));
    }

    @Test
    void restoringPowerTakesTheCostOnceAndWakesASyncedRelay() {
        IntelManagerAPI intelManager = game.intelManager();
        ChartRun run = run();
        StarSystemAPI system = mock(StarSystemAPI.class);
        SectorEntityToken array = RelayFixtures.relay(RelayKind.SENSOR_ARRAY, new Vector2f());
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getSupplies()).thenReturn(100f);
        when(cargo.getCommodityQuantity(Commodities.HEAVY_MACHINERY)).thenReturn(4f);
        RelayRules.Cost cost = new RelayRules.Cost(30, 10);

        assertFalse(ChartRelays.canAfford(cargo, cost));
        assertFalse(ChartRelays.restorePower(run, cargo, system, array, RelaySlot.of(RelayKind.SENSOR_ARRAY), cost));
        verify(intelManager, never()).addIntel(any(IntelInfoPlugin.class), anyBoolean());
        when(cargo.getCommodityQuantity(Commodities.HEAVY_MACHINERY)).thenReturn(10f);
        RelayStates.add(run, RelaySlot.of(RelayKind.SENSOR_ARRAY), RelayStates.SYNCED);

        assertTrue(ChartRelays.restorePower(run, cargo, system, array, RelaySlot.of(RelayKind.SENSOR_ARRAY), cost));

        verify(cargo).removeSupplies(30f);
        verify(cargo).removeCommodity(Commodities.HEAVY_MACHINERY, 10f);
        assertTrue(RelayStates.isWoken(run, RelaySlot.of(RelayKind.SENSOR_ARRAY)));
        verify(array).setFaction(Factions.PLAYER);
        verify(intelManager).addIntel(any(RelayLogIntel.class), eq(false));
        assertFalse(ChartRelays.restorePower(run, cargo, system, array, RelaySlot.of(RelayKind.SENSOR_ARRAY), cost));
    }

    @Test
    void theRunCheckSyncsRelaysAndWakesThePaidOnes() {
        ChartRun run = liveRelayRun();
        ChartRuns.store(run);
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(game.sector().getStarSystem(run.systemId())).thenReturn(system);
        CampaignFleetAPI player = RelayFixtures.fleet(true, new Vector2f(500f, 0f));
        when(player.getContainingLocation()).thenReturn(system);
        when(game.sector().getPlayerFleet()).thenReturn(player);
        AbilityPlugin burst = mock(AbilityPlugin.class);
        when(burst.isActiveOrInProgress()).thenReturn(true);
        when(player.getAbility(Abilities.SENSOR_BURST)).thenReturn(burst);
        SectorEntityToken array = RelayFixtures.relay(RelayKind.SENSOR_ARRAY, new Vector2f());
        SectorEntityToken buoy = RelayFixtures.relay(RelayKind.NAV_BUOY, new Vector2f(9000f, 0f));
        when(system.getEntitiesWithTag(RelayNetwork.RELAY_TAG)).thenReturn(List.of(array, buoy));
        RelayStates.add(run, RelaySlot.of(RelayKind.SENSOR_ARRAY), RelayStates.PAID);

        assertTrue(ChartRelays.check(game.sector(), new AnomalyRun(run, system)));

        assertTrue(RelayStates.isWoken(run, RelaySlot.of(RelayKind.SENSOR_ARRAY)));
        assertFalse(RelayStates.has(run, RelaySlot.of(RelayKind.NAV_BUOY), RelayStates.SYNCED));
        assertFalse(ChartRelays.check(game.sector(), new AnomalyRun(run, system)));
        when(player.getContainingLocation()).thenReturn(mock(StarSystemAPI.class));
        assertFalse(ChartRelays.check(game.sector(), new AnomalyRun(run, system)));
    }

    @Test
    void theCostRisesWithTheTierAndFollowsTheCostLine() {
        ChartRun run = liveRelayRun();
        RelayRules.Cost plain = ChartRelays.costFor(run);

        assertEquals(new RelayRules.Cost(RelayRules.SUPPLIES_BASE + 4 * RelayRules.SUPPLIES_PER_TIER,
                RelayRules.MACHINERY_BASE + 4 * RelayRules.MACHINERY_PER_TIER), plain);
        assertEquals(new RelayRules.Cost(Math.round(plain.supplies() * 0.5f), Math.round(plain.machinery() * 0.5f)),
                RelayRules.costFor(4, ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_RELAY_COST_PERCENT, -50f)))
                        .anomalyMult(RelayNetwork.COST_KEY)));
        assertEquals("50% reduced supply and heavy machinery cost to wake relays", ChartModifier.CHART_RELAY_COST_PERCENT.description(-50f).plain());
        assertEquals("20% increased supply and heavy machinery cost to wake relays", ChartModifier.CHART_RELAY_COST_PERCENT.description(20f).plain());
    }

    @Test
    void aFullArrayAlsoRevealsFleetsThatTurnUpLater() {
        ChartRun run = fullArrayRun();
        ChartRuns.store(run);
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(game.sector().getStarSystem(run.systemId())).thenReturn(system);
        CampaignFleetAPI player = RelayFixtures.fleet(true, new Vector2f());
        when(player.getContainingLocation()).thenReturn(system);
        when(game.sector().getPlayerFleet()).thenReturn(player);
        CampaignFleetAPI defenders = RelayFixtures.fleet(false, new Vector2f(7000f, 0f));
        when(system.getFleets()).thenReturn(List.of(player, defenders));
        RelayStates.add(run, RelaySlot.of(RelayKind.COMM_RELAY), RelayStates.WOKEN);
        RelayStates.add(run, RelaySlot.of(RelayKind.NAV_BUOY), RelayStates.WOKEN);

        ChartRelays.check(game.sector(), new AnomalyRun(run, system));
        verify(defenders, never()).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);

        RelayStates.add(run, RelaySlot.of(RelayKind.SENSOR_ARRAY), RelayStates.WOKEN);
        ChartRelays.check(game.sector(), new AnomalyRun(run, system));

        verify(defenders).setExtendedDetectedAtRange(ChartFleetVisibility.REVEAL_EXTENDED_RANGE);
    }

    @Test
    void theHoldClockResetsWhenTheConditionBreaks() {
        MemoryAPI memory = new Memory();

        assertFalse(ChartRelays.held(clock, memory, true, 1f));
        assertTrue(memory.contains(ChartRelays.SYNC_SINCE_MEMORY_KEY));
        assertFalse(ChartRelays.held(clock, memory, false, 1f));
        assertFalse(memory.contains(ChartRelays.SYNC_SINCE_MEMORY_KEY));
        assertTrue(ChartRelays.held(clock, memory, true, 0f));
    }
}
