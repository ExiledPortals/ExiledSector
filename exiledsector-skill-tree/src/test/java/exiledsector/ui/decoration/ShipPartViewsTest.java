package exiledsector.ui.decoration;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.persistence.ShipRecords;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipPartViewsTest {

    @Test
    void theDisplayCopyDropsModulesTheShipRecordAndTheTreeHullModWithoutTouchingTheShip() {
        ShipVariantAPI ship = TestVariant.variant().module("MS0001", TestVariant.create())
                .tags(ShipRecords.SHIP_TAG_PREFIX + "ship-1", "other_tag").permaMods(SkillTreeHullMod.ID).build();

        ShipVariantAPI copy = ShipPartViews.displayCopy(ship);

        assertNotSame(ship, copy);
        assertNull(copy.getModuleVariant("MS0001"));
        assertTrue(copy.getStationModules().isEmpty());
        assertEquals(Set.of("other_tag"), copy.getTags());
        assertFalse(copy.getPermaMods().contains(SkillTreeHullMod.ID));
        assertTrue(ship.getPermaMods().contains(SkillTreeHullMod.ID));
        assertEquals(Set.of("MS0001"), ship.getStationModules().keySet());
    }
}
