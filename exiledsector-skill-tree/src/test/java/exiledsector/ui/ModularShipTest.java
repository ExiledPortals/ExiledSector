package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ModularShipTest {

    @Test
    void aDockedShipIsAPartWithItsOwnTree() {
        FleetMemberAPI parent = mock(FleetMemberAPI.class);
        FleetMemberAPI docked = TestMember.member("docked-core").build();
        ModularShip ship = new ModularShip(parent, mock(ShipVariantAPI.class), List.of(), Map.of("WS0001", "docked-core"));

        assertTrue(ship.hasTree("WS0001"));
        assertTrue(ship.holdsDockedShip("WS0001"));
        assertFalse(ship.hasTree("WS0002"));
        assertEquals("WS0001", ship.slotOf(docked));
        assertNull(ship.slotOf(parent));
    }
}
