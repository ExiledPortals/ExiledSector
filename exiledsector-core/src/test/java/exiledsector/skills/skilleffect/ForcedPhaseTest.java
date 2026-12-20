package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ForcedPhaseTest {

    private static ShipSystemAPI phaseCloak() {
        ShipSystemSpecAPI spec = mock(ShipSystemSpecAPI.class);
        when(spec.isPhaseCloak()).thenReturn(true);
        ShipSystemAPI cloak = mock(ShipSystemAPI.class);
        when(cloak.getSpecAPI()).thenReturn(spec);
        return cloak;
    }

    @Test
    void aPhaseShipIsHeldInsideItsOwnCloakWithoutUpkeep() {
        ShipSystemAPI cloak = phaseCloak();
        ShipAPI ship = TestShip.ship().phaseCloak(cloak).build();

        ForcedPhase.hold(ship);

        verify(cloak).forceState(ShipSystemAPI.SystemState.ACTIVE, 1f);
        assertEquals(0f, ship.getMutableStats().getPhaseCloakUpkeepCostBonus().getMultBonus(ForcedPhase.UPKEEP_MOD_ID).getValue());
        verify(ship, never()).setPhased(true);
    }

    @Test
    void releasingAPhaseShipReturnsItsCloakToIdleWithItsUpkeepRestored() {
        ShipSystemAPI cloak = phaseCloak();
        ShipAPI ship = TestShip.ship().phaseCloak(cloak).build();
        StatBonus upkeep = ship.getMutableStats().getPhaseCloakUpkeepCostBonus();
        upkeep.modifyMult(ForcedPhase.UPKEEP_MOD_ID, 0f);

        ForcedPhase.release(ship);

        verify(cloak).forceState(ShipSystemAPI.SystemState.IDLE, 0f);
        assertNull(upkeep.getMultBonus(ForcedPhase.UPKEEP_MOD_ID));
        verify(ship).setPhased(false);
    }

    @Test
    void aShipWithoutAPhaseCloakIsPhasedDirectly() {
        ShipAPI ship = TestShip.create();

        ForcedPhase.hold(ship);

        verify(ship).setPhased(true);
        verify(ship).setExtraAlphaMult(ForcedPhase.PHASED_ALPHA);
    }

    @Test
    void holdingAShipAlsoPhasesItsLivingModules() {
        ShipAPI livingModule = TestShip.create();
        ShipAPI destroyedModule = TestShip.ship().dead().build();
        ShipAPI ship = TestShip.ship().modules(livingModule, destroyedModule).build();

        ForcedPhase.hold(ship);

        verify(livingModule).setPhased(true);
        verify(livingModule).setExtraAlphaMult(ForcedPhase.PHASED_ALPHA);
        verify(livingModule).setHoldFireOneFrame(true);
        verify(destroyedModule, never()).setPhased(true);
    }

    @Test
    void releasingAShipAlsoReleasesItsModules() {
        ShipAPI module = TestShip.create();
        ShipAPI ship = TestShip.ship().modules(module).build();

        ForcedPhase.release(ship);

        verify(module).setPhased(false);
        verify(module).setExtraAlphaMult(1f);
    }
}
