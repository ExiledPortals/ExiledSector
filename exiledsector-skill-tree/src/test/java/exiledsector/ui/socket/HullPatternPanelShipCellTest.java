package exiledsector.ui.socket;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullPatternPanelShipCellTest {

    private static final float FLOOR_HEIGHT = HullPatternPanel.shipCellHeight(200f, 0f, 1);

    @Test
    void fewShipsGrowTheirCellsUpToTheTallestShape() {
        float tallestShape = HullPatternPanel.shipCellHeight(200f, 2000f, 0);

        assertTrue(tallestShape > FLOOR_HEIGHT);
        assertEquals(tallestShape, HullPatternPanel.shipCellHeight(200f, 2000f, 1), 0.001f);
        assertEquals(tallestShape, HullPatternPanel.shipCellHeight(200f, 4000f, 1), 0.001f);
    }

    @Test
    void someShipsShrinkTheirCellsSoEveryRowFitsTheGrid() {
        float gridHeight = 600f;
        float cellHeight = HullPatternPanel.shipCellHeight(200f, gridHeight, 4);

        assertTrue(cellHeight < HullPatternPanel.shipCellHeight(200f, gridHeight, 0), "cell " + cellHeight);
        assertTrue(HullPatternPanel.rowsHeight(cellHeight, 4) <= gridHeight, "rows " + HullPatternPanel.rowsHeight(cellHeight, 4));
    }

    @Test
    void manyShipsKeepTheirFloorHeightAndScrollTheGrid() {
        float gridHeight = 600f;
        float cellHeight = HullPatternPanel.shipCellHeight(200f, gridHeight, 10);

        assertEquals(FLOOR_HEIGHT, cellHeight, 0.001f);
        assertTrue(HullPatternPanel.rowsHeight(cellHeight, 10) > gridHeight);
    }

    @Test
    void theGridAlwaysShowsAtLeastTwoRowsOfShips() {
        assertEquals(HullPatternPanel.rowsHeight(FLOOR_HEIGHT, 2), HullPatternPanel.shipGridHeight(50f), 0.001f);
        assertEquals(400f, HullPatternPanel.shipGridHeight(400f), 0.001f);
    }
}
