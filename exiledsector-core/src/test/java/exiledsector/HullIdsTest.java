package exiledsector;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HullIdsTest {

    @Test
    void aSkinListsItsOwnHullBeforeItsBaseHull() {
        assertEquals(List.of("onslaught_xiv", "onslaught"), HullIds.ownThenBase(hullSpec("onslaught_xiv", "onslaught")));
    }

    @Test
    void aBaseHullOrMissingIdsAreListedOnceOrNotAtAll() {
        assertEquals(List.of("onslaught"), HullIds.ownThenBase(hullSpec("onslaught", "onslaught")));
        assertEquals(List.of("onslaught"), HullIds.ownThenBase(hullSpec(null, "onslaught")));
        assertEquals(List.of(), HullIds.ownThenBase(hullSpec(null, null)));
        assertEquals(List.of(), HullIds.ownThenBase(null));
    }

    @Test
    void aHullMatchesItsOwnIdAndTheHullItDerivesFrom() {
        ShipHullSpecAPI skin = hullSpec("onslaught_xiv", "onslaught");

        assertTrue(HullIds.isOrDerivesFrom(skin, "onslaught_xiv"));
        assertTrue(HullIds.isOrDerivesFrom(skin, "onslaught"));
        assertFalse(HullIds.isOrDerivesFrom(skin, "legion"));
        assertFalse(HullIds.isOrDerivesFrom(null, "onslaught"));
    }

    @Test
    void anyOfSeveralIdsMatchesWithoutChokingOnAMissingBaseHull() {
        Set<String> wanted = Set.of("legion", "onslaught");

        assertTrue(HullIds.isOrDerivesFromAny(hullSpec("onslaught_xiv", "onslaught"), wanted));
        assertFalse(HullIds.isOrDerivesFromAny(hullSpec("dominator", null), wanted));
        assertFalse(HullIds.isOrDerivesFromAny(null, wanted));
    }

    private static ShipHullSpecAPI hullSpec(String hullId, String baseHullId) {
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullId()).thenReturn(hullId);
        when(hullSpec.getBaseHullId()).thenReturn(baseHullId);
        return hullSpec;
    }
}
