package exiledsector.ui.atlas;

import exiledsector.charts.atlas.AtlasAmbience;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasDecoration;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasAnomalyChance;
import exiledsector.charts.atlas.AtlasRegion;
import exiledsector.charts.atlas.AtlasRules;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.TerritoryFactions;
import exiledsector.charts.atlas.TestAtlasRules;
import exiledsector.charts.atlas.TestTerritories;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.decoration.LaneFleetTraffic;
import exiledsector.ui.node.NodeMetrics;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasSceneryTest {

    private static final long SEED = 0x5ce4eL;
    private static final Map<String, AtlasDecoration> DECORATIONS = Map.of(
            "probe", new AtlasDecoration("probe", List.of("graphics/stations/survey_probe.png"), "", 1, 1, 0.05f, 0.2f, 1, 0f, 4f, 0.02f, null, null, 0.9f,
                    0f, 0f, List.of("debris")),
            "debris", new AtlasDecoration("debris", List.of("graphics/debris/debris_sheet0.png"), "graphics/debris/debris_sheet0_glow.png", 4, 4,
                    0.012f, 0.5f, 12, 0.1f, 25f, 0.008f, null, null, 1f, 0f, 0f, List.of()));
    private static final AtlasAmbience GRAVEYARD = new AtlasAmbience(0f, null, Map.of("probe", 1f, "debris", 2f), 2f);

    private static AtlasMapCanvas canvas() {
        return canvas(new AtlasState(SEED));
    }

    private static AtlasMapCanvas canvas(AtlasState state) {
        AtlasRules rules = TestAtlasRules.over(TestAtlasRules.region("graveyard", 1f)).voidRule(new AtlasAnomalyChance(0.5f, 0f, 0.5f)).build();
        AtlasGenerator generator = new AtlasGenerator(state.seed(), rules, TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
        AtlasScenery scenery = new AtlasScenery(state.seed(), id -> "graveyard".equals(id) ? GRAVEYARD : AtlasAmbience.BARE, DECORATIONS::get);
        return new AtlasMapCanvas(generator, state, scenery, null);
    }

    @Test
    void knownSpaceReachesOneCellPastEveryVisibleSystemButNoFurther() {
        AtlasMapCanvas canvas = canvas();
        for (AtlasCell visible : canvas.visibleCells()) {
            for (AtlasCell cell : visible.around(1)) {
                assertTrue(canvas.scenery().isKnown(cell), cell.toString());
            }
        }

        assertFalse(canvas.scenery().isKnown(new AtlasCell(400, 400)));
    }

    @Test
    void glowsPulseAndPingsRingOutOnTheirBeat() {
        assertEquals(1f, AtlasDecorations.pulseLevel(0f, 0.3f, 12f));
        assertEquals(0f, AtlasDecorations.pulseLevel(1.5f, 0f, 0f), 0.001f);
        assertEquals(1f, AtlasDecorations.pulseLevel(1.5f, 0f, 1f / 3f), 0.001f);
        assertEquals(0.5f, AtlasDecorations.pulseLevel(1.5f, 0.25f, 0f), 0.001f);
        assertEquals(-1f, AtlasDecorations.pingProgress(0f, 0f, 3f));
        assertEquals(0.5f, AtlasDecorations.pingProgress(6f, 0f, 6.5f), 0.001f);
        assertEquals(-1f, AtlasDecorations.pingProgress(6f, 0f, 3f));
        assertEquals(0.25f, AtlasDecorations.pingProgress(6f, 0.5f, 3.25f), 0.001f);
    }

    @Test
    void everyClaimedSystemShowsItsCommandCentresTerritory() {
        AtlasMapCanvas canvas = canvas();
        boolean anyClaimed = false;
        for (AtlasCell cell : canvas.visibleCells()) {
            if (canvas.generator().isVoid(cell)) {
                continue;
            }
            String territoryId = canvas.scenery().territoryAt(cell);
            assertEquals(canvas.state().territoryAt(cell), territoryId, cell.toString());
            if (territoryId != null) {
                anyClaimed = true;
                assertEquals("pirates", TerritoryFactions.factionOfTerritory(territoryId));
            }
        }

        assertTrue(anyClaimed);
    }

    @Test
    void knownBiomeCellsShowTheirBiomeButOpenSpaceNone() {
        AtlasMapCanvas canvas = canvas();
        for (AtlasCell visible : canvas.visibleCells()) {
            for (AtlasCell cell : visible.around(1)) {
                String regionId = canvas.scenery().regionAt(cell);
                assertEquals(AtlasRegion.NORMAL.equals(regionId) ? null : regionId, canvas.scenery().biomeAt(cell), cell.toString());
            }
        }

        assertEquals(null, canvas.scenery().biomeAt(AtlasCell.ORIGIN));
    }

    @Test
    void aNewCommandCentreDrawsItsFactionsTerritoryAndTraffic() {
        AtlasState state = new AtlasState(SEED);
        AtlasMapCanvas before = canvas(state);
        AtlasCell captured = before.visibleCells().stream().filter(cell -> !before.generator().isVoid(cell) && !cell.equals(AtlasCell.ORIGIN))
                .findFirst().orElseThrow();
        TestTerritories.establish(state, captured, "hegemony");

        AtlasMapCanvas canvas = canvas(state);

        assertEquals(TerritoryFactions.territoryId("hegemony", captured), canvas.scenery().territoryAt(captured));
        assertTrue(AtlasFleetTraffic.ports(canvas).stream().anyMatch(port -> port.id() == captured.pack() && "hegemony".equals(port.factionId())));
    }

    @Test
    void everyVisibleSystemButTheGatewayIsAPortWithItsVisibleLanes() {
        AtlasMapCanvas canvas = canvas();
        List<LaneFleetTraffic.Port> ports = AtlasFleetTraffic.ports(canvas);
        long systems = canvas.visibleCells().stream().filter(cell -> !canvas.generator().isVoid(cell) && !cell.equals(AtlasCell.ORIGIN)).count();

        assertEquals(systems, ports.size());
        for (LaneFleetTraffic.Port port : ports) {
            float systemSize = canvas.systemSize(AtlasCell.unpack(port.id()));
            assertTrue(port.innerRadius() > NodeMetrics.donutRadius(NodeMetrics.NODE_SIZE * AtlasMapCanvas.NODE_SCALE) * systemSize);
            assertTrue(port.outerRadius() > port.innerRadius());
            for (long neighbour : port.neighbours()) {
                assertTrue(canvas.visibleCells().contains(AtlasCell.unpack(neighbour)));
            }
        }
    }

    @Test
    void fleetsDrawnAtDoubleSizeStillCircleTheirSystems() {
        List<LaneFleetTraffic.Port> ports = AtlasFleetTraffic.ports(canvas());
        List<LaneFleetTraffic.Port> scaled = AtlasFleetTraffic.fleetSpace(ports);
        TreeViewport view = unboundedView(640f, 360f, 0.25f);
        TreeViewport fleetView = unboundedView(640f, 360f, 0.25f * AtlasFleetTraffic.FLEET_SCALE);

        assertEquals(2f, AtlasFleetTraffic.FLEET_SCALE);
        for (int index = 0; index < ports.size(); index++) {
            LaneFleetTraffic.Port port = ports.get(index);
            LaneFleetTraffic.Port fleetPort = scaled.get(index);
            assertEquals(view.screenX(port.x()), fleetView.screenX(fleetPort.x()), 0.01f);
            assertEquals(view.screenY(port.y()), fleetView.screenY(fleetPort.y()), 0.01f);
            assertEquals(port.outerRadius() * view.zoom(), fleetPort.outerRadius() * fleetView.zoom(), 0.01f);
            assertEquals(port.neighbours(), fleetPort.neighbours());
        }
    }

    private static TreeViewport unboundedView(float centerX, float centerY, float zoom) {
        return new TreeViewport(centerX, centerY, zoom, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY);
    }
}
