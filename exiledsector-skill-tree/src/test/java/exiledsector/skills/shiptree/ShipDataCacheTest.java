package exiledsector.skills.shiptree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipDataCacheTest {

    @Test
    void anEmptyCacheIsNeverCurrent() {
        ShipDataCache<String> cache = new ShipDataCache<>();

        assertFalse(cache.isCurrent(new ShipSkillData()));
        assertNull(cache.value());
    }

    @Test
    void aStoredValueStaysCurrentUntilTheShipDataChanges() {
        ShipDataCache<String> cache = new ShipDataCache<>();
        ShipSkillData shipData = new ShipSkillData();

        assertEquals("built", cache.store(shipData, "built"));
        assertTrue(cache.isCurrent(shipData));
        assertEquals("built", cache.value());

        shipData.markChanged();

        assertFalse(cache.isCurrent(shipData));
    }

    @Test
    void anotherShipsDataIsNotCurrentEvenAtTheSameRevision() {
        ShipDataCache<String> cache = new ShipDataCache<>();
        cache.store(new ShipSkillData(), "built");

        assertFalse(cache.isCurrent(new ShipSkillData()));
    }

    @Test
    void theExtraKeyMustBeTheSameObject() {
        ShipDataCache<String> cache = new ShipDataCache<>();
        ShipSkillData shipData = new ShipSkillData();
        Object topology = new Object();
        cache.store(shipData, topology, "built");

        assertTrue(cache.isCurrent(shipData, topology));
        assertFalse(cache.isCurrent(shipData, new Object()));
        assertFalse(cache.isCurrent(shipData));
    }

    @Test
    void clearingForgetsTheStoredValue() {
        ShipDataCache<String> cache = new ShipDataCache<>();
        ShipSkillData shipData = new ShipSkillData();
        cache.store(shipData, "built");

        cache.clear();

        assertFalse(cache.isCurrent(shipData));
        assertNull(cache.value());
    }
}
