package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class EmergencyVentingListenerTest {

    private static ShipAPI ship(FluxTrackerAPI flux) {
        return TestShip.ship("vent").dynamic(EmergencyVentingListener.OVERLOAD_SECONDS_KEY, 2f).fluxTracker(flux).build();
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
        listener.advance(0.1f);
        verify(flux, times(1)).stopOverload();

        when(flux.isOverloadedOrVenting()).thenReturn(false);
        when(flux.getOverloadTimeRemaining()).thenReturn(0f);
        listener.advance(0.1f);
        verify(ship).giveCommand(ShipCommand.VENT_FLUX, true, 1);
        assertTrue(ship.getMutableStats().getVentRateMult().getPercentMods().isEmpty());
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
    void theCutOverloadLastsTheCapAfterTheShipsOverloadTimeModifiers() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux);
        ship.getMutableStats().getOverloadTimeMod().modifyPercent("test", 50f);
        EmergencyVentingListener listener = new EmergencyVentingListener(ship);
        when(flux.isOverloadedOrVenting()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(3.5f);

        listener.advance(0.1f);

        ArgumentCaptor<Float> baseSeconds = ArgumentCaptor.forClass(Float.class);
        verify(flux).beginOverloadWithTotalBaseDuration(baseSeconds.capture());
        assertEquals(2f, ship.getMutableStats().getOverloadTimeMod().computeEffective(baseSeconds.getValue()), 0.001f);
    }

    @Test
    void anOverloadNoLongerThanTheCapIsNotRestarted() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux);
        ship.getMutableStats().getOverloadTimeMod().modifyFlat("test", 3f);
        EmergencyVentingListener listener = new EmergencyVentingListener(ship);
        when(flux.isOverloadedOrVenting()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(2.5f);
        listener.advance(0.1f);

        when(flux.getOverloadTimeRemaining()).thenReturn(2f);
        ship.getMutableStats().getOverloadTimeMod().unmodify("test");
        listener.advance(0.1f);

        verify(flux, never()).stopOverload();
        verify(flux, never()).beginOverloadWithTotalBaseDuration(anyFloat());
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
        ship.getMutableStats().getVentRateMult().setBaseValue(0f);
        listener.advance(0.1f);

        ship.getMutableStats().getVentRateMult().setBaseValue(1f);
        when(ship.isAlive()).thenReturn(false);
        listener.advance(0.1f);

        verify(flux, never()).stopOverload();
        verify(flux, never()).beginOverloadWithTotalBaseDuration(anyFloat());
        verify(ship, never()).giveCommand(any(), any(), anyInt());
    }
}
