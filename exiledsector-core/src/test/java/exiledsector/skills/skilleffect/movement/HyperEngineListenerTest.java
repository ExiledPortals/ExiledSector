package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HyperEngineListenerTest {

    private static final String MOD_ID = "exiledSector_hyperEngine_courier";

    private static ShipAPI ship(FluxTrackerAPI flux, float topSpeed) {
        return TestShip.ship("courier").dynamic(HyperEngineListener.SPEED_FLAT_KEY, 20f).fluxTracker(flux)
                .stat(MutableShipStatsAPI::getZeroFluxSpeedBoost, 50f).stat(MutableShipStatsAPI::getMaxSpeed, topSpeed).build();
    }

    private static MutableStat zeroFluxBoost(ShipAPI ship) {
        return ship.getMutableStats().getZeroFluxSpeedBoost();
    }

    @Test
    void slowerShipsGainMoreZeroFluxSpeed() {
        float slowShipBonus = HyperEngineListener.speedBonus(20f, 50f, 30f);
        float fastShipBonus = HyperEngineListener.speedBonus(20f, 50f, 300f);
        assertEquals(20f + 50f - 30f * HyperEngineListener.TOP_SPEED_SHARE, slowShipBonus, 1e-4f);
        assertEquals(20f + 50f - 300f * HyperEngineListener.TOP_SPEED_SHARE, fastShipBonus, 1e-4f);
        assertTrue(slowShipBonus > 0f);
        assertTrue(fastShipBonus < 0f);
    }

    @Test
    void theBonusAppliesOnlyWhileTheBoostRunsAtLowFlux() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux, 90f);
        HyperEngineListener listener = new HyperEngineListener(ship);

        float lowFluxLevel = HyperEngineListener.FLUX_LEVEL_PERCENT / 100f;
        when(flux.isEngineBoostActive()).thenReturn(true);
        when(flux.getFluxLevel()).thenReturn(lowFluxLevel + 0.15f);
        listener.advance(0.1f);
        assertEquals(50f, zeroFluxBoost(ship).getModifiedValue(), 1e-4f);

        when(flux.getFluxLevel()).thenReturn(lowFluxLevel * 0.6f);
        listener.advance(0.1f);
        assertEquals(HyperEngineListener.speedBonus(20f, 50f, 90f), zeroFluxBoost(ship).getFlatStatMod(MOD_ID).getValue(), 1e-4f);

        when(flux.isEngineBoostActive()).thenReturn(false);
        listener.advance(0.1f);
        assertNull(zeroFluxBoost(ship).getFlatStatMod(MOD_ID));
    }

    @Test
    void theTopSpeedIsReadOnTheFirstFrameEvenDuringTheTravelDrive() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux, 690f);
        when(flux.isEngineBoostActive()).thenReturn(true);
        HyperEngineListener listener = new HyperEngineListener(ship);
        listener.advance(0.1f);

        ship.getMutableStats().getMaxSpeed().setBaseValue(90f);
        listener.advance(0.1f);

        assertEquals(HyperEngineListener.speedBonus(20f, 50f, 690f), zeroFluxBoost(ship).getFlatStatMod(MOD_ID).getValue(), 1e-4f);
    }
}
