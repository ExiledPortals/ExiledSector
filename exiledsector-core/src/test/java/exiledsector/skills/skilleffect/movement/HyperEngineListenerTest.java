package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        assertEquals(60f, HyperEngineListener.speedBonus(20f, 50f, 30f), 1e-4f);
        assertEquals(-30f, HyperEngineListener.speedBonus(20f, 50f, 300f), 1e-4f);
    }

    @Test
    void theBonusAppliesOnlyWhileTheBoostRunsAtLowFlux() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux, 90f);
        HyperEngineListener listener = new HyperEngineListener(ship);

        when(flux.isEngineBoostActive()).thenReturn(true);
        when(flux.getFluxLevel()).thenReturn(0.2f);
        listener.advance(0.1f);
        assertEquals(50f, zeroFluxBoost(ship).getModifiedValue(), 1e-4f);

        when(flux.getFluxLevel()).thenReturn(0.03f);
        listener.advance(0.1f);
        assertEquals(40f, zeroFluxBoost(ship).getFlatStatMod(MOD_ID).getValue(), 1e-4f);

        when(flux.isEngineBoostActive()).thenReturn(false);
        listener.advance(0.1f);
        assertNull(zeroFluxBoost(ship).getFlatStatMod(MOD_ID));
    }

    @Test
    void fastShipsLoseZeroFluxSpeed() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = ship(flux, 300f);
        when(flux.isEngineBoostActive()).thenReturn(true);
        new HyperEngineListener(ship).advance(0.1f);

        assertEquals(-30f, zeroFluxBoost(ship).getFlatStatMod(MOD_ID).getValue(), 1e-4f);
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

        assertEquals(-160f, zeroFluxBoost(ship).getFlatStatMod(MOD_ID).getValue(), 1e-4f);
    }
}
