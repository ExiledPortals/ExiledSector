package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.MockSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SectorAnomalyHostTest {

    private record OpensDialog(String id, InteractionDialogPlugin dialog) implements RunParticipant {

        @Override
        public InteractionDialogPlugin dialogFor(AnomalyRun run, SectorEntityToken target) {
            return run.inChart() ? null : dialog;
        }
    }

    @AfterEach
    void tearDown() {
        ChartAnomalies.resetForTests();
    }

    @Test
    void aSectorHostKeepsItsAnomalyStateInTheSystemsMemory() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", "first");
        AnomalyRun host = new AnomalyRun(null, system);

        host.state("first").put("site", "rock");
        host.state("first").addToList("scouted", "rock");
        host.state("second").put("site", 3);

        assertEquals("rock", host.state("first").text("site"));
        assertTrue(host.state("first").listHas("scouted", "rock"));
        assertEquals(3, SectorAnomalyHost.state(system, "second").integer("site"));
        assertNull(SectorAnomalyHost.state(SectorHostSystems.system("elsewhere"), "first").text("site"));

        host.state("first").put("site", (String) null);
        assertFalse(host.state("first").has("site"));
    }

    @Test
    void aSectorHostPlaysAtTierOneWithNoFactionOrTuning() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", "first", "second");
        AnomalyRun host = new AnomalyRun(null, system);

        assertFalse(host.inChart());
        assertEquals(1, host.tier());
        assertNull(host.contentFaction());
        assertSame(ChartGenContext.none(), host.context());
        assertEquals(1, host.loot().tier());
        assertEquals(List.of("first", "second"), host.anomalyIds());
        assertEquals(ChartIds.SECTOR_HOST_PREFIX + "corvus", host.runId());
    }

    @Test
    void sectorHostEntitiesAreTaggedApartFromChartEntities() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", "first");
        AnomalyRun host = new AnomalyRun(null, system);
        SectorEntityToken entity = mock(SectorEntityToken.class);

        ChartIds.tagForRun(entity, host.runId());

        verify(entity).addTag(ChartIds.SECTOR_ANOMALY_TAG);
        verify(entity).addTag(ChartIds.runTag(host.runId()));
        verify(entity, never()).addTag(ChartIds.ENTITY_TAG);
    }

    @Test
    void removingTheLastAnomalyClearsTheHost() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", "first", "second");
        SectorAnomalyHost.state(system, "first").put("site", "rock");
        SectorAnomalyHost.state(system, "second").put("site", "ice");

        SectorAnomalyHost.removeAnomaly(system, "first");
        assertEquals(List.of("second"), SectorAnomalyHost.anomalyIds(system));
        assertNull(SectorAnomalyHost.state(system, "first").text("site"));
        assertEquals("ice", SectorAnomalyHost.state(system, "second").text("site"));
        assertTrue(SectorAnomalyHost.isHost(system));

        SectorAnomalyHost.removeAnomaly(system, "second");
        assertEquals(List.of(), SectorAnomalyHost.anomalyIds(system));
        assertFalse(SectorAnomalyHost.isHost(system));
    }

    @Test
    void dialogsRouteThroughASectorHostToItsOwnAnomaliesOnly() {
        InteractionDialogPlugin first = mock(InteractionDialogPlugin.class);
        InteractionDialogPlugin second = mock(InteractionDialogPlugin.class);
        ChartAnomalies.useForTests(List.of(new OpensDialog("first", first), new OpensDialog("second", second)), List.of());
        try (MockSector ignored = new MockSector()) {
            SectorEntityToken inHost = LiveAnomalyRuns.placedIn(mock(SectorEntityToken.class), SectorHostSystems.hosting("corvus", "second"));
            SectorEntityToken elsewhere = LiveAnomalyRuns.placedIn(mock(SectorEntityToken.class), SectorHostSystems.system("askonia"));

            assertSame(second, ChartAnomalies.dialogFor(inHost));
            assertNull(ChartAnomalies.dialogFor(elsewhere));
            assertNull(AnomalyRun.in(elsewhere.getContainingLocation()));
        }
    }
}
