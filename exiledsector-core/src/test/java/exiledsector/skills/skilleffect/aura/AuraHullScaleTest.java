package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

class AuraHullScaleTest {

    private static final float EPSILON = 1e-4f;

    private static ShipAPI ship(HullSize hullSize) {
        return CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS))
                .dynamic(Map.of(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY, 6f)).hullSize(hullSize).build();
    }

    @Test
    void strengthScalesOneTwoThreeFourByTheSourceShipsHullSize() {
        assertEquals(6f, new RateOfFireAuraListener(ship(HullSize.FRIGATE)).hullScaledStrength(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY), EPSILON);
        assertEquals(12f, new RateOfFireAuraListener(ship(HullSize.DESTROYER)).hullScaledStrength(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY), EPSILON);
        assertEquals(18f, new RateOfFireAuraListener(ship(HullSize.CRUISER)).hullScaledStrength(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY), EPSILON);
        assertEquals(24f, new RateOfFireAuraListener(ship(HullSize.CAPITAL_SHIP)).hullScaledStrength(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY), EPSILON);
    }

    @Test
    void shipsWithoutAHullSizeKeepTheFrigateValue() {
        assertEquals(1f, AuraHullScale.mult(ship(null)), EPSILON);
        assertEquals(1f, AuraHullScale.mult(null), EPSILON);
    }

    @Test
    void tooltipValuesListFrigateDestroyerCruiserAndCapital() {
        assertEquals("3/6/9/12", AuraHullScale.values(3f));
        assertEquals("0.6/1.2/1.8/2.4", AuraHullScale.values(0.6f));
        assertEquals("0.5/1/1.5/2", AuraHullScale.values(0.5f));
    }
}
