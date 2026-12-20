package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class FieldRepairNanitesListenerTest {

    private static final float CR_AFTER_ONE_STEP = 0.7f - FieldRepairNanitesListener.CR_LOST_PERCENT / 100f;

    private static float secondsPerStep(float hullPerCrBonus) {
        return FieldRepairNanitesListener.hullPercentPerCrLost(hullPerCrBonus);
    }

    private static ShipAPI ship(float maxHitpoints, float hullPerCrBonus) {
        ShipAPI ship = TestShip.ship("nanites")
                .dynamic(Map.of(FieldRepairNanitesListener.REGEN_PERCENT_KEY, 1f,
                        FieldRepairNanitesListener.HULL_PER_CR_BONUS_KEY, hullPerCrBonus))
                .build();
        when(ship.getMaxHitpoints()).thenReturn(maxHitpoints);
        when(ship.getCurrentCR()).thenReturn(0.7f);
        return ship;
    }

    @Test
    void theStepGrowsByTheBonus() {
        float baseStep = FieldRepairNanitesListener.BASE_HULL_PERCENT_PER_CR_LOST;
        assertEquals(baseStep, FieldRepairNanitesListener.hullPercentPerCrLost(0f), 1e-5f);
        assertEquals(baseStep + 2f, FieldRepairNanitesListener.hullPercentPerCrLost(2f), 1e-5f);
    }

    @Test
    void repairsAPercentOfMaximumHullEachSecond() {
        ShipAPI ship = ship(1000f, 0f);
        when(ship.getHitpoints()).thenReturn(500f);

        new FieldRepairNanitesListener(ship).advance(1f);

        verify(ship).setHitpoints(510f);
    }

    @Test
    void repairsAtMostOneHundredHullPointsEachSecond() {
        ShipAPI ship = ship(50000f, 0f);
        when(ship.getHitpoints()).thenReturn(1000f);

        new FieldRepairNanitesListener(ship).advance(1f);

        verify(ship).setHitpoints(1000f + FieldRepairNanitesListener.MAX_HULL_PER_SECOND);
    }

    @Test
    void losesOnePercentCombatReadinessForEveryStepOfHullRepaired() {
        ShipAPI ship = ship(1000f, 0f);
        when(ship.getHitpoints()).thenReturn(500f);
        FieldRepairNanitesListener listener = new FieldRepairNanitesListener(ship);

        listener.advance(secondsPerStep(0f) - 1f);
        verify(ship, never()).setCurrentCR(anyFloat());

        listener.advance(1f);
        verify(ship).setCurrentCR(eq(CR_AFTER_ONE_STEP, 1e-5f));
    }

    @Test
    void theBonusStretchesTheStep() {
        ShipAPI ship = ship(1000f, 2f);
        when(ship.getHitpoints()).thenReturn(500f);
        FieldRepairNanitesListener listener = new FieldRepairNanitesListener(ship);

        listener.advance(secondsPerStep(2f) - 1f);
        verify(ship, never()).setCurrentCR(anyFloat());

        listener.advance(1f);
        verify(ship).setCurrentCR(eq(CR_AFTER_ONE_STEP, 1e-5f));
    }

    @Test
    void stopsAtOrBelowTheCombatReadinessFloor() {
        ShipAPI ship = ship(1000f, 0f);
        when(ship.getHitpoints()).thenReturn(500f);
        when(ship.getCurrentCR()).thenReturn(FieldRepairNanitesListener.MIN_CR_PERCENT / 100f);

        new FieldRepairNanitesListener(ship).advance(1f);

        verify(ship, never()).setHitpoints(anyFloat());
    }

    @Test
    void anUndamagedHullCostsNothing() {
        ShipAPI ship = ship(1000f, 0f);
        when(ship.getHitpoints()).thenReturn(1000f);

        new FieldRepairNanitesListener(ship).advance(1f);

        verify(ship, never()).setCurrentCR(anyFloat());
    }
}
