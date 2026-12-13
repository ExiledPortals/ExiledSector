package exiledsector.ui.decoration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InspectedShipTest {

    private static final float TOLERANCE = 0.001f;

    @Test
    void aScreenPointMapsBackToTheHullPointDrawnThere() {
        InspectedShip ship = new InspectedShip(400f, 300f, 1.5f, 120f);
        HullPoint hullPoint = new HullPoint(35f, -12f);

        HullPoint found = ship.pointAt(ship.pointScreenX(hullPoint), ship.pointScreenY(hullPoint));

        assertEquals(hullPoint.forward(), found.forward(), TOLERANCE);
        assertEquals(hullPoint.left(), found.left(), TOLERANCE);
    }

    @Test
    void aShipFacingUpHasItsBowAboveAndItsPortSideToTheLeft() {
        InspectedShip ship = new InspectedShip(400f, 300f, 2f, 90f);

        HullPoint found = ship.pointAt(380f, 360f);

        assertEquals(30f, found.forward(), TOLERANCE);
        assertEquals(10f, found.left(), TOLERANCE);
    }
}
