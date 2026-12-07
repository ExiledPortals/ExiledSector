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

class FluxBoosterListenerTest {

    @Test
    void ventingBoostsSpeedByTheFluxLevelTheVentStartedAtForItsSeconds() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = TestShip.ship("booster").dynamic(Map.of(FluxBoosterListener.MANEUVERABILITY_PERCENT_KEY, 100f,
                FluxBoosterListener.SECONDS_KEY, 3f)).fluxTracker(flux).build();
        MutableShipStatsAPI stats = ship.getMutableStats();
        FluxBoosterListener listener = new FluxBoosterListener(ship);
        String modId = "exiledSector_fluxBooster_booster";

        when(flux.getFluxLevel()).thenReturn(0.8f);
        listener.advance(0.1f);
        assertNull(stats.getMaxSpeed().getPercentStatMod(modId));

        when(flux.isVenting()).thenReturn(true);
        when(flux.getCurrFlux()).thenReturn(500f);
        when(flux.getFluxLevel()).thenReturn(0.5f);
        listener.advance(0.1f);
        float speedPercent = FluxBoosterListener.BASE_BOOST_PERCENT + 100f * 0.8f;
        float accelerationPercent = FluxBoosterListener.BASE_BOOST_PERCENT + 100f * FluxBoosterListener.ACCELERATION_SHARE * 0.8f;
        assertEquals(speedPercent, stats.getMaxSpeed().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(speedPercent, stats.getMaxTurnRate().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(accelerationPercent, stats.getAcceleration().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(accelerationPercent, stats.getTurnAcceleration().getPercentStatMod(modId).getValue(), 1e-4f);

        listener.advance(3f);
        listener.advance(0.1f);
        assertNull(stats.getMaxSpeed().getPercentStatMod(modId));
    }
}
