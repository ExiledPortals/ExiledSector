package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.SectorEntityToken.VisibilityLevel;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostScriptTest {

    private static final float EPSILON = 1e-4f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private PostSystem postSystem;
    private ChartRun run;
    private PostScript script;

    @BeforeEach
    void setUp() {
        postSystem = new PostSystem();
        run = new ChartRun(PostSystem.RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        ChartRuns.store(run);
        script = PostSystem.placeIn(postSystem.site(ChartGenContext.none(), new Vector2f(9000f, 0f), 4L), run);
        when(game.playerFleet().getContainingLocation()).thenReturn(postSystem.system);
    }

    private void seenBy(CampaignFleetAPI lookout, VisibilityLevel level) {
        when(lookout.getVisibilityLevelOfPlayerFleet()).thenReturn(level);
    }

    private PostState state() {
        return PostState.of(run);
    }

    @Test
    void sensorContactBuildsSuspicionAndLosingItDrainsIt() {
        CampaignFleetAPI lookout = script.livingLookouts().get(0);
        seenBy(lookout, VisibilityLevel.SENSOR_CONTACT);

        script.check(game.sector(), run, 1f);
        assertEquals(ListeningPostRules.SUSPICION_PER_DAY, state().suspicion(), EPSILON);

        seenBy(lookout, VisibilityLevel.NONE);
        script.check(game.sector(), run, 1f);
        assertEquals(ListeningPostRules.SUSPICION_PER_DAY - ListeningPostRules.SUSPICION_DRAIN_PER_DAY, state().suspicion(), EPSILON);
        assertTrue(state().quiet());
    }

    @Test
    void lookoutStationsMoveWithThePostBeforeAndAfterItsVaultIsTaken() {
        Vector2f postAt = postSystem.post().getLocation();

        postAt.translate(500f, -300f);
        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);
        assertStationsAround(postAt);

        PostState.record(run, state().asTaken());
        postAt.translate(-800f, 200f);
        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);
        assertStationsAround(postAt);
    }

    private void assertStationsAround(Vector2f postAt) {
        for (LookoutStation station : script.stations()) {
            Vector2f expected = station.around(postAt);
            Vector2f point = pointOf(station).getLocation();
            assertEquals(expected.x, point.x, EPSILON);
            assertEquals(expected.y, point.y, EPSILON);
        }
    }

    private SectorEntityToken pointOf(LookoutStation station) {
        CampaignFleetAPI lookout = script.livingLookouts().stream().filter(fleet -> station.fleetId().equals(fleet.getId())).findFirst().orElseThrow();
        return postSystem.assignments(lookout).stream().filter(order -> order.assignment() == FleetAssignment.ORBIT_PASSIVE).findFirst().orElseThrow().target();
    }

    @Test
    void fullSuspicionRaisesTheAlarm() {
        seenBy(script.livingLookouts().get(0), VisibilityLevel.SENSOR_CONTACT);

        script.check(game.sector(), run, 1f / ListeningPostRules.SUSPICION_PER_DAY + 0.1f);

        assertTrue(state().alarm());
    }

    @Test
    void anIdentifyingLookoutRaisesTheAlarmOnceItsReportGoesOut() {
        CampaignFleetAPI lookout = script.livingLookouts().get(0);
        seenBy(lookout, VisibilityLevel.COMPOSITION_DETAILS);

        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);
        assertTrue(state().quiet());
        assertTrue(script.reportDaysLeft() >= 0f);

        seenBy(lookout, VisibilityLevel.NONE);
        script.check(game.sector(), run, ListeningPostRules.REPORT_DAYS);
        assertTrue(state().alarm());
    }

    @Test
    void destroyingTheIdentifyingLookoutStopsItsReport() {
        CampaignFleetAPI lookout = script.livingLookouts().get(0);
        seenBy(lookout, VisibilityLevel.COMPOSITION_AND_FACTION_DETAILS);
        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);

        when(lookout.isAlive()).thenReturn(false);
        script.check(game.sector(), run, ListeningPostRules.REPORT_DAYS * 2f);

        assertTrue(state().quiet());
        assertEquals(-1f, script.reportDaysLeft());
    }

    @Test
    void aLookoutThatSurvivesABattleWithThePlayerRaisesTheAlarm() {
        CampaignFleetAPI lookout = script.livingLookouts().get(0);
        BattleAPI battle = mock(BattleAPI.class);
        when(battle.isPlayerInvolved()).thenReturn(true);

        when(lookout.isEmpty()).thenReturn(true);
        script.reportBattleOccurred(lookout, null, battle);
        script.reportFleetDespawnedToListener(lookout, FleetDespawnReason.DESTROYED_BY_BATTLE, null);
        assertTrue(state().quiet());

        CampaignFleetAPI survivor = script.livingLookouts().get(0);
        script.reportBattleOccurred(survivor, null, battle);
        assertTrue(state().alarm());
    }

    @Test
    void theAlarmSendsTheLookoutsToThePostAndPurgesTheVault() {
        assertTrue(script.raiseAlarm(run));
        assertFalse(script.raiseAlarm(run));

        for (CampaignFleetAPI lookout : script.livingLookouts()) {
            List<FakeChartContentEngine.Assignment> assignments = postSystem.assignments(lookout);
            assertEquals(FleetAssignment.GO_TO_LOCATION, assignments.get(0).assignment());
            assertSame(postSystem.post(), assignments.get(0).target());
        }
        script.check(game.sector(), run, 1f);
        assertEquals(1f - ListeningPostRules.PURGE_PER_DAY, state().vaultShare(), EPSILON);
        script.check(game.sector(), run, 100f);
        assertEquals(ListeningPostRules.VAULT_FLOOR, state().vaultShare(), EPSILON);
    }

    @Test
    void lookoutsReachingThePostFormOneGuard() {
        List<CampaignFleetAPI> lookouts = script.livingLookouts();
        List<FleetDataAPI> rosters = new ArrayList<>();
        for (CampaignFleetAPI lookout : lookouts) {
            rosters.add(fleetData(lookout));
        }
        script.raiseAlarm(run);
        for (CampaignFleetAPI lookout : lookouts) {
            lookout.setLocation(postSystem.post().getLocation().x, postSystem.post().getLocation().y);
        }

        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);

        CampaignFleetAPI guard = script.guard();
        assertSame(lookouts.get(0), guard);
        assertTrue(Lookouts.isGuard(guard));
        assertTrue(guard.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE));
        assertFalse(guard.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_NON_AGGRESSIVE));
        assertEquals(FleetAssignment.ORBIT_AGGRESSIVE, postSystem.assignments(guard).get(0).assignment());
        assertEquals(lookouts.size(), rosters.get(0).getNumMembers());
        for (int index = 1; index < lookouts.size(); index++) {
            verify(lookouts.get(index)).despawn(FleetDespawnReason.OTHER, null);
        }
        assertTrue(script.livingLookouts().isEmpty());
    }

    @Test
    void engagingFromThePostGathersEveryLookoutAtOnce() {
        List<CampaignFleetAPI> lookouts = script.livingLookouts();
        lookouts.forEach(this::fleetData);
        script.raiseAlarm(run);

        CampaignFleetAPI guard = script.gatherDefenders();

        assertSame(lookouts.get(0), guard);
        assertTrue(script.livingLookouts().isEmpty());
        assertTrue(script.defended());
        when(guard.isEmpty()).thenReturn(true);
        assertNull(script.guard());
        assertFalse(script.defended());
    }

    private FleetDataAPI fleetData(CampaignFleetAPI fleet) {
        FleetDataAPI fleetData = TestFleet.of(mock(FleetMemberAPI.class)).getFleetData();
        when(fleet.getFleetData()).thenReturn(fleetData);
        doAnswer(invocation -> {
            when(fleet.isAlive()).thenReturn(false);
            return null;
        }).when(fleet).despawn(any(), any());
        return fleetData;
    }
}
