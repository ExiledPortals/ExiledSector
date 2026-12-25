package exiledsector.testkit.paper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperFluxTest {

    private static final float TOLERANCE = 0.01f;

    private static PaperFlux fluxWith(float hard, float soft) {
        PaperFlux flux = new PaperFlux(1000f);
        flux.tryHard(hard);
        flux.trySoft(soft);
        return flux;
    }

    @Test
    void softFluxDissipatesBeforeHardFlux() {
        PaperFlux flux = fluxWith(300f, 200f);

        flux.dissipate(150f, false, 0f, true);

        assertEquals(350f, flux.current(), TOLERANCE);
        assertEquals(300f, flux.hard(), TOLERANCE);
    }

    @Test
    void hardFluxDissipatesWithTheShieldDown() {
        PaperFlux flux = fluxWith(300f, 200f);

        flux.dissipate(300f, false, 0f, true);

        assertEquals(200f, flux.current(), TOLERANCE);
        assertEquals(200f, flux.hard(), TOLERANCE);
    }

    @Test
    void shieldsKeepOnlyTheirShareOfHardDissipation() {
        PaperFlux noShare = fluxWith(300f, 200f);
        PaperFlux halfShare = fluxWith(300f, 200f);

        noShare.dissipate(300f, true, 0f, true);
        halfShare.dissipate(300f, true, 0.5f, true);

        assertEquals(300f, noShare.current(), TOLERANCE);
        assertEquals(250f, halfShare.current(), TOLERANCE);
        assertEquals(250f, halfShare.hard(), TOLERANCE);
    }

    @Test
    void phasedShipsDissipateNoHardFlux() {
        PaperFlux flux = fluxWith(300f, 200f);

        flux.dissipate(1000f, false, 0f, false);

        assertEquals(300f, flux.current(), TOLERANCE);
    }

    @Test
    void weaponFluxFailsInsteadOfExceedingCapacity() {
        PaperFlux flux = fluxWith(0f, 950f);

        assertFalse(flux.trySoft(100f));
        assertTrue(flux.trySoft(50f));
        assertEquals(1000f, flux.current(), TOLERANCE);
    }

    @Test
    void shieldHitsReportTheFluxPastCapacity() {
        PaperFlux flux = fluxWith(0f, 900f);

        float excess = flux.addShieldHit(250f, true, 0f);

        assertEquals(150f, excess, TOLERANCE);
        assertEquals(1000f, flux.current(), TOLERANCE);
    }

    @Test
    void softFluxConversionTurnsPartOfAHardHitSoft() {
        PaperFlux flux = new PaperFlux(1000f);

        flux.addShieldHit(100f, true, 0.25f);

        assertEquals(100f, flux.current(), TOLERANCE);
        assertEquals(75f, flux.hard(), TOLERANCE);
    }
}
