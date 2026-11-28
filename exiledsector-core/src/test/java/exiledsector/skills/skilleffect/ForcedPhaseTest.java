package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.combat.StatBonus;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ForcedPhaseTest {

    private static ShipSystemAPI phaseCloak() {
        ShipSystemSpecAPI spec = mock(ShipSystemSpecAPI.class);
        when(spec.isPhaseCloak()).thenReturn(true);
        ShipSystemAPI cloak = mock(ShipSystemAPI.class);
        when(cloak.getSpecAPI()).thenReturn(spec);
        return cloak;
    }

    private static ShipAPI shipWith(ShipSystemAPI cloak, StatBonus upkeep) {
        ShipAPI ship = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS);
        when(stats.getPhaseCloakUpkeepCostBonus()).thenReturn(upkeep);
        when(ship.getMutableStats()).thenReturn(stats);
        when(ship.getPhaseCloak()).thenReturn(cloak);
        return ship;
    }

    @Test
    void aPhaseShipIsHeldInsideItsOwnCloakWithoutUpkeep() {
        ShipSystemAPI cloak = phaseCloak();
        StatBonus upkeep = mock(StatBonus.class);
        ShipAPI ship = shipWith(cloak, upkeep);

        ForcedPhase.hold(ship);

        verify(cloak).forceState(ShipSystemAPI.SystemState.ACTIVE, 1f);
        verify(upkeep).modifyMult(ForcedPhase.UPKEEP_MOD_ID, 0f);
        verify(ship, never()).setPhased(true);
    }

    @Test
    void releasingAPhaseShipReturnsItsCloakToIdleWithItsUpkeepRestored() {
        ShipSystemAPI cloak = phaseCloak();
        StatBonus upkeep = mock(StatBonus.class);
        ShipAPI ship = shipWith(cloak, upkeep);

        ForcedPhase.release(ship);

        verify(cloak).forceState(ShipSystemAPI.SystemState.IDLE, 0f);
        verify(upkeep).unmodify(ForcedPhase.UPKEEP_MOD_ID);
        verify(ship).setPhased(false);
    }

    @Test
    void aShipWithoutAPhaseCloakIsPhasedDirectly() {
        ShipAPI ship = shipWith(null, mock(StatBonus.class));

        ForcedPhase.hold(ship);

        verify(ship).setPhased(true);
        verify(ship).setExtraAlphaMult(ForcedPhase.PHASED_ALPHA);
    }
}
