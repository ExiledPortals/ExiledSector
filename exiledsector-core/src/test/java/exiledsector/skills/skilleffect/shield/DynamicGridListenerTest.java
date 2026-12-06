package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.weapon.BallisticAsEnergy;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DynamicGridListenerTest {

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).build();
    }

    private static boolean energyBoosted(ShipAPI ship) {
        return !ship.getMutableStats().getEnergyRoFMult().getPercentMods().isEmpty();
    }

    @Test
    void dynamicGridWaitsForShieldsToStayDownThenDropsTheBonusWhenTheyRise() {
        ShipAPI ship = ship("grid", 0, Map.of(DynamicGridListener.ENERGY_BONUS_PERCENT_KEY, 15f));
        ShieldAPI shield = mock(ShieldAPI.class);
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(ship.getShield()).thenReturn(shield);
        when(ship.getFluxTracker()).thenReturn(flux);
        when(ship.getHullSize()).thenReturn(HullSize.CRUISER);
        DynamicGridListener grid = new DynamicGridListener(ship);
        String modId = "exiledSector_dynamicGrid_grid";

        grid.advance(1.5f);
        assertFalse(energyBoosted(ship));
        grid.advance(0.6f);
        assertTrue(energyBoosted(ship));
        assertEquals(15f, ship.getMutableStats().getEnergyRoFMult().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(-15f, ship.getMutableStats().getEnergyWeaponFluxCostMod().getPercentBonus(modId).getValue(), 1e-4f);

        when(shield.isOn()).thenReturn(true);
        grid.advance(0.1f);
        assertFalse(energyBoosted(ship));
        assertNull(ship.getMutableStats().getEnergyRoFMult().getPercentStatMod(modId));

        when(shield.isOn()).thenReturn(false);
        when(flux.isVenting()).thenReturn(true);
        grid.advance(5f);
        assertFalse(energyBoosted(ship));
    }

    @Test
    void dynamicGridAlsoBoostsBallisticsOnlyWhileTheyCountAsEnergy() {
        ShipAPI ship = ship("grid", 0, Map.of(DynamicGridListener.ENERGY_BONUS_PERCENT_KEY, 15f));
        when(ship.getShield()).thenReturn(mock(ShieldAPI.class));
        when(ship.getFluxTracker()).thenReturn(mock(FluxTrackerAPI.class));
        when(ship.getHullSize()).thenReturn(HullSize.FRIGATE);
        TestShip.setDynamic(ship, BallisticAsEnergy.KEY, 1f);
        DynamicGridListener grid = new DynamicGridListener(ship);
        String modId = "exiledSector_dynamicGrid_grid";

        grid.advance(1f);

        assertTrue(energyBoosted(ship));
        assertEquals(15f, ship.getMutableStats().getBallisticRoFMult().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(-15f, ship.getMutableStats().getBallisticWeaponFluxCostMod().getPercentBonus(modId).getValue(), 1e-4f);
    }

    @Test
    void dynamicGridLeavesBallisticsAloneWithoutTheFlag() {
        ShipAPI ship = ship("grid", 0, Map.of(DynamicGridListener.ENERGY_BONUS_PERCENT_KEY, 15f));
        when(ship.getShield()).thenReturn(mock(ShieldAPI.class));
        when(ship.getFluxTracker()).thenReturn(mock(FluxTrackerAPI.class));
        when(ship.getHullSize()).thenReturn(HullSize.FRIGATE);
        DynamicGridListener grid = new DynamicGridListener(ship);

        grid.advance(1f);

        assertTrue(energyBoosted(ship));
        assertTrue(ship.getMutableStats().getBallisticRoFMult().getPercentMods().isEmpty());
    }

    @Test
    void dynamicGridNeverTurnsOnForAShipWithoutShields() {
        ShipAPI ship = ship("bare", 0, Map.of(DynamicGridListener.ENERGY_BONUS_PERCENT_KEY, 15f));
        when(ship.getFluxTracker()).thenReturn(mock(FluxTrackerAPI.class));
        when(ship.getHullSize()).thenReturn(HullSize.FRIGATE);
        DynamicGridListener grid = new DynamicGridListener(ship);

        grid.advance(10f);

        assertFalse(energyBoosted(ship));
    }

    @Test
    void dynamicGridKeepsItsPerHullSizeValuesAndFallbacks() {
        assertEquals(0.75f, DynamicGridListener.SHIELDS_DOWN_SECONDS.of(HullSize.FIGHTER));
        assertEquals(0.75f, DynamicGridListener.SHIELDS_DOWN_SECONDS.of(HullSize.FRIGATE));
        assertEquals(1.1f, DynamicGridListener.SHIELDS_DOWN_SECONDS.of(HullSize.DESTROYER));
        assertEquals(2f, DynamicGridListener.SHIELDS_DOWN_SECONDS.of(HullSize.CRUISER));
        assertEquals(3f, DynamicGridListener.SHIELDS_DOWN_SECONDS.of(HullSize.CAPITAL_SHIP));
        assertEquals(3f, DynamicGridListener.SHIELDS_DOWN_SECONDS.of(HullSize.DEFAULT));
    }
}
