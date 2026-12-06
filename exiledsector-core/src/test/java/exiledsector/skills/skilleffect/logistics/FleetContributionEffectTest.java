package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FleetContributionEffectTest {

    private static final float MAGNITUDE = 7f;

    static Stream<LogisticsSkillEffect> contributionEffects() {
        return Arrays.stream(LogisticsSkillEffect.values()).filter(effect -> effect.backing() instanceof FleetContributionEffect);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("contributionEffects")
    void theEffectStoresItsMagnitudeOnTheShipForTheFleetCalculation(LogisticsSkillEffect effect) {
        MutableShipStatsAPI stats = TestStats.create();
        String contributionKey = ((FleetContributionEffect) effect.backing()).contributionKey();

        effect.apply(stats, "mod_id", MAGNITUDE);

        assertEquals(MAGNITUDE, stats.getDynamic().getMod(contributionKey).getFlatBonus());
        assertFalse(effect.supportsTemporaryGating());
    }
}
