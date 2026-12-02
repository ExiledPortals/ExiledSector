package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmergencyVentingListenerTest {

    private static ShipAPI ship(FluxTrackerAPI flux) {
        ShipAPI ship = FluxListenersTestShips.ship("vent", Map.of(EmergencyVentingListener.OVERLOAD_SECONDS_KEY, 2f), flux);
        when(ship.isAlive()).thenReturn(true);
        when(ship.getMutableStats().getVentRateMult().getModifiedValue()).thenReturn(1f);
        return ship;
    }

    @Test
    void longOverloadsAreCutThenTheShipVentsOnceTheOverloadEnds() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux);
        EmergencyVentingListener listener = new EmergencyVentingListener(ship);

        when(flux.isOverloadedOrVenting()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(8f);
        listener.advance(0.1f);
        verify(flux).stopOverload();
        verify(flux).beginOverloadWithTotalBaseDuration(2f);
        assertTrue(listener.ventPending());
        listener.advance(0.1f);
        verify(flux, times(1)).stopOverload();

        when(flux.isOverloadedOrVenting()).thenReturn(false);
        when(flux.getOverloadTimeRemaining()).thenReturn(0f);
        listener.advance(0.1f);
        verify(ship).giveCommand(ShipCommand.VENT_FLUX, true, 1);
        assertFalse(listener.ventPending());
        verify(ship.getMutableStats().getVentRateMult(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void aLongOverloadDuringTheVentIsCutAgain() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux);
        EmergencyVentingListener listener = new EmergencyVentingListener(ship);
        when(flux.isOverloadedOrVenting()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(8f);
        listener.advance(0.1f);
        when(flux.isOverloadedOrVenting()).thenReturn(false);
        when(flux.getOverloadTimeRemaining()).thenReturn(0f);
        listener.advance(0.1f);

        when(flux.isOverloadedOrVenting()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(6f);
        listener.advance(0.1f);

        verify(flux, times(2)).stopOverload();
        verify(flux, times(2)).beginOverloadWithTotalBaseDuration(2f);
    }

    @Test
    void shortOverloadsDeadShipsAndShipsThatCannotVentAreLeftAlone() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux);
        EmergencyVentingListener listener = new EmergencyVentingListener(ship);
        when(flux.isOverloadedOrVenting()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(1.5f);
        listener.advance(0.1f);

        when(flux.getOverloadTimeRemaining()).thenReturn(8f);
        when(ship.getMutableStats().getVentRateMult().getModifiedValue()).thenReturn(0f);
        listener.advance(0.1f);

        when(ship.getMutableStats().getVentRateMult().getModifiedValue()).thenReturn(1f);
        when(ship.isAlive()).thenReturn(false);
        listener.advance(0.1f);

        verify(flux, never()).stopOverload();
        verify(flux, never()).beginOverloadWithTotalBaseDuration(anyFloat());
        verify(ship, never()).giveCommand(any(), any(), anyInt());
    }
}
