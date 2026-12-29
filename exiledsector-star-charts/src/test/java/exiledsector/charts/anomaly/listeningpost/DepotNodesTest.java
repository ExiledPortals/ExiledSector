package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken.VisibilityLevel;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DepotNodesTest {

    private static final float EPSILON = 1e-4f;
    private static final Vector2f ENTRY = new Vector2f(9000f, 0f);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private ChartRun run;

    @BeforeEach
    void setUp() {
        run = new ChartRun(PostSystem.RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        ChartRuns.store(run);
    }

    private static ChartGenContext withLines(AppliedEffect... lines) {
        return ChartGenContext.of(List.of(lines));
    }

    private static AppliedEffect line(ChartModifier modifier, float magnitude) {
        return new AppliedEffect(modifier, magnitude);
    }

    private PostScript place(PostSystem postSystem, AppliedEffect... lines) {
        run.recordAtlasTreeLines(List.of(lines));
        PostScript script = PostSystem.placeIn(postSystem.site(withLines(lines), ENTRY, 4L), run);
        when(game.playerFleet().getContainingLocation()).thenReturn(postSystem.system);
        return script;
    }

    private static void withMembers(CampaignFleetAPI fleet) {
        FleetDataAPI fleetData = TestFleet.of(mock(FleetMemberAPI.class)).getFleetData();
        when(fleet.getFleetData()).thenReturn(fleetData);
        doAnswer(invocation -> {
            when(fleet.isAlive()).thenReturn(false);
            return null;
        }).when(fleet).despawn(any(), any());
    }

    @Test
    void theTuningReadsEveryDepotLineAndCountsThePrototypesOnOffer() {
        DepotTuning none = DepotTuning.of(ChartGenContext.none());
        assertEquals(DepotTuning.NONE, none);
        assertEquals(VaultPrototypes.PICKS, none.prototypePicks(true));
        assertEquals(1, none.prototypePicks(false));

        DepotTuning tuned = DepotTuning.of(withLines(line(ChartModifier.CHART_LISTENING_POST_INSTANT_ALARM, 1f),
                line(ChartModifier.CHART_LISTENING_POST_UNSEEN_PROTOTYPES, 2f), line(ChartModifier.CHART_LISTENING_POST_PROTOTYPES, 1f),
                line(ChartModifier.CHART_LISTENING_POST_ARMED_STATION, 1f), line(ChartModifier.CHART_LISTENING_POST_STOLEN_CHARTS, 3f)));

        assertTrue(tuned.instantAlarm());
        assertTrue(tuned.armedPost());
        assertFalse(tuned.purgeHeld());
        assertEquals(3, tuned.maxStolenCharts());
        assertEquals(VaultPrototypes.PICKS + 3, tuned.prototypePicks(true));
        assertEquals(2, tuned.prototypePicks(false));
    }

    @Test
    void garrisonLookoutsAreHalfTheBossFleet() {
        PostSystem plain = new PostSystem();
        place(plain);
        FleetParamsV3 plainLookout = plain.engine.fleetParams.get(0);

        PostSystem garrisoned = new PostSystem();
        place(garrisoned, line(ChartModifier.CHART_LISTENING_POST_GARRISON_PICKETS, 1f));
        FleetParamsV3 garrisonLookout = garrisoned.engine.fleetParams.get(0);

        assertEquals(FleetTypes.PATROL_SMALL, plainLookout.fleetType);
        assertEquals(FleetTypes.PATROL_LARGE, garrisonLookout.fleetType);
        assertTrue(garrisonLookout.combatPts > plainLookout.combatPts);
    }

    @Test
    void garrisonLookoutSizeComesFromTheLargerOfTheBossAndAChartFleet() {
        exiledsector.charts.generation.ChartTier tier = exiledsector.charts.generation.ChartTiers.forTier(6);
        float expected = Math.max(tier.bossSize(), tier.fleetSize()) * ListeningPostRules.GARRISON_LOOKOUT_BOSS_SHARE;

        assertEquals(expected, ListeningPostRules.lookoutSize(tier, true), EPSILON);
        assertEquals(tier.fleetSize() * ListeningPostRules.LOOKOUT_SIZE_SHARE, ListeningPostRules.lookoutSize(tier, false), EPSILON);
    }

    @Test
    void hairTriggerRaisesTheAlarmTheMomentALookoutIdentifiesTheFleet() {
        PostSystem postSystem = new PostSystem();
        PostScript script = place(postSystem, line(ChartModifier.CHART_LISTENING_POST_INSTANT_ALARM, 1f));
        when(script.livingLookouts().get(0).getVisibilityLevelOfPlayerFleet()).thenReturn(VisibilityLevel.COMPOSITION_DETAILS);

        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);

        assertTrue(PostState.of(run).alarm());
    }

    @Test
    void huntingLookoutsInterceptThePlayerAndLeaveThePostUnguarded() {
        PostSystem postSystem = new PostSystem();
        PostScript script = place(postSystem, line(ChartModifier.CHART_LISTENING_POST_HUNTING_PICKETS, 1f));
        List<CampaignFleetAPI> lookouts = script.livingLookouts();

        assertTrue(script.raiseAlarm(run));

        for (CampaignFleetAPI lookout : lookouts) {
            FakeChartContentEngine.Assignment assignment = postSystem.assignments(lookout).get(0);
            assertEquals(FleetAssignment.INTERCEPT, assignment.assignment());
            assertSame(game.playerFleet(), assignment.target());
            assertTrue(Lookouts.isHunting(lookout));
            assertTrue(lookout.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE));
            assertTrue(lookout.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_NO_JUMP));
        }
        assertTrue(script.hunted());
        assertFalse(script.defended());
        for (CampaignFleetAPI lookout : lookouts) {
            lookout.setLocation(postSystem.post().getLocation().x, postSystem.post().getLocation().y);
        }
        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);
        assertNull(script.guard());
        assertEquals(lookouts.size(), script.livingLookouts().size());
    }

    @Test
    void huntingLookoutsSearchAroundThePostWhileThePlayerIsAway() {
        PostSystem postSystem = new PostSystem();
        PostScript script = place(postSystem, line(ChartModifier.CHART_LISTENING_POST_HUNTING_PICKETS, 1f));
        script.raiseAlarm(run);
        CampaignFleetAPI lookout = script.livingLookouts().get(0);
        when(game.playerFleet().getContainingLocation()).thenReturn(null);
        lookout.clearAssignments();

        script.check(game.sector(), run, ListeningPostRules.CHECK_DAYS);

        assertEquals(FleetAssignment.PATROL_SYSTEM, postSystem.assignments(lookout).get(0).assignment());
    }

    @Test
    void aFortifiedDepotIsAnArmedStationThatHoldsTheVaultWhileItStands() {
        PostSystem postSystem = new PostSystem();
        PostScript script = place(postSystem, line(ChartModifier.CHART_LISTENING_POST_ARMED_STATION, 1f),
                line(ChartModifier.CHART_LISTENING_POST_PURGE_HELD, 1f));
        CampaignFleetAPI station = script.armedPost();
        script.livingLookouts().forEach(DepotNodesTest::withMembers);
        station.setLocation(300f, 40f);

        assertNotNull(station);
        assertTrue(ArmedPost.isArmedPost(station));
        assertEquals(List.of(ArmedPost.fallbackVariant(4)), postSystem.engine.stationVariants);
        assertTrue(station.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_NO_JUMP));

        script.raiseAlarm(run);
        script.check(game.sector(), run, 1f);
        assertEquals(1f, PostState.of(run).vaultShare(), EPSILON);
        assertTrue(script.purgeHeld(run));
        assertSame(station, script.gatherDefenders());
        assertEquals(station.getLocation(), script.guard().getLocation());
        assertTrue(script.defended());

        when(station.isAlive()).thenReturn(false);
        script.check(game.sector(), run, 1f);
        assertEquals(1f - ListeningPostRules.PURGE_PER_DAY, PostState.of(run).vaultShare(), EPSILON);
    }

    @Test
    void anArmedStationWithoutThePurgeLineStillLetsTheVaultBurn() {
        PostSystem postSystem = new PostSystem();
        PostScript script = place(postSystem, line(ChartModifier.CHART_LISTENING_POST_ARMED_STATION, 1f));

        script.raiseAlarm(run);
        script.check(game.sector(), run, 1f);

        assertFalse(script.purgeHeld(run));
        assertEquals(1f - ListeningPostRules.PURGE_PER_DAY, PostState.of(run).vaultShare(), EPSILON);
    }

    @Test
    void fallbackStationsFollowTheBossStationTierBands() {
        String[] bands = ArmedPost.FALLBACK_VARIANTS;
        int band = ArmedPost.TIERS_PER_FALLBACK_VARIANT;
        assertEquals(bands[0], ArmedPost.fallbackVariant(1));
        assertEquals(bands[0], ArmedPost.fallbackVariant(band));
        assertEquals(bands[1], ArmedPost.fallbackVariant(band + 1));
        assertEquals(bands[bands.length - 1], ArmedPost.fallbackVariant(2 * band + 1));
        assertEquals(bands[bands.length - 1], ArmedPost.fallbackVariant(ChartTiers.HIGHEST_TIER));
    }

    @Test
    void theAlarmKeyNamesAFortifiedDepotWhenTheVaultIsHeld() {
        assertEquals("chart.anomaly.listening_post.dialog.purged", PostDialog.alarmKey(false, true));
        assertEquals("chart.anomaly.listening_post.dialog.fortified", PostDialog.alarmKey(true, true));
        assertEquals("chart.anomaly.listening_post.dialog.guarded", PostDialog.alarmKey(true, false));
    }
}
