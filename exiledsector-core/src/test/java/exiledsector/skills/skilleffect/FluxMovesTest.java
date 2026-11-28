package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FluxMovesTest {

    private static FluxTrackerAPI flux(float currentFlux, float hardFlux) {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        float[] levels = {currentFlux, hardFlux};
        when(flux.getCurrFlux()).thenAnswer(call -> levels[0]);
        when(flux.getHardFlux()).thenAnswer(call -> levels[1]);
        doAnswer(call -> levels[0] = call.getArgument(0)).when(flux).setCurrFlux(anyFloat());
        doAnswer(call -> levels[1] = call.getArgument(0)).when(flux).setHardFlux(anyFloat());
        return flux;
    }

    @Test
    void ventingHardFluxStopsWhenItRunsOut() {
        FluxTrackerAPI flux = flux(500f, 50f);

        assertEquals(50f, FluxMoves.ventHardFlux(flux, 200f), 0.001f);
        assertEquals(0f, flux.getHardFlux(), 0.001f);
        assertEquals(450f, flux.getCurrFlux(), 0.001f);
        assertEquals(0f, FluxMoves.ventHardFlux(flux, 200f));
    }

    @Test
    void ventingSoftFluxLeavesHardFluxAlone() {
        FluxTrackerAPI flux = flux(500f, 300f);

        assertEquals(200f, FluxMoves.ventSoftFlux(flux, 250f), 0.001f);
        assertEquals(300f, flux.getCurrFlux(), 0.001f);
        assertEquals(300f, flux.getHardFlux(), 0.001f);
        assertEquals(0f, FluxMoves.ventSoftFlux(flux, 250f));
    }

    @Test
    void convertedShieldFluxTurnsHardUpToTheCurrentFlux() {
        FluxTrackerAPI flux = flux(500f, 300f);

        FluxMoves.convertToHardFlux(flux, 100f, 50f);
        assertEquals(350f, flux.getHardFlux(), 0.001f);

        FluxMoves.convertToHardFlux(flux, 1000f, 150f);
        assertEquals(500f, flux.getHardFlux(), 0.001f);
    }

    @Test
    void softeningShedsItsShareOfHardFlux() {
        FluxTrackerAPI flux = flux(500f, 400f);

        FluxMoves.softenHardFlux(flux, 25f);

        assertEquals(300f, flux.getHardFlux(), 0.001f);
        assertEquals(500f, flux.getCurrFlux(), 0.001f);
    }

    @Test
    void noHardFluxMeansNothingToSoften() {
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);

        FluxMoves.softenHardFlux(flux, 20f);

        verify(flux, never()).setHardFlux(anyFloat());
    }
}
