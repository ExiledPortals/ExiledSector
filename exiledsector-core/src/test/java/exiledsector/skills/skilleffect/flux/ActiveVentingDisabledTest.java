package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActiveVentingDisabledTest {

    @Test
    void ventingSpeedDropsToZeroWhateverOtherSourcesAdd() {
        MutableShipStatsAPI stats = TestStats.create();

        FluxSkillEffect.VENT_RATE_MULT.apply(stats, "vents", 50f);
        FluxSkillEffect.ACTIVE_VENTING_DISABLED.apply(stats, "overrides", 0f);

        assertEquals(0f, stats.getVentRateMult().getModifiedValue(), 1e-6f);
    }

    @Test
    void theLineReadsAsVanillaWordsIt() {
        assertEquals("Prevents the use of active venting.", FluxSkillEffect.ACTIVE_VENTING_DISABLED.description(0f).plain());
    }
}
