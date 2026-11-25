package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FluxShuntCouplingListenerTest {

    private static ShipAPI ship(float currentFlux, float hardFlux, float softPercent, float hardPercent) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.isAlive()).thenReturn(true);
        when(ship.isHulk()).thenReturn(false);
        when(ship.getMutableStats().getDynamic().getValue(FluxShuntCouplingListener.SOFT_FLUX_VENTED_PERCENT_KEY, 0f)).thenReturn(softPercent);
        when(ship.getMutableStats().getDynamic().getValue(FluxShuntCouplingListener.HARD_FLUX_VENTED_PERCENT_KEY, 0f)).thenReturn(hardPercent);
        FluxTrackerAPI flux = ship.getFluxTracker();
        when(flux.getCurrFlux()).thenReturn(currentFlux);
        when(flux.getHardFlux()).thenReturn(hardFlux);
        return ship;
    }

    private static FluxShuntCouplingListener activated(ShipAPI ship) {
        FluxShuntCouplingListener listener = new FluxShuntCouplingListener(ship);
        when(ship.getSystem().isActive()).thenReturn(true);
        listener.advance(0f);
        return listener;
    }

    @Test
    void sharesAreTakenOfTheFluxAtActivation() {
        assertEquals(100f, FluxShuntCouplingListener.share(400f, 25f), 1e-4f);
        assertEquals(0f, FluxShuntCouplingListener.share(400f, 0f), 1e-4f);
        assertEquals(0f, FluxShuntCouplingListener.share(0f, 25f), 1e-4f);
    }

    @Test
    void softFluxDrainsEvenlyAcrossTheVent() {
        ShipAPI ship = ship(1000f, 600f, 25f, 0f);
        FluxShuntCouplingListener listener = activated(ship);
        assertEquals(FluxShuntCouplingListener.VENT_SECONDS, listener.ventRemaining(), 1e-4f);

        listener.advance(1f);

        verify(ship.getFluxTracker()).setCurrFlux(1000f - 100f / FluxShuntCouplingListener.VENT_SECONDS);
        verify(ship.getFluxTracker(), never()).setHardFlux(anyFloat());
    }

    @Test
    void hardFluxDrainsFromBothTotals() {
        ShipAPI ship = ship(1000f, 600f, 0f, 25f);
        FluxShuntCouplingListener listener = activated(ship);

        listener.advance(1f);

        float perSecond = 150f / FluxShuntCouplingListener.VENT_SECONDS;
        verify(ship.getFluxTracker()).setHardFlux(600f - perSecond);
        verify(ship.getFluxTracker()).setCurrFlux(1000f - perSecond);
    }

    @Test
    void ventStopsAfterItsDurationThenWaitsOutTheCooldown() {
        ShipAPI ship = ship(1000f, 600f, 25f, 0f);
        FluxShuntCouplingListener listener = activated(ship);
        listener.advance(FluxShuntCouplingListener.VENT_SECONDS);
        assertEquals(0f, listener.ventRemaining(), 1e-4f);
        clearInvocations(ship.getFluxTracker());

        listener.advance(1f);
        verify(ship.getFluxTracker(), never()).setCurrFlux(anyFloat());

        when(ship.getSystem().isActive()).thenReturn(false);
        listener.advance(1f);
        when(ship.getSystem().isActive()).thenReturn(true);
        listener.advance(0f);
        assertEquals(0f, listener.ventRemaining(), 1e-4f);

        when(ship.getSystem().isActive()).thenReturn(false);
        listener.advance(FluxShuntCouplingListener.COOLDOWN_SECONDS);
        when(ship.getSystem().isActive()).thenReturn(true);
        listener.advance(0f);
        assertEquals(FluxShuntCouplingListener.VENT_SECONDS, listener.ventRemaining(), 1e-4f);
    }

    @Test
    void holdingTheSystemActiveDoesNotRetrigger() {
        ShipAPI ship = ship(1000f, 0f, 25f, 0f);
        FluxShuntCouplingListener listener = activated(ship);
        listener.advance(FluxShuntCouplingListener.COOLDOWN_SECONDS + 1f);
        listener.advance(0f);

        assertEquals(0f, listener.ventRemaining(), 1e-4f);
    }

    @Test
    void nothingIsVentedWithoutSoftFlux() {
        ShipAPI ship = ship(500f, 500f, 25f, 0f);
        FluxShuntCouplingListener listener = activated(ship);
        listener.advance(1f);

        verify(ship.getFluxTracker(), never()).setCurrFlux(anyFloat());
        assertEquals(0f, listener.cooldownRemaining(), 1e-4f);
    }
}
