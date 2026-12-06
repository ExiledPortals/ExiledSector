package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FluxDissipationPerDModTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void fluxDissipationRisesForEachDMod() {
        MutableShipStatsAPI stats = TestShip.ship().mods("degraded_engines", "faulty_grid")
                .stat(MutableShipStatsAPI::getFluxDissipation, 100f).build().getMutableStats();
        game.dMods("degraded_engines", "faulty_grid");

        FluxSkillEffect.FLUX_DISSIPATION_MULT_PER_DMOD.apply(stats, "mod_id", 3f);

        assertEquals(100f * (float) Math.pow(1.03, 2), stats.getFluxDissipation().getModifiedValue(), 0.001f);
    }
}
