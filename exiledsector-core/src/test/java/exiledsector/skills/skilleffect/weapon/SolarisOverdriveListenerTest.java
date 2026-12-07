package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SolarisOverdriveListenerTest {

    @Test
    void solarisOverdriveFreesWeaponFluxAndSpeedsUpWeaponsAfterTheSystemStartsThenWaitsOutItsCooldown() {
        ShipSystemAPI system = mock(ShipSystemAPI.class);
        ShipAPI ship = TestShip.ship("aracari").system(system).dynamic(Map.of(SolarisOverdriveListener.SECONDS_KEY, 4f,
                SolarisOverdriveListener.PROJECTILE_SPEED_PERCENT_KEY, 50f, SolarisOverdriveListener.RATE_OF_FIRE_PERCENT_KEY, 25f)).build();
        MutableShipStatsAPI stats = ship.getMutableStats();
        SolarisOverdriveListener listener = new SolarisOverdriveListener(ship);
        String modId = "exiledSector_solarisOverdrive_aracari";

        listener.advance(0.1f);
        assertFalse(listener.overdriven());
        when(system.isActive()).thenReturn(true);
        listener.advance(0.1f);
        assertTrue(listener.overdriven());
        assertEquals(0f, stats.getBallisticWeaponFluxCostMod().getMultBonus(modId).getValue());
        assertEquals(0f, stats.getEnergyWeaponFluxCostMod().getMultBonus(modId).getValue());
        assertEquals(50f, stats.getBallisticProjectileSpeedMult().getPercentStatMod(modId).getValue());
        assertEquals(25f, stats.getBallisticRoFMult().getPercentStatMod(modId).getValue());
        assertEquals(25f, stats.getEnergyRoFMult().getPercentStatMod(modId).getValue());
        assertEquals(25f, stats.getMissileRoFMult().getPercentStatMod(modId).getValue());

        listener.advance(4f);
        assertFalse(listener.overdriven());
        assertNull(stats.getBallisticWeaponFluxCostMod().getMultBonus(modId));
        assertNull(stats.getBallisticProjectileSpeedMult().getPercentStatMod(modId));
        assertNull(stats.getBallisticRoFMult().getPercentStatMod(modId));

        when(system.isActive()).thenReturn(false);
        listener.advance(SolarisOverdriveListener.COOLDOWN_SECONDS - 5f);
        when(system.isActive()).thenReturn(true);
        listener.advance(0.1f);
        assertFalse(listener.overdriven());
        assertNull(stats.getBallisticWeaponFluxCostMod().getMultBonus(modId));

        when(system.isActive()).thenReturn(false);
        listener.advance(1f);
        when(system.isActive()).thenReturn(true);
        listener.advance(0.1f);
        assertTrue(listener.overdriven());
        assertEquals(0f, stats.getBallisticWeaponFluxCostMod().getMultBonus(modId).getValue());
    }
}
