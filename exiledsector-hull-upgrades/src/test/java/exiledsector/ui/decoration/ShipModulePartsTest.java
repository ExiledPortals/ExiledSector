package exiledsector.ui.decoration;

import exiledsector.items.hull.ShipSection;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipModulePartsTest {

    private static final float TOLERANCE = 0.001f;
    private static final HullModule TURNED_MODULE = HullModule.attached("graphics/ships/module.png", 40f, 100f, 20f, 50f, 50f, 20f, 90f, 0f, 0f,
            2f, false, HullEngines.NONE);

    @Test
    void sectionAnchorsOfAModuleSitWhereTheModuleIsOnItsParent() {
        ShipAnchors moduleAnchors = ShipAnchors.of(null, FleetHullVisuals.NONE, 40f, 100f);

        HullPoint bridge = moduleAnchors.forSection(ShipSection.BRIDGE);
        HullPoint placedBridge = moduleAnchors.placedOn(TURNED_MODULE).forSection(ShipSection.BRIDGE);

        assertEquals(50f - bridge.left(), placedBridge.forward(), TOLERANCE);
        assertEquals(20f + bridge.forward(), placedBridge.left(), TOLERANCE);
    }

    @Test
    void aPointOnTheParentIsTurnedBackIntoTheModulesOwnFrame() {
        HullPoint inModule = ShipModuleParts.inModuleFrame(TURNED_MODULE, new HullPoint(50f, 30f));

        assertEquals(10f, inModule.forward(), TOLERANCE);
        assertEquals(0f, inModule.left(), TOLERANCE);
    }

    @Test
    void withoutAnOutlineThePartCoversItsWholeSprite() {
        assertTrue(ShipModuleParts.covers(List.of(), 40f, 100f, 20f, 30f, new HullPoint(69f, 19f)));
        assertTrue(ShipModuleParts.covers(List.of(), 40f, 100f, 20f, 30f, new HullPoint(-29f, -19f)));
        assertFalse(ShipModuleParts.covers(List.of(), 40f, 100f, 20f, 30f, new HullPoint(71f, 0f)));
        assertFalse(ShipModuleParts.covers(List.of(), 40f, 100f, 20f, 30f, new HullPoint(0f, 21f)));
        assertTrue(ShipModuleParts.covers(List.of(), 40f, 100f, Float.NaN, Float.NaN, new HullPoint(49f, 19f)));
    }

    @Test
    void withAnOutlineOnlyPointsInsideItCount() {
        List<HullPoint> outline = List.of(new HullPoint(30f, 0f), new HullPoint(-20f, 15f), new HullPoint(-20f, -15f));

        assertTrue(ShipModuleParts.covers(outline, 40f, 100f, 20f, 50f, new HullPoint(0f, 0f)));
        assertFalse(ShipModuleParts.covers(outline, 40f, 100f, 20f, 50f, new HullPoint(25f, 10f)));
    }
}
