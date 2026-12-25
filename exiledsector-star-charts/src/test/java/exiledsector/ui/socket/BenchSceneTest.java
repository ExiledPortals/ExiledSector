package exiledsector.ui.socket;

import exiledsector.charts.anomaly.forge.ForgeSite;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.ui.chart.StarChartCraftingBench;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BenchSceneTest {

    @Test
    void theArtScalesByWholePixelsAndFallsBackBelowDoubleSize() {
        assertEquals(4f, BenchScene.scaleFor(1300f, 740f));
        assertEquals(3f, BenchScene.scaleFor(1279f, 900f), "width limits to x3");
        assertEquals(3f, BenchScene.scaleFor(2000f, 719f), "height limits to x3");
        assertEquals(2f, BenchScene.scaleFor(640f, 360f));
        assertEquals(1.5f, BenchScene.scaleFor(480f, 300f), 1e-6f, "tiny areas fit exactly instead of snapping to x1");
    }

    @Test
    void thePanelWrapsTheArtInItsFrame() {
        float scale = CraftingBenchGeometry.scaleFor(1300f + CraftingBenchGeometry.FRAME_INSET * 2f, 740f + CraftingBenchGeometry.FRAME_INSET * 2f);
        assertEquals(4f, scale);
        assertEquals(1280f + CraftingBenchGeometry.FRAME_INSET * 2f, CraftingBenchGeometry.sizeFor(scale, BenchScene.ART_WIDTH));
        assertEquals(720f + CraftingBenchGeometry.FRAME_INSET * 2f, CraftingBenchGeometry.sizeFor(scale, BenchScene.ART_HEIGHT));
    }

    @Test
    void storageSitsBesideTheBenchOnlyWhenTheBenchCanStillDrawAtTripleSize() {
        assertTrue(CraftingBench.fitsSideBySide(1840f, 1000f), "1920x1080 with margins");
        assertFalse(CraftingBench.fitsSideBySide(1286f, 688f), "1366x768 with margins uses the drawer");
    }

    @Test
    void tilesStayClearOfTheConsolesTheNoticeAndTheDetailsPlateInEveryMode() {
        assertTilesClear(BenchMode.HULL_ITEMS, Nanoswarm.values().length);
        assertTilesClear(StarChartCraftingBench.MODE, StarChartCipher.KERNELS_ON_CHARTS.size() + StarChartCipher.values().length);
    }

    private static void assertTilesClear(BenchMode mode, int tileCount) {
        float halfTile = BenchScene.TILE_SIZE / 2f;
        float[][] centres = new float[tileCount][];
        for (int index = 0; index < tileCount; index++) {
            float angle = CraftingBenchGeometry.tileAngle(index, tileCount);
            float centreX = mode.socketX() + mode.orbitRadiusX() * (float) Math.cos(angle);
            float centreY = mode.socketY() - mode.orbitRadiusY() * (float) Math.sin(angle);
            centres[index] = new float[]{centreX, centreY};
            String tile = mode + " tile " + index;
            assertTrue(centreY + halfTile < BenchScene.detailsTop(mode), tile + " overlaps the details plate");
            assertTrue(centreY - halfTile >= 0f, tile + " leaves the top of the art");
            assertTrue(centreX - halfTile >= 0f && centreX + halfTile <= BenchScene.ART_WIDTH, tile + " leaves the art");
        }
        for (int index = 1; index < tileCount; index++) {
            float gapX = Math.abs(centres[index][0] - centres[index - 1][0]);
            float gapY = Math.abs(centres[index][1] - centres[index - 1][1]);
            assertTrue(Math.max(gapX, gapY) >= BenchScene.TILE_SIZE, mode + " tiles " + (index - 1) + " and " + index + " overlap");
        }
    }

    @Test
    void theDetailsPlateStartsJustUnderTheSocketGraphicInEveryModeAndFitsTheArt() {
        for (BenchMode mode : List.of(BenchMode.HULL_ITEMS, StarChartCraftingBench.MODE, ForgeSite.DERELICT_FORGE.benchMode(),
                ForgeSite.ABYSSAL_RESEARCH_COMPLEX.benchMode())) {
            float gap = BenchScene.detailsTop(mode) - (mode.socketY() + BenchScene.SLOT_RADIUS * 1.05f);
            assertTrue(gap > 0f && gap < 3f, mode + " plate does not start just under its socket graphic");
            assertTrue(BenchScene.detailsTop(mode) < BenchScene.CHART_DETAILS_BOTTOM, mode + " plate has no height");
        }
        assertTrue(BenchScene.DETAILS_BOTTOM <= BenchScene.ART_HEIGHT);
    }

    @Test
    void theStarfieldBenchesCentreTheSocket() {
        for (BenchMode mode : new BenchMode[]{BenchMode.HULL_ITEMS, StarChartCraftingBench.MODE}) {
            assertEquals(BenchScene.ART_WIDTH / 2f, mode.socketX(), 1e-6f, mode + " socket is off-centre");
        }
    }

    @Test
    void theOpenWormholeButtonSitsUnderTheShortenedChartPlateInsideTheArt() {
        assertTrue(BenchScene.CHART_DETAILS_BOTTOM < BenchScene.DETAILS_BOTTOM);
        assertTrue(BenchScene.CHART_DETAILS_BOTTOM < BenchScene.OPEN_BUTTON_TOP, "the button overlaps the plate");
        assertTrue(BenchScene.OPEN_BUTTON_TOP + BenchScene.OPEN_BUTTON_HEIGHT <= BenchScene.ART_HEIGHT, "the button runs off the art");
    }
}
