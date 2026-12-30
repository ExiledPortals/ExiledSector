package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.charts.ChartIds;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    void aFortifiedDepotIsAnArmedStationThatHoldsTheVaultWhileItStands() {
        PostSystem postSystem = new PostSystem();
        PostScript script = place(postSystem, line(ChartModifier.CHART_LISTENING_POST_ARMED_STATION, 1f),
                line(ChartModifier.CHART_LISTENING_POST_PURGE_HELD, 1f));
        CampaignFleetAPI station = script.armedPost();
        script.livingPickets().forEach(DepotNodesTest::withMembers);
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
}
