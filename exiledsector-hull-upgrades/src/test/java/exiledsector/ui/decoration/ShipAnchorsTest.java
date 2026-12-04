package exiledsector.ui.decoration;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShipAnchorsTest {

    private static final List<HullPoint> LASHER = outline(-10, 32, 16, 33, 16, 20, 30, 21, 30, 10, 48, 15, 61, 0, 48, -12, 30, -9, 30, -20,
            16, -20, 15, -32, -14, -29, -11, -20, -23, -21, -32, 1, -22, 21, -9, 22);
    private static final List<HullPoint> NARROW_HULL = outline(60, 0, 20, 8, -40, 8, -40, -8, 20, -8);
    private static final List<HullPoint> PARAGON = outline(169, 37, 129, 66, 84, 95, 57, 118, 43, 117, 9, 134, -34, 134,
            -64, 117, -99, 127, -120, 140, -142, 157, -172, 146, -178, 116, -181, 88, -181, 57, -173, 38, -143, 32, -167, 3, -57, -23,
            -24, 2, -59, 26, -1, 73, 80, -1, -1, -72, -57, -23, -167, 3, -146, -31, -176, -41, -180, -55, -185, -75, -177, -112, -173,
            -144, -140, -156, -121, -139, -100, -125, -62, -115, -32, -134, 8, -134, 44, -116, 56, -118, 80, -98, 126, -66, 169, -35);

    private static List<HullPoint> outline(float... coordinates) {
        List<HullPoint> points = new ArrayList<>();
        for (int i = 0; i < coordinates.length; i += 2) {
            points.add(new HullPoint(coordinates[i], coordinates[i + 1]));
        }
        return points;
    }

    @Test
    void pointsInsideAndOutsideTheHullOutlineAreToldApart() {
        assertTrue(ShipAnchors.contains(LASHER, ShipAnchors.CENTRE));
        assertTrue(ShipAnchors.contains(LASHER, new HullPoint(50f, 0f)));
        assertFalse(ShipAnchors.contains(LASHER, new HullPoint(70f, 0f)));
        assertFalse(ShipAnchors.contains(LASHER, new HullPoint(40f, 30f)));
    }

    @Test
    void theArmourRayStopsWhereItLeavesTheHull() {
        HullPoint edge = ShipAnchors.rayExit(NARROW_HULL, 0f, 1f);

        assertEquals(0f, edge.forward(), 1e-4f);
        assertEquals(8f, edge.left(), 1e-4f);
        assertNull(ShipAnchors.rayExit(List.of(new HullPoint(10f, 10f), new HullPoint(20f, 10f),
                new HullPoint(20f, 20f)), 0f, -1f));
    }

    @Test
    void anAnchorOutsideTheHullIsPulledInTowardTheCentre() {
        HullPoint wide = new HullPoint(0f, 30f);
        HullPoint pulled = ShipAnchors.pullInside(NARROW_HULL, wide);

        assertTrue(ShipAnchors.contains(NARROW_HULL, pulled));
        assertTrue(pulled.left() > 0f && pulled.left() < 8f);
        HullPoint inside = new HullPoint(10f, 2f);
        assertEquals(inside, ShipAnchors.pullInside(NARROW_HULL, inside));
    }

    @Test
    void theArmourAnchorSitsOnTheHullEvenWhenTheOutlineLoopsAroundTheCentre() {
        HullPoint offHull = new HullPoint(57f, 139f);
        HullPoint armour = ShipAnchors.armorAnchor(PARAGON, offHull);

        assertFalse(ShipAnchors.contains(PARAGON, ShipAnchors.CENTRE));
        assertFalse(ShipAnchors.contains(PARAGON, offHull));
        assertTrue(ShipAnchors.contains(PARAGON, armour));
        assertTrue(armour.left() > 73f);
    }

    @Test
    void aShieldCentredOnTheHullAnchorsAtTheCentre() {
        assertEquals(ShipAnchors.CENTRE, ShipAnchors.shieldAnchor(hullWithShield(ShieldType.FRONT, 0f, 0f), 100f, 40f));
        assertEquals(new HullPoint(32f, 0f), ShipAnchors.shieldAnchor(hullWithShield(ShieldType.OMNI, 32f, 0f), 100f, 40f));
    }

    @Test
    void aHullWithoutAShieldKeepsTheFallbackAnchor() {
        HullPoint fallback = new HullPoint(100f * 0.15f, -40f * 0.2f);

        assertEquals(fallback, ShipAnchors.shieldAnchor(hullWithShield(ShieldType.PHASE, 0f, 0f), 100f, 40f));
        assertEquals(fallback, ShipAnchors.shieldAnchor(hullWithShield(ShieldType.NONE, 0f, 0f), 100f, 40f));
    }

    private static ShipHullSpecAPI hullWithShield(ShieldType shieldType, float centreForward, float centreLeft) {
        ShipHullSpecAPI.ShieldSpecAPI shieldSpec = mock(ShipHullSpecAPI.ShieldSpecAPI.class);
        when(shieldSpec.getCenterX()).thenReturn(centreForward);
        when(shieldSpec.getCenterY()).thenReturn(centreLeft);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getShieldSpec()).thenReturn(shieldSpec);
        when(hullSpec.getShieldType()).thenReturn(shieldType);
        return hullSpec;
    }
}
