package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MaxCrewStepsTest {

    @Test
    void everyFullStepOfMaximumCrewCountsForTheHullSize() {
        assertEquals(0, MaxCrewSteps.steps(2f, HullSize.FRIGATE));
        assertEquals(10, MaxCrewSteps.steps(30f, HullSize.FRIGATE));
        assertEquals(10, MaxCrewSteps.steps(80f, HullSize.DESTROYER));
        assertEquals(9, MaxCrewSteps.steps(199.9f, HullSize.CRUISER));
        assertEquals(10, MaxCrewSteps.steps(550f, HullSize.CAPITAL_SHIP));
    }

    @Test
    void stepsStopAtTheMaximum() {
        assertEquals(MaxCrewSteps.MAX_STEPS, MaxCrewSteps.steps(6000f, HullSize.CAPITAL_SHIP));
    }

    @Test
    void shipsWithoutCrewOrAShipSizeGetNothing() {
        assertEquals(0, MaxCrewSteps.steps(0f, HullSize.CRUISER));
        assertEquals(0, MaxCrewSteps.steps(100f, HullSize.FIGHTER));
        assertEquals(0, MaxCrewSteps.steps(100f, null));
    }
}
