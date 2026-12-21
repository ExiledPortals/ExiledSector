package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class FluxGeneratorListenerTest {

    private static ShipAPI generatorShip(FluxTrackerAPI flux) {
        when(flux.getMaxFlux()).thenReturn(1000f);
        return TestShip.ship("dynamo").dynamic(FluxGeneratorListener.FLUX_LEVEL_PERCENT_KEY, 50f).fluxTracker(flux)
                .stat(MutableShipStatsAPI::getFluxDissipation, 100f).build();
    }

    @Test
    void fluxIsGeneratedAtAMultipleOfDissipationUpToTheCap() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        FluxGeneratorListener listener = new FluxGeneratorListener(generatorShip(flux));

        when(flux.getCurrFlux()).thenReturn(100f);
        listener.advance(1f);
        verify(flux).setCurrFlux(100f + 100f * FluxGeneratorListener.DISSIPATION_MULTIPLE);

        when(flux.getCurrFlux()).thenReturn(450f);
        listener.advance(1f);
        verify(flux).setCurrFlux(500f);
    }

    @Test
    void nothingIsGeneratedWhileVentingOrAtTheCap() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        FluxGeneratorListener listener = new FluxGeneratorListener(generatorShip(flux));

        when(flux.getCurrFlux()).thenReturn(100f);
        when(flux.isVenting()).thenReturn(true);
        listener.advance(1f);
        when(flux.isVenting()).thenReturn(false);
        when(flux.getCurrFlux()).thenReturn(500f);
        listener.advance(1f);

        verify(flux, never()).setCurrFlux(anyFloat());
    }

    @Test
    void anAiShipIsKeptFromVentingAtOrBelowTheCap() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = generatorShip(flux);
        when(ship.getShipAI()).thenReturn(mock(ShipAIPlugin.class));
        FluxGeneratorListener listener = new FluxGeneratorListener(ship);

        when(flux.getCurrFlux()).thenReturn(100f);
        listener.advance(1f);
        when(flux.getCurrFlux()).thenReturn(500f);
        listener.advance(1f);

        verify(ship, times(2)).blockCommandForOneFrame(ShipCommand.VENT_FLUX);
    }

    @Test
    void anAiShipMayVentAboveTheCap() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = generatorShip(flux);
        when(ship.getShipAI()).thenReturn(mock(ShipAIPlugin.class));
        FluxGeneratorListener listener = new FluxGeneratorListener(ship);

        when(flux.getCurrFlux()).thenReturn(600f);
        listener.advance(1f);

        verify(ship, never()).blockCommandForOneFrame(ShipCommand.VENT_FLUX);
    }

    @Test
    void aManuallyFlownShipMayAlwaysVent() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        ShipAPI ship = generatorShip(flux);
        FluxGeneratorListener listener = new FluxGeneratorListener(ship);

        when(flux.getCurrFlux()).thenReturn(100f);
        listener.advance(1f);

        verify(ship, never()).blockCommandForOneFrame(ShipCommand.VENT_FLUX);
    }
}