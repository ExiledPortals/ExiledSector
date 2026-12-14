package exiledsector.skills.npc.flux;

import exiledsector.skills.npc.identity.NpcBuildIdentity.Frame;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NpcFluxBandTest {

    @Test
    void eachKindOfShipGetsItsOwnBand() {
        assertEquals(NpcFluxBand.STEADY_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, false, false, "line", "artillery").limit());
        assertEquals(NpcFluxBand.CLOSE_RANGE_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, false, false, "line", "brawler").limit());
        assertEquals(NpcFluxBand.CLOSE_RANGE_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, false, false, "strike", "artillery").limit());
        assertEquals(NpcFluxBand.SAFETY_OVERRIDES_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, false, true, "line", "artillery").limit());
        assertEquals(NpcFluxBand.PHASE_LIMIT, NpcFluxBand.of(Frame.GUNSHIP, true, true, "strike", "brawler").limit());
        assertEquals(NpcFluxBand.BATTLECARRIER_LIMIT, NpcFluxBand.of(Frame.BATTLECARRIER, false, true, "line", "brawler").limit());
    }

    @Test
    void pureCarriersAreNotBalanced() {
        assertFalse(NpcFluxBand.of(Frame.PURE_CARRIER, false, false, "pure_carrier", "carrier").balances());
    }
}
