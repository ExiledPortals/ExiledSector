package exiledsector.charts.anomaly.settlingdust;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SettlingDustFleetsTest {

    private static final float TOLERANCE = 0.01f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        FactoryAPI factory = mock(FactoryAPI.class);
        game.global().when(Global::getFactory).thenReturn(factory);
        when(factory.createFleetMember(eq(FleetMemberType.SHIP), any(ShipVariantAPI.class)))
                .thenAnswer(invocation -> member(5, 7f, false));
    }

    private static FleetMemberAPI member(int fleetPoints, float deploymentPoints, boolean flagship) {
        TestMember member = TestMember.member().fleetPoints(fleetPoints).deploymentPoints(deploymentPoints);
        return (flagship ? member.flagship() : member).build();
    }

    private static CampaignFleetAPI chartFleet(String runId, float startFleetPoints, FleetMemberAPI... members) {
        CampaignFleetAPI fleet = TestFleet.of(members);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        when(fleet.getId()).thenReturn("guard");
        when(fleet.getFleetData().pickShipName(any(FleetMemberAPI.class), any(Random.class))).thenReturn("Copy");
        memory.set(ChartIds.fleetRunKey(runId), true);
        memory.set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        memory.set(ChartIds.START_FP_MEMORY_KEY, startFleetPoints);
        memory.set(ChartIds.START_DP_MEMORY_KEY, 30f);
        return fleet;
    }

    @Test
    void theLargestShipThatFitsIsCopiedAndTooBigShipsAreNot() {
        FleetMemberAPI flagship = member(20, 25f, true);
        FleetMemberAPI destroyer = member(6, 8f, false);
        FleetMemberAPI frigate = member(3, 4f, false);
        List<FleetMemberAPI> members = List.of(flagship, destroyer, frigate);

        assertSame(destroyer, SettlingDustFleets.pickSource(members, 7f));
        assertSame(frigate, SettlingDustFleets.pickSource(members, 2f));
        assertNull(SettlingDustFleets.pickSource(members, 1f));
        assertNull(SettlingDustFleets.pickSource(List.of(flagship), 50f));
    }

    @Test
    void eachStackGrowsTheFleetTowardsItsShareOfTheStartingSize() {
        CampaignFleetAPI fleet = chartFleet(LiveAnomalyRuns.RUN_ID, 20f, member(5, 7f, false));
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();

        SettlingDustFleets.growTo(fleet, 30f);
        assertEquals(2, fleet.getFleetData().getNumMembers());
        assertEquals(25f, memory.getFloat(ChartIds.START_FP_MEMORY_KEY), TOLERANCE);
        assertEquals(37f, memory.getFloat(ChartIds.START_DP_MEMORY_KEY), TOLERANCE);

        SettlingDustFleets.growTo(fleet, 60f);
        assertEquals(3, fleet.getFleetData().getNumMembers());
        assertEquals(10f, memory.getFloat(SettlingDustFleets.ADDED_FLEET_POINTS_KEY), TOLERANCE);
        assertEquals(30f, memory.getFloat(ChartIds.START_FP_MEMORY_KEY), TOLERANCE);
    }

    @Test
    void onlyHostileChartFleetsOfTheRunGrowAndNeverTheBoss() {
        ChartRun run = LiveAnomalyRuns.run();
        CampaignFleetAPI guard = chartFleet(run.runId(), 20f);
        CampaignFleetAPI otherRun = chartFleet("run2", 20f);
        CampaignFleetAPI looted = chartFleet(run.runId(), 20f);
        looted.getMemoryWithoutUpdate().set(ChartIds.LOOT_SPENT_MEMORY_KEY, true);
        CampaignFleetAPI friendly = chartFleet(run.runId(), 20f);
        friendly.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_MAKE_HOSTILE);
        CampaignFleetAPI bossDefenders = chartFleet(run.runId(), 20f);
        bossDefenders.getMemoryWithoutUpdate().set(ChartIds.BOSS_MEMORY_KEY, true);

        assertTrue(SettlingDustFleets.grows(guard, run));
        assertFalse(SettlingDustFleets.grows(otherRun, run));
        assertFalse(SettlingDustFleets.grows(looted, run));
        assertFalse(SettlingDustFleets.grows(friendly, run));
        assertFalse(SettlingDustFleets.grows(bossDefenders, run));
        assertFalse(SettlingDustFleets.grows(null, run));
    }

    @Test
    void theBossFleetNeverGrows() {
        ChartRun run = LiveAnomalyRuns.run();
        run.recordContent(new ChartContent(1, LiveAnomalyRuns.PIRATES, "boss", 3, 2, List.of()));
        CampaignFleetAPI boss = chartFleet(run.runId(), 20f);
        when(boss.getId()).thenReturn("boss");

        assertFalse(SettlingDustFleets.grows(boss, run));
    }

    @Test
    void fleetsWithoutItemDropsNeverGrow() {
        ChartRun run = LiveAnomalyRuns.run();
        CampaignFleetAPI stationLaunch = chartFleet(run.runId(), 20f);
        stationLaunch.getMemoryWithoutUpdate().unset(ChartIds.START_DP_MEMORY_KEY);

        assertFalse(SettlingDustFleets.grows(stationLaunch, run));
    }
}
