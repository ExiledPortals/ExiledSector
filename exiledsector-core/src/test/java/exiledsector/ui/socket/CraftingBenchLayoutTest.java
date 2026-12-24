package exiledsector.ui.socket;

import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.Nanoswarm;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftingBenchLayoutTest {

    @Test
    void nanoswarmTilesSpreadEvenlyOverTheTopOfTheSlotFromLeftToRight() {
        int tileCount = Nanoswarm.values().length;
        float firstAngle = (float) Math.PI + BenchScene.ORBIT_DROP_RADIANS;
        float lastAngle = -BenchScene.ORBIT_DROP_RADIANS;
        float spacing = (firstAngle - lastAngle) / (tileCount - 1);

        assertEquals(firstAngle, CraftingBenchPanel.tileAngle(0, tileCount), 1e-6f);
        for (int index = 1; index < tileCount; index++) {
            assertEquals(spacing, CraftingBenchPanel.tileAngle(index - 1, tileCount) - CraftingBenchPanel.tileAngle(index, tileCount), 1e-5f);
        }
        assertEquals(lastAngle, CraftingBenchPanel.tileAngle(tileCount - 1, tileCount), 1e-5f);
    }

    @Test
    void aLoneTileSitsAboveTheSlot() {
        assertEquals((float) (Math.PI / 2.0), CraftingBenchPanel.tileAngle(0, 1), 1e-6f);
    }

    @Test
    void columnTilesCentreBesideTheSlotAndATallColumnStaysInsideTheBench() {
        assertEquals(80f, CraftingBenchPanel.columnTileTop(0, 1, 100f, 40f, 10f, 300f));
        assertEquals(55f, CraftingBenchPanel.columnTileTop(0, 2, 100f, 40f, 10f, 300f));
        assertEquals(105f, CraftingBenchPanel.columnTileTop(1, 2, 100f, 40f, 10f, 300f));
        assertEquals(0f, CraftingBenchPanel.columnTileTop(0, 5, 60f, 40f, 10f, 300f));
    }

    @Test
    void aBenchModeNoDomainServesFallsBackToTheHullCraftingBench() {
        assertEquals(HullCraftingBench.INSTANCE, BenchModes.of(BenchMode.HULL_ITEMS));
        assertEquals(HullCraftingBench.INSTANCE, BenchModes.of(new BenchMode("graphics/exiledSector/ui/bench_derelict_forge.png", 165f, 88f, 58f, 42f)));
        assertEquals(BenchMode.HULL_ITEMS, BenchModes.modeFor(ItemType.STAR_CHART));
    }
}
