package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@RecordedKitMocks
class FluxFloorTest {

    private static final float TOLERANCE = 0.0001f;

    @Test
    void theHeldFluxLevelIsTheFluxGeneratorsCap() {
        MutableShipStatsAPI stats = TestShip.ship("dynamo").dynamic(FluxGeneratorListener.FLUX_LEVEL_PERCENT_KEY, 50f).build().getMutableStats();

        assertEquals(0.5f, FluxFloor.heldFluxLevel(stats), TOLERANCE);
    }

    @Test
    void theHeldFluxLevelNeverPassesFullFlux() {
        MutableShipStatsAPI stats = TestShip.ship("dynamo").dynamic(FluxGeneratorListener.FLUX_LEVEL_PERCENT_KEY, 150f).build().getMutableStats();

        assertEquals(1f, FluxFloor.heldFluxLevel(stats), TOLERANCE);
    }

    @Test
    void fluxOverdriveRaisesWeaponFluxCostsInStepWithTheFluxLevel() {
        MutableShipStatsAPI stats = TestShip.ship("overdrive").dynamic(FluxOverdriveListener.FLUX_COST_PERCENT_KEY, 30f).build().getMutableStats();

        assertEquals(1.15f, FluxFloor.weaponFluxCostMultAt(stats, 0.5f), TOLERANCE);
        assertEquals(1f, FluxFloor.weaponFluxCostMultAt(stats, 0f), TOLERANCE);
    }

    @Test
    void aShipWithNeitherNodeHasNoFloorAndUnchangedCosts() {
        MutableShipStatsAPI stats = TestShip.ship("plain").build().getMutableStats();

        assertEquals(0f, FluxFloor.heldFluxLevel(stats), TOLERANCE);
        assertEquals(1f, FluxFloor.weaponFluxCostMultAt(stats, 0.5f), TOLERANCE);
    }
}
