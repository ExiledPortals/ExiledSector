package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MaxCrewStepsTest {

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = HullSize.class, names = {"FRIGATE", "DESTROYER", "CRUISER", "CAPITAL_SHIP"})
    void everyFullStepOfMaximumCrewCountsForTheHullSize(HullSize hullSize) {
        float crewPerStep = MaxCrewSteps.CREW_PER_STEP.of(hullSize);

        assertEquals(0, MaxCrewSteps.steps(crewPerStep - 1f, hullSize));
        assertEquals(10, MaxCrewSteps.steps(crewPerStep * 10f, hullSize));
        assertEquals(9, MaxCrewSteps.steps(crewPerStep * 10f - 0.1f, hullSize));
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
