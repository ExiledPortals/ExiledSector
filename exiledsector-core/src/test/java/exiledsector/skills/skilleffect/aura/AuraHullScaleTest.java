package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AuraHullScaleTest {

    private static final float EPSILON = 1e-4f;

    private static ShipAPI ship(HullSize hullSize) {
        return TestShip.ship()
                .dynamic(Map.of(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY, 6f)).hullSize(hullSize).build();
    }

    @Test
    void strengthScalesByTheSourceShipsHullSize() {
        for (HullSize hullSize : List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP)) {
            assertEquals(6f * AuraHullScale.MULTS.of(hullSize),
                    new RateOfFireAuraListener(ship(hullSize)).hullScaledStrength(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY), EPSILON, hullSize.name());
        }
    }

    @Test
    void shipsWithoutAHullSizeKeepTheFrigateValue() {
        assertEquals(1f, AuraHullScale.mult(ship(null)), EPSILON);
        assertEquals(1f, AuraHullScale.mult(null), EPSILON);
    }

    @Test
    void tooltipValuesListFrigateDestroyerCruiserAndCapitalWithoutTrailingZeros() {
        List<Float> mults = List.of(AuraHullScale.MULTS.frigate(), AuraHullScale.MULTS.destroyer(), AuraHullScale.MULTS.cruiser(),
                AuraHullScale.MULTS.capital());
        for (float frigateValue : List.of(3f, 0.6f, 0.5f)) {
            String[] shown = AuraHullScale.values(frigateValue).split("/");
            assertEquals(mults.size(), shown.length);
            for (int index = 0; index < shown.length; index++) {
                assertEquals(frigateValue * mults.get(index), Float.parseFloat(shown[index]), EPSILON);
                assertFalse(shown[index].endsWith(".0"), shown[index]);
            }
        }
    }
}
