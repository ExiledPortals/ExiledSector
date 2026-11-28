package exiledsector.persistence;

import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CombatDataTest {

    private static ShipAPI shipWithCustomData(Map<String, Object> customData) {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getCustomData()).thenReturn(customData);
        doAnswer(call -> customData.put(call.getArgument(0), call.getArgument(1))).when(ship).setCustomData(anyString(), any());
        return ship;
    }

    @Test
    void aShipKeepsWhatWasCreatedForItsKey() {
        ShipAPI ship = shipWithCustomData(new HashMap<>());

        StringBuilder created = CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new);

        assertSame(created, CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new));
    }

    @Test
    void aValueOfAnotherTypeIsReplaced() {
        Map<String, Object> customData = new HashMap<>();
        customData.put("key", "not a builder");
        ShipAPI ship = shipWithCustomData(customData);

        StringBuilder created = CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new);

        assertSame(created, customData.get("key"));
    }

    @Test
    void aShipWithoutCustomDataStillGetsAValue() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getCustomData()).thenReturn(null);

        StringBuilder first = CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new);

        assertNotSame(first, CombatData.getOrCreate(ship, "key", StringBuilder.class, StringBuilder::new));
    }
}
