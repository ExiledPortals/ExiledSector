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
        ShipPartsLayout layout = expanded(CORE, SIDE, REAR);

        assertEquals(0, layout.indexOfSlot(null));
        assertEquals(ShipPartsLayout.EXPLODE_GAP, leftEdge(layout, 1, SIDE) - CORE.spriteWidth() / 2f, TOLERANCE);
        assertEquals(0f, explodeY(layout, 1), TOLERANCE);
        assertEquals(0f, explodeX(layout, 2), TOLERANCE);
        assertEquals(ShipPartsLayout.EXPLODE_GAP, -CORE.spriteHeight() / 2f - topEdge(layout, 2, REAR), TOLERANCE);
    }

    @Test
    void aModuleCentredOnThePivotSlidesOutTheWayItsSlotFaces() {
        ShipPartsLayout layout = expanded(CORE, CROSSWAYS);
        float turnedRightEdge = relativeX(layout, 1) + CROSSWAYS.spriteHeight() / 2f;

        assertTrue(explodeX(layout, 1) < 0f);
        assertEquals(ShipPartsLayout.EXPLODE_GAP, -CORE.spriteWidth() / 2f - turnedRightEdge, TOLERANCE);
        assertEquals(0f, explodeY(layout, 1), TOLERANCE);
    }

    @Test
    void theCoreKeepsItsPlaceAndItsSlotLooksUpToIt() {
        ShipPartsLayout layout = expanded(SIDE, CORE, REAR);

        assertEquals(0f, explodeX(layout, 2), TOLERANCE);
        assertEquals(ShipPartsLayout.EXPLODE_GAP, -CORE.spriteHeight() / 2f - topEdge(layout, 2, REAR), TOLERANCE);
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
        float gapLeft = 480f;
        float gapRight = 900f;
        ShipPartsLayout.Boxes shifted = ShipPartsLayout.boxes(new ScreenRect(0f, 0f, 1000f, 900f), gapLeft, gapRight);
        ShipPartsLayout.Boxes none = ShipPartsLayout.boxes(new ScreenRect(0f, 0f, 1000f, 900f), 880f, 900f);

        assertEquals((gapLeft + gapRight) / 2f, shifted.collapsed().centreX(), TOLERANCE);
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
        assertEquals(layout.partTop(0), layout.bounds().top(), TOLERANCE);
        assertEquals(layout.partTop(2) - REAR.spriteHeight() * layout.scale(), layout.bounds().bottom(), TOLERANCE);
        assertTrue(relativeX(layout, 1) > SIDE.offsetX());
        assertTrue(relativeY(layout, 2) < REAR.offsetY());
        assertEquals(layout.pivotScreenY(1) + SIDE.spriteHeight() / 2f * layout.scale(), layout.partTop(1), TOLERANCE);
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

    private static ShipPartsLayout expanded(ShipPart... parts) {
        ShipPartsLayout layout = new ShipPartsLayout(List.of(parts));
        layout.place(ShipPartsLayout.boxes(CANVAS, 300f, 1300f), 1f);
        return layout;
    }

    private static float relativeX(ShipPartsLayout layout, int part) {
        return (layout.pivotScreenX(part) - layout.pivotScreenX(layout.indexOfSlot(null))) / layout.scale();
    }

    private static float relativeY(ShipPartsLayout layout, int part) {
        return (layout.pivotScreenY(part) - layout.pivotScreenY(layout.indexOfSlot(null))) / layout.scale();
    }

    private static float leftEdge(ShipPartsLayout layout, int part, ShipPart unturned) {
        return relativeX(layout, part) - unturned.spriteWidth() / 2f;
    }

    private static float topEdge(ShipPartsLayout layout, int part, ShipPart unturned) {
        return relativeY(layout, part) + unturned.spriteHeight() / 2f;
    }

    private static float explodeX(ShipPartsLayout layout, int part) {
        return relativeX(layout, part) - layout.parts().get(part).offsetX();
    }

    private static float explodeY(ShipPartsLayout layout, int part) {
        return relativeY(layout, part) - layout.parts().get(part).offsetY();
    }
}
