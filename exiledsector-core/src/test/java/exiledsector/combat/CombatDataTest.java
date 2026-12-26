package exiledsector.combat;

import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CombatDataTest {

    @Test
    void aShipKeepsWhatWasCreatedForItsKey() {
        ShipAPI ship = TestShip.create();

        StringBuilder created = CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new);

        assertSame(created, CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new));
    }

    @Test
    void aValueOfAnotherTypeIsReplaced() {
        ShipAPI ship = TestShip.create();
        ship.setCustomData("key", "not a builder");

        StringBuilder created = CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new);

        assertSame(created, ship.getCustomData().get("key"));
    }

    @Test
    void aShipWithoutCustomDataStillGetsAValue() {
        ShipAPI ship = TestShip.create();
        when(ship.getCustomData()).thenReturn(null);

        StringBuilder first = CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new);

        assertNotSame(first, CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new));
    }

    @Test
    void strikecraftOfOneWingShareWhatWasCreatedForTheirWing() {
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(wing.getCustomData()).thenReturn(new HashMap<>());

        StringBuilder created = CombatData.getOrCreate(wing, "key", StringBuilder.class, StringBuilder::new);

        assertSame(created, CombatData.getOrCreate(wing, "key", StringBuilder.class, StringBuilder::new));
    }

    @Test
    void aStrikecraftWithoutAWingGetsItsOwnValue() {
        FighterWingAPI noWing = null;

        StringBuilder first = CombatData.getOrCreate(noWing, "key", StringBuilder.class, StringBuilder::new);

        assertNotSame(first, CombatData.getOrCreate(noWing, "key", StringBuilder.class, StringBuilder::new));
    }
}
