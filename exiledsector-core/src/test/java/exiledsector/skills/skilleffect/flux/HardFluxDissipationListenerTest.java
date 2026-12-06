package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HardFluxDissipationListenerTest {

    private static FluxTrackerAPI flux(float hardFlux, float maxFlux) {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(flux.getHardFlux()).thenReturn(hardFlux);
        when(flux.getMaxFlux()).thenReturn(maxFlux);
        return flux;
    }

    @Test
    void everyWholeStepOfHardFluxCounts() {
        float step = 1000f * HardFluxDissipationListener.HARD_FLUX_STEP_PERCENT / 100f;
        assertEquals(0, HardFluxDissipationListener.hardFluxSteps(flux(step - 1f, 1000f)));
        assertEquals(1, HardFluxDissipationListener.hardFluxSteps(flux(step, 1000f)));
        assertEquals(9, HardFluxDissipationListener.hardFluxSteps(flux(step * 10f - 1f, 1000f)));
        assertEquals(Math.round(100f / HardFluxDissipationListener.HARD_FLUX_STEP_PERCENT), HardFluxDissipationListener.hardFluxSteps(flux(1000f, 1000f)));
        assertEquals(0, HardFluxDissipationListener.hardFluxSteps(flux(100f, 0f)));
    }

    @Test
    void dissipationRisesWithHardFluxAndFallsBackWhenItDrains() {
        ShipAPI ship = TestShip.ship("molten").dynamic(HardFluxDissipationListener.PERCENT_PER_STEP_KEY, 1f).stat(MutableShipStatsAPI::getFluxDissipation, 100f).build();
        MutableStat dissipation = ship.getMutableStats().getFluxDissipation();
        HardFluxDissipationListener listener = new HardFluxDissipationListener(ship);

        FluxTrackerAPI halfHard = flux(500f, 1000f);
        when(ship.getFluxTracker()).thenReturn(halfHard);
        listener.advance(0.1f);
        assertEquals(100f + HardFluxDissipationListener.hardFluxSteps(halfHard), dissipation.getModifiedValue(), 0.001f);
        assertTrue(dissipation.getModifiedValue() > 100f);

        FluxTrackerAPI drained = flux(0f, 1000f);
        when(ship.getFluxTracker()).thenReturn(drained);
        listener.advance(0.1f);
        assertEquals(100f, dissipation.getModifiedValue(), 0.001f);
    }
}
