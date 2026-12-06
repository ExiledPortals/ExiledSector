package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ThermoAcceleratorListenerTest {

    private static WeaponAPI weapon(boolean hardpoint, boolean decorative, boolean systemSlot) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.isHardpoint()).thenReturn(hardpoint);
        when(slot.isSystemSlot()).thenReturn(systemSlot);
        when(weapon.getSlot()).thenReturn(slot);
        when(weapon.isDecorative()).thenReturn(decorative);
        return weapon;
    }

    @Test
    void thermoAcceleratorCutsWeaponFluxCostAsAStat() {
        MutableShipStatsAPI stats = TestStats.create();

        WeaponSkillEffect.THERMO_ACCELERATOR_FLUX_COST_REDUCTION_PERCENT.apply(stats, "mod_id", 50f);

        assertEquals(-50f, stats.getBallisticWeaponFluxCostMod().getPercentBonus("mod_id").getValue());
        assertEquals(-50f, stats.getEnergyWeaponFluxCostMod().getPercentBonus("mod_id").getValue());
        assertEquals(-50f, stats.getMissileWeaponFluxCostMod().getPercentBonus("mod_id").getValue());
    }

    @Test
    void thermoAcceleratorKeepsOnlyRealHardpointsFromFiring() {
        WeaponAPI hardpoint = weapon(true, false, false);
        WeaponAPI turret = weapon(false, false, false);
        WeaponAPI decorative = weapon(true, true, false);
        WeaponAPI system = weapon(true, false, true);
        ShipAPI ship = TestShip.create();
        when(ship.getAllWeapons()).thenReturn(List.of(hardpoint, turret, decorative, system));

        new ThermoAcceleratorListener(ship).advance(0.1f);

        verify(hardpoint).setForceNoFireOneFrame(true);
        verify(turret, never()).setForceNoFireOneFrame(true);
        verify(decorative, never()).setForceNoFireOneFrame(true);
        verify(system, never()).setForceNoFireOneFrame(true);
    }
}
