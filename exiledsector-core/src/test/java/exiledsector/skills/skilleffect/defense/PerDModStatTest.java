package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerDModStatTest {

    private static final float BASE = 100f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private MutableShipStatsAPI statsWithDMods(int count) {
        String[] dModIds = IntStream.range(0, count).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        game.dMods(dModIds);
        return TestShip.ship().variant(TestVariant.variant().mods(dModIds).build()).build().getMutableStats();
    }

    private static float fromBase(MutableStat stat) {
        stat.setBaseValue(BASE);
        return stat.getModifiedValue();
    }

    private static Function<MutableShipStatsAPI, Float> deploymentPoints() {
        return stats -> stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD).computeEffective(BASE);
    }

    private static float compounded(float percentPerDMod, int dMods) {
        return BASE * (float) Math.pow(1f + percentPerDMod / 100f, dMods);
    }

    static Stream<Arguments> perDModEffects() {
        return Stream.of(
                Arguments.of("deployment points add up for two d-mods", LogisticsSkillEffect.DEPLOYMENT_POINTS_PERCENT_PER_DMOD, -2f, 2,
                        List.of(deploymentPoints()), 96f),
                Arguments.of("deployment points stop adding at five d-mods", LogisticsSkillEffect.DEPLOYMENT_POINTS_PERCENT_PER_DMOD, -2f, 7,
                        List.of(deploymentPoints()), 90f),
                Arguments.of("fuel use and maintenance compound up to five d-mods", LogisticsSkillEffect.FUEL_AND_SUPPLY_USE_MULT_PER_DMOD, -3f, 6,
                        List.<Function<MutableShipStatsAPI, Float>>of(stats -> stats.getFuelUseMod().computeEffective(BASE),
                                stats -> fromBase(stats.getSuppliesPerMonth())), compounded(-3f, 5)),
                Arguments.of("flux dissipation compounds", FluxSkillEffect.FLUX_DISSIPATION_MULT_PER_DMOD, 3f, 2,
                        List.<Function<MutableShipStatsAPI, Float>>of(stats -> fromBase(stats.getFluxDissipation())), compounded(3f, 2)),
                Arguments.of("top speed compounds up to five d-mods", MovementSkillEffect.TOP_SPEED_MULT_PER_DMOD, 2f, 7,
                        List.<Function<MutableShipStatsAPI, Float>>of(stats -> fromBase(stats.getMaxSpeed())), compounded(2f, 5)),
                Arguments.of("hull damage taken compounds", DefenseSkillEffect.HULL_DAMAGE_TAKEN_MULT_PER_DMOD, -10f, 2,
                        List.<Function<MutableShipStatsAPI, Float>>of(stats -> fromBase(stats.getHullDamageTakenMult())), compounded(-10f, 2)),
                Arguments.of("d-mod effects compound", DefenseSkillEffect.DMOD_EFFECT_MULT_PER_DMOD, -10f, 2,
                        List.<Function<MutableShipStatsAPI, Float>>of(stats -> fromBase(stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT))),
                        compounded(-10f, 2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("perDModEffects")
    void eachDModStepsTheStat(String scenario, SkillEffect effect, float magnitude, int dMods, List<Function<MutableShipStatsAPI, Float>> statReaders,
                              float expected) {
        MutableShipStatsAPI stats = statsWithDMods(dMods);

        effect.apply(stats, "mod_id", magnitude);

        for (Function<MutableShipStatsAPI, Float> statReader : statReaders) {
            assertEquals(expected, statReader.apply(stats), 0.001f);
        }
    }
}
