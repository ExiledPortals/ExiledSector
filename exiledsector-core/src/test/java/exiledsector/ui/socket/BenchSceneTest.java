package exiledsector.ui.socket;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BenchSceneTest {

    private static final int HULL_BENCH_ORBIT_TILES = 9;
    private static final float[] SCALES = {1f, 1.5f, 1.84f, 2f, 2.5f, 3f, 4f, 6f};

    @Test
    void neighbouringOrbitTilesNeverOverlapAtAnyScale() {
        BenchMode mode = BenchMode.HULL_ITEMS;
        for (float scale : SCALES) {
            float tileSize = BenchScene.tileSize(scale);
            for (int index = 1; index < HULL_BENCH_ORBIT_TILES; index++) {
                double previous = CraftingBenchGeometry.tileAngle(index - 1, HULL_BENCH_ORBIT_TILES);
                double current = CraftingBenchGeometry.tileAngle(index, HULL_BENCH_ORBIT_TILES);
                double across = Math.abs(Math.cos(current) - Math.cos(previous)) * mode.orbitRadiusX() * scale;
                double down = Math.abs(Math.sin(current) - Math.sin(previous)) * mode.orbitRadiusY() * scale;

                assertTrue(Math.max(across, down) >= tileSize, "scale " + scale + " tiles " + (index - 1) + " and " + index);
            }
        }
    }

    @Test
    void tilesKeepTheirUsualSizeOnceTheSceneIsLargeEnough() {
        assertEquals(45f, BenchScene.tileSize(3f));
        assertEquals(80f, BenchScene.tileSize(6f));
    }

    @Test
    void theMarketBenchCircleFitsTheSceneAndLeavesRoomForTheDetails() {
        float scale = CraftingBenchGeometry.dockedScale(1004f, 352f);
        OrbitShape circle = OrbitShape.circle(BenchMode.HULL_ITEMS);
        float tileSize = circle.tileSize(scale);

        assertTrue(1004f - CraftingBenchGeometry.sizeFor(scale, BenchScene.ART_WIDTH) >= CraftingBenchGeometry.SIDE_DETAILS_MIN_WIDTH);
        assertTrue((circle.socketY() - circle.radiusY()) * scale - tileSize / 2f >= 0f);
        assertTrue((circle.socketY() + circle.radiusY()) * scale + tileSize / 2f <= BenchScene.ART_HEIGHT * scale);
    }

    @Test
    void theMarketBenchCircleRunsClockwiseFromTheBottomLeftWithTheMiddleTileOnTopLikeTheArch() {
        OrbitShape circle = OrbitShape.circle(BenchMode.HULL_ITEMS);
        double step = 2.0 * Math.PI / HULL_BENCH_ORBIT_TILES;

        assertEquals(CraftingBenchGeometry.tileAngle(4, HULL_BENCH_ORBIT_TILES), circle.tileAngle(4, HULL_BENCH_ORBIT_TILES), 0.0001);
        assertEquals(Math.PI / 2.0, circle.tileAngle(4, HULL_BENCH_ORBIT_TILES), 0.0001);
        for (int index = 1; index < HULL_BENCH_ORBIT_TILES; index++) {
            assertEquals(step, circle.tileAngle(index - 1, HULL_BENCH_ORBIT_TILES) - circle.tileAngle(index, HULL_BENCH_ORBIT_TILES), 0.0001);
        }
        double first = circle.tileAngle(0, HULL_BENCH_ORBIT_TILES);
        double last = circle.tileAngle(HULL_BENCH_ORBIT_TILES - 1, HULL_BENCH_ORBIT_TILES);
        assertTrue(Math.cos(first) < 0 && Math.sin(first) < 0);
        assertEquals(-Math.cos(first), Math.cos(last), 0.0001);
        assertEquals(Math.sin(first), Math.sin(last), 0.0001);
    }
}
