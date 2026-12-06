package exiledsector.charts.officer.scar;

import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScarChallengePickTest {

    @Test
    void aChallengeLossPicksAnyEligibleScarAtRandom() {
        List<ScarRow> rows = List.of(ScarFixtures.row("overloaded", ScarDetector.OVERLOADS, 1f),
                ScarFixtures.row("flux_pinned", ScarDetector.HIGH_FLUX_SECONDS, 20f),
                ScarFixtures.row("unshielded_only", ScarDetector.OVERLOADS, 1f,
                        new ScarRow.Effect(HullFeature.NO_SHIELDS, ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_PERCENT, -3f)),
                ScarFixtures.fallback());
        Random random = new Random(7L);
        Set<String> picked = new HashSet<>();
        for (int roll = 0; roll < 200; roll++) {
            picked.add(ScarChallengePick.pick(rows, Map.of(), ScarFixtures.SHIELDED_WARSHIP, random));
        }
        assertEquals(Set.of("overloaded", "flux_pinned"), picked);
    }

    @Test
    void aCappedScarIsNeverPicked() {
        List<ScarRow> rows = List.of(ScarFixtures.row("overloaded", ScarDetector.OVERLOADS, 1f),
                ScarFixtures.row("flux_pinned", ScarDetector.HIGH_FLUX_SECONDS, 20f), ScarFixtures.fallback());
        Map<String, Integer> capped = Map.of("overloaded", ScarTable.STACK_CAP);
        Random random = new Random(3L);
        for (int roll = 0; roll < 20; roll++) {
            assertEquals("flux_pinned", ScarChallengePick.pick(rows, capped, ScarFixtures.SHIELDED_WARSHIP, random));
        }
    }

    @Test
    void withNoEligibleScarOrNoFlagshipItTakesTheFallback() {
        List<ScarRow> rows = List.of(ScarFixtures.row("overloaded", ScarDetector.OVERLOADS, 1f), ScarFixtures.fallback());
        assertEquals(ScarTable.FALLBACK_SCAR_ID, ScarChallengePick.pick(rows, Map.of("overloaded", ScarTable.STACK_CAP),
                ScarFixtures.SHIELDED_WARSHIP, new Random(1L)));
        assertEquals(ScarTable.FALLBACK_SCAR_ID, ScarChallengePick.pick(Map.of(), null, new Random(1L)));
    }
}
