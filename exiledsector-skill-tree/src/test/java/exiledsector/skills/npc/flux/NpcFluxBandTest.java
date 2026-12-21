package exiledsector.skills.npc.flux;

import exiledsector.skills.npc.identity.NpcBuildIdentity.Frame;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NpcFluxBandTest {

    private static final float TOLERANCE = 0.001f;
    private static final NpcPhaseCloak CLOAK = new NpcPhaseCloak(300f, 50f);

    @Test
    void eachKindOfShipGetsItsOwnBand() {
        assertEquals(NpcFluxBand.STEADY_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, null, false, "line", "artillery").limit());
        assertEquals(NpcFluxBand.CLOSE_RANGE_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, null, false, "line", "brawler").limit());
        assertEquals(NpcFluxBand.CLOSE_RANGE_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, null, false, "strike", "artillery").limit());
        assertEquals(NpcFluxBand.SAFETY_OVERRIDES_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, null, true, "line", "artillery").limit());
        assertEquals(NpcFluxBand.PHASE_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, CLOAK, true, "strike", "brawler").limit());
        assertEquals(NpcFluxBand.BATTLECARRIER_LIMIT, NpcFluxBand.of(Frame.BATTLECARRIER, null, true, "line", "brawler").limit());
    }

    @Test
    void pureCarriersAreNotBalanced() {
        assertFalse(NpcFluxBand.of(Frame.PURE_CARRIER, null, false, "pure_carrier", "carrier").balances());
    }

    @Test
    void aPhaseBandAddsWhatTheFluxBarCarriesAboveTheCloakReserveThroughOneFiringWindow() {
        NpcFluxBand band = NpcFluxBand.of(Frame.GUNSHIP, CLOAK, false, "line", null);
        float cloakReserve = CLOAK.activationCost() + CLOAK.upkeepPerSecond() * NpcFluxBand.CLOAK_UPKEEP_RESERVE_SECONDS;

        assertEquals(cloakReserve, band.cloakReserve(), TOLERANCE);
        assertEquals(100f + 1000f / NpcFluxBand.PHASE_FIRING_WINDOW_SECONDS, band.allowedFlux(100f, cloakReserve + 1000f), TOLERANCE);
        assertEquals(100f, band.allowedFlux(100f, cloakReserve / 2f), TOLERANCE);
    }

    @Test
    void otherBandsIgnoreFluxCapacity() {
        NpcFluxBand band = NpcFluxBand.of(Frame.GUNSHIP, null, false, "line", "artillery");

        assertEquals(NpcFluxBand.STEADY_LIMIT * 100f, band.allowedFlux(100f, 5000f), TOLERANCE);
        assertEquals(NpcFluxBand.GROUP_SHARE * 100f, band.groupBudget(100f, 5000f), TOLERANCE);
    }

    @Test
    void aPhaseBandsGroupBudgetGrowsWithItsBurstAllowance() {
        NpcFluxBand band = NpcFluxBand.of(Frame.GUNSHIP, CLOAK, false, "line", null);

        assertEquals(NpcFluxBand.GROUP_SHARE * band.allowedFlux(100f, 2000f), band.groupBudget(100f, 2000f), TOLERANCE);
    }
}
