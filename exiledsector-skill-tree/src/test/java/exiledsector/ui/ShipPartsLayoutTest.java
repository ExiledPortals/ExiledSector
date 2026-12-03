package exiledsector.ui;

import exiledsector.ui.decoration.ShipPart;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipPartsLayoutTest {

    private static final float TOLERANCE = 1e-3f;
    private static final ShipPart CORE = ShipPart.core("core.png", 100f, 200f, Float.NaN, Float.NaN);
    private static final ShipPart SIDE = ShipPart.module("WS0001", "side.png", 40f, 120f, Float.NaN, Float.NaN, 0f, -80f, 0f);
    private static final ShipPart REAR = ShipPart.module("WS0002", "rear.png", 60f, 60f, Float.NaN, Float.NaN, -80f, 0f, 0f);
    private static final ShipPart CROSSWAYS = ShipPart.module("WS0003", "crossways.png", 20f, 100f, Float.NaN, Float.NaN, 0f, 0f, 90f);
    private static final ScreenRect CANVAS = new ScreenRect(0f, 0f, 1600f, 900f);

    @Test
    void eachModuleSlidesOutAlongItsAttachmentOffsetUntilItClearsThePartsAlreadyPlaced() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, SIDE, REAR));

        assertEquals(0, layout.coreIndex());
        assertEquals(14f, layout.explodeX(1), TOLERANCE);
        assertEquals(0f, layout.explodeY(1), TOLERANCE);
        assertEquals(0f, layout.explodeX(2), TOLERANCE);
        assertEquals(-74f, layout.explodeY(2), TOLERANCE);
    }

    @Test
    void aModuleCentredOnThePivotSlidesOutTheWayItsSlotFaces() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, CROSSWAYS));

        assertEquals(-124f, layout.explodeX(1), TOLERANCE);
        assertEquals(0f, layout.explodeY(1), TOLERANCE);
    }

    @Test
    void theCoreKeepsItsPlaceAndItsSlotLooksUpToIt() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(SIDE, CORE, REAR));

        assertEquals(1, layout.coreIndex());
        assertEquals(0f, layout.explodeX(1));
        assertEquals(0f, layout.explodeY(1));
        assertEquals(1, layout.indexOfSlot(null));
        assertEquals(2, layout.indexOfSlot("WS0002"));
        assertEquals(ShipPartsLayout.NO_PART, layout.indexOfSlot("WS9999"));
    }

    @Test
    void theDisplaySitsInTheBottomCentreWhenTheGapBetweenTheCornersAllowsIt() {
        ShipPartsLayout.Boxes boxes = ShipPartsLayout.boxes(CANVAS, 300f, 1300f);

        assertEquals(new ScreenRect(700f, ChromeMetrics.EDGE_MARGIN, ShipPartsLayout.COLLAPSED_MAX_WIDTH, ShipPartsLayout.COLLAPSED_MAX_HEIGHT),
                boxes.collapsed());
        assertEquals(800f, boxes.expanded().centreX(), TOLERANCE);
        assertEquals(ShipPartsLayout.EXPANDED_MAX_WIDTH, boxes.expanded().width(), TOLERANCE);
        assertEquals(900f * ShipPartsLayout.EXPANDED_HEIGHT_SHARE, boxes.expanded().height(), TOLERANCE);
    }

    @Test
    void onANarrowScreenTheDisplayStaysCentredButShrinksToKeepClearOfTheCorners() {
        ShipPartsLayout.Boxes boxes = ShipPartsLayout.boxes(new ScreenRect(0f, 0f, 1000f, 900f), 450f, 900f);

        assertEquals(500f, boxes.collapsed().centreX(), TOLERANCE);
        assertEquals(100f, boxes.collapsed().width(), TOLERANCE);
        assertEquals(100f, boxes.expanded().width(), TOLERANCE);
    }

    @Test
    void whenTheCentreIsCrowdedTheDisplayMovesIntoTheFreeGapOrHidesWhenThereIsNone() {
        ShipPartsLayout.Boxes shifted = ShipPartsLayout.boxes(new ScreenRect(0f, 0f, 1000f, 900f), 480f, 900f);
        ShipPartsLayout.Boxes none = ShipPartsLayout.boxes(new ScreenRect(0f, 0f, 1000f, 900f), 880f, 900f);

        assertEquals(690f, shifted.collapsed().centreX(), TOLERANCE);
        assertEquals(ShipPartsLayout.COLLAPSED_MAX_WIDTH, shifted.collapsed().width(), TOLERANCE);
        assertSame(ShipPartsLayout.Boxes.NONE, none);
    }

    @Test
    void theCollapsedShipFitsItsBoxStandingOnTheBottomEdge() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, SIDE, REAR));
        ShipPartsLayout.Boxes boxes = ShipPartsLayout.boxes(CANVAS, 300f, 1300f);

        layout.place(boxes, 0f);

        float scale = ShipPartsLayout.COLLAPSED_MAX_HEIGHT / 210f;
        assertEquals(scale, layout.scale(), TOLERANCE);
        assertEquals(ChromeMetrics.EDGE_MARGIN, layout.bounds().bottom(), TOLERANCE);
        assertEquals(800f, layout.bounds().centreX(), TOLERANCE);
        assertEquals(150f * scale, layout.bounds().width(), TOLERANCE);
        assertEquals(layout.pivotScreenX(0) + 80f * scale, layout.pivotScreenX(1), TOLERANCE);
        assertEquals(layout.pivotScreenY(0) - 80f * scale, layout.pivotScreenY(2), TOLERANCE);
    }

    @Test
    void theExpandedShipGrowsUpwardsFromTheSameBottomEdgeWithItsModulesApart() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, SIDE, REAR));
        ShipPartsLayout.Boxes boxes = ShipPartsLayout.boxes(CANVAS, 300f, 1300f);

        layout.place(boxes, 1f);

        assertEquals(ShipPartsLayout.EXPANDED_MAX_SCALE, layout.scale(), TOLERANCE);
        assertEquals(ChromeMetrics.EDGE_MARGIN, layout.bounds().bottom(), TOLERANCE);
        assertEquals(284f * ShipPartsLayout.EXPANDED_MAX_SCALE, layout.bounds().height(), TOLERANCE);
        assertEquals(layout.pivotScreenX(0) + 94f * layout.scale(), layout.pivotScreenX(1), TOLERANCE);
        assertEquals(layout.pivotScreenY(0) - 154f * layout.scale(), layout.pivotScreenY(2), TOLERANCE);
        assertEquals(layout.pivotScreenY(1) + 60f * layout.scale(), layout.partTop(1), TOLERANCE);
        assertEquals(layout.pivotScreenX(1), layout.partCentreX(1), TOLERANCE);
    }

    @Test
    void thePointerPicksThePartWhoseSpriteItIsOverAndNothingInTheGaps() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, SIDE, REAR));
        layout.place(ShipPartsLayout.boxes(CANVAS, 300f, 1300f), 1f);
        float scale = layout.scale();

        assertEquals(0, layout.partAt(layout.pivotScreenX(0), layout.pivotScreenY(0)));
        assertEquals(1, layout.partAt(layout.pivotScreenX(1), layout.pivotScreenY(1)));
        assertEquals(2, layout.partAt(layout.pivotScreenX(2), layout.pivotScreenY(2) - 25f * scale));
        float coreRight = layout.pivotScreenX(0) + 50f * scale;
        float sideLeft = layout.pivotScreenX(1) - 20f * scale;
        assertTrue(sideLeft > coreRight);
        assertEquals(ShipPartsLayout.NO_PART, layout.partAt((coreRight + sideLeft) / 2f, layout.pivotScreenY(0)));
    }

    @Test
    void aTurnedModuleIsHitAlongItsTurnedLength() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, CROSSWAYS));
        layout.place(ShipPartsLayout.boxes(CANVAS, 300f, 1300f), 1f);
        float scale = layout.scale();
        float moduleX = layout.pivotScreenX(1);
        float moduleY = layout.pivotScreenY(1);

        assertEquals(1, layout.partAt(moduleX + 40f * scale, moduleY));
        assertEquals(ShipPartsLayout.NO_PART, layout.partAt(moduleX, moduleY + 40f * scale));
    }

    @Test
    void nothingIsPlacedWithoutRoomForTheDisplay() {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(CORE, SIDE));

        layout.place(ShipPartsLayout.Boxes.NONE, 0f);

        assertEquals(0f, layout.scale());
        assertTrue(layout.bounds().isEmpty());
        assertEquals(ShipPartsLayout.NO_PART, layout.partAt(800f, 50f));
    }
}
