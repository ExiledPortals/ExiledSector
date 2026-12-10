package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ThermoAcceleratorTest {

    private static WeaponSlotAPI slot(boolean hardpoint, boolean decorative, boolean systemSlot) {
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.isWeaponSlot()).thenReturn(!decorative && !systemSlot);
        when(slot.isHardpoint()).thenReturn(hardpoint);
        when(slot.isTurret()).thenReturn(!hardpoint);
        when(slot.isDecorative()).thenReturn(decorative);
        when(slot.isSystemSlot()).thenReturn(systemSlot);
        return slot;
    }

    private static WeaponAPI weapon(boolean hardpoint, boolean decorative, boolean systemSlot) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        WeaponSlotAPI slot = slot(hardpoint, decorative, systemSlot);
        when(weapon.getSlot()).thenReturn(slot);
        when(weapon.isDecorative()).thenReturn(decorative);
        return weapon;
    }

    private static MutableShipStatsAPI statsWithHardpoints(int hardpoints) {
        List<WeaponSlotAPI> slots = new ArrayList<>();
        for (int index = 0; index < hardpoints; index++) {
            slots.add(slot(true, false, false));
        }
        slots.add(slot(false, false, false));
        slots.add(slot(true, true, false));
        slots.add(slot(true, false, true));
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().build();
        when(hullSpec.getAllWeaponSlotsCopy()).thenReturn(slots);
        ShipVariantAPI variant = TestVariant.of(hullSpec);
        MutableShipStatsAPI stats = TestStats.create();
        when(stats.getVariant()).thenReturn(variant);
        return stats;
    }

    @Test
    void turretFluxCostDropsTenPercentForEachRealHardpoint() {
        MutableShipStatsAPI stats = statsWithHardpoints(2);

        WeaponSkillEffect.THERMO_ACCELERATOR_TURRET_FLUX_COST_MULT.apply(stats, "mod_id", 40f);

        assertEquals(0.8f, stats.getBallisticWeaponFluxCostMod().getMultBonus("mod_id").getValue(), 1e-5f);
        assertEquals(0.8f, stats.getEnergyWeaponFluxCostMod().getMultBonus("mod_id").getValue(), 1e-5f);
        assertEquals(0.8f, stats.getMissileWeaponFluxCostMod().getMultBonus("mod_id").getValue(), 1e-5f);
    }

    @Test
    void turretFluxCostReductionStopsAtTheMagnitude() {
        MutableShipStatsAPI stats = statsWithHardpoints(8);

        WeaponSkillEffect.THERMO_ACCELERATOR_TURRET_FLUX_COST_MULT.apply(stats, "mod_id", 60f);

        assertEquals(0.4f, stats.getBallisticWeaponFluxCostMod().getMultBonus("mod_id").getValue(), 1e-5f);
    }

    @Test
    void turretFluxCostIsUntouchedWithoutHardpoints() {
        MutableShipStatsAPI stats = statsWithHardpoints(0);

        WeaponSkillEffect.THERMO_ACCELERATOR_TURRET_FLUX_COST_MULT.apply(stats, "mod_id", 40f);

        assertNull(stats.getBallisticWeaponFluxCostMod().getMultBonus("mod_id"));
    }

    @Test
    void hardpointLockoutKeepsOnlyRealHardpointsFromFiring() {
        WeaponAPI hardpoint = weapon(true, false, false);
        WeaponAPI turret = weapon(false, false, false);
        WeaponAPI decorative = weapon(true, true, false);
        WeaponAPI system = weapon(true, false, true);
        ShipAPI ship = TestShip.create();
        when(ship.getAllWeapons()).thenReturn(List.of(hardpoint, turret, decorative, system));

        new HardpointLockoutListener(ship).advance(0.1f);

        verify(hardpoint).setForceNoFireOneFrame(true);
        verify(turret, never()).setForceNoFireOneFrame(true);
        verify(decorative, never()).setForceNoFireOneFrame(true);
        verify(system, never()).setForceNoFireOneFrame(true);
    }
}
