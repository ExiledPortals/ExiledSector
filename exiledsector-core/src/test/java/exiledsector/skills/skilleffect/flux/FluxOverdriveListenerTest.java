package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FluxOverdriveListenerTest {

    @Test
    void ballisticAndEnergyDamageAndFluxCostRiseWithFluxLevel() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = TestShip.ship("brawler").dynamic(Map.of(FluxOverdriveListener.DAMAGE_PERCENT_KEY, 30f,
                FluxOverdriveListener.FLUX_COST_PERCENT_KEY, 30f)).fluxTracker(flux).build();
        MutableShipStatsAPI stats = ship.getMutableStats();
        FluxOverdriveListener listener = new FluxOverdriveListener(ship);
        String modId = "exiledSector_fluxOverdrive_brawler";

        when(flux.getFluxLevel()).thenReturn(0.5f);
        listener.advance(0.1f);
        assertEquals(1.15f, stats.getBallisticWeaponDamageMult().getMultStatMod(modId).getValue(), 1e-5f);
        assertEquals(1.15f, stats.getEnergyWeaponDamageMult().getMultStatMod(modId).getValue(), 1e-5f);
        assertEquals(1.15f, stats.getBallisticWeaponFluxCostMod().getMultBonus(modId).getValue(), 1e-5f);
        assertEquals(1.15f, stats.getEnergyWeaponFluxCostMod().getMultBonus(modId).getValue(), 1e-5f);

        when(flux.getFluxLevel()).thenReturn(0f);
        listener.advance(0.1f);
        assertNull(stats.getBallisticWeaponDamageMult().getMultStatMod(modId));
        assertNull(stats.getEnergyWeaponFluxCostMod().getMultBonus(modId));
    }
}
