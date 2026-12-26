package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShipHullSizesTest {

    @Test
    void shipSizesRankFromFrigateUpAndEverythingElseRanksBelowThem() {
        assertEquals(0, ShipHullSizes.rank(HullSize.FRIGATE));
        assertEquals(3, ShipHullSizes.rank(HullSize.CAPITAL_SHIP));
        assertEquals(-1, ShipHullSizes.rank(HullSize.FIGHTER));
        assertEquals(-1, ShipHullSizes.rank(null));
    }
}
