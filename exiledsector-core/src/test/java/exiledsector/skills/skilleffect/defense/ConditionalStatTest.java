package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConditionalStatTest {

    private static final String MOD_ID = "mod_id";
    private static final float TOP_SPEED = 200f;

    private record Condition(Function<MutableShipStatsAPI, ShipAPI> inState, Function<MutableShipStatsAPI, ShipAPI> outOfState) {
    }

    private static ShipAPI movingAt(MutableShipStatsAPI stats, float speed) {
        ShipAPI ship = TestShip.ship().stats(stats).velocity(speed, 0f).build();
        when(ship.getMaxSpeedWithoutBoost()).thenReturn(TOP_SPEED);
        return ship;
    }

    private static ShipAPI withHardFlux(MutableShipStatsAPI stats, float hardFlux) {
        FluxTrackerAPI fluxTracker = mock(FluxTrackerAPI.class);
        when(fluxTracker.getHardFlux()).thenReturn(hardFlux);
        return TestShip.ship().stats(stats).fluxTracker(fluxTracker).build();
    }

    private static final Condition STANDING_STILL = new Condition(stats -> movingAt(stats, 0f), stats -> movingAt(stats, TOP_SPEED));
    private static final Condition AT_TOP_SPEED = new Condition(stats -> movingAt(stats, TOP_SPEED), stats -> movingAt(stats, 0f));
    private static final Condition RETREATING = new Condition(stats -> TestShip.ship().stats(stats).retreating().build(),
            stats -> TestShip.ship().stats(stats).build());
    private static final Condition NO_HARD_FLUX = new Condition(stats -> withHardFlux(stats, 0f), stats -> withHardFlux(stats, 40f));

    private static List<Function<MutableShipStatsAPI, MutableStat>> damageTaken() {
        return List.of(MutableShipStatsAPI::getHullDamageTakenMult, MutableShipStatsAPI::getArmorDamageTakenMult,
                MutableShipStatsAPI::getShieldDamageTakenMult);
    }

    static Stream<Arguments> conditionalStats() {
        return Stream.of(
                Arguments.of(FluxSkillEffect.FLUX_DISSIPATION_WITHOUT_HARD_FLUX_PERCENT, NO_HARD_FLUX, 15f,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getFluxDissipation)),
                Arguments.of(ShieldSkillEffect.SHIELD_UPKEEP_AT_LOW_SPEED_PERCENT, STANDING_STILL, -35f,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getShieldUpkeepMult)),
                Arguments.of(DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_AT_LOW_SPEED_MULT, STANDING_STILL, -15f,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getArmorDamageTakenMult)),
                Arguments.of(MovementSkillEffect.TIMEFLOW_AT_TOP_SPEED_PERCENT, AT_TOP_SPEED, 4f,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getTimeMult)),
                Arguments.of(MovementSkillEffect.TOP_SPEED_WHILE_RETREATING_PERCENT, RETREATING, 30f,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getMaxSpeed)),
                Arguments.of(DefenseSkillEffect.DAMAGE_TAKEN_WHILE_RETREATING_MULT, RETREATING, -30f, damageTaken()));
    }

    private static float percentOn(MutableStat stat) {
        MutableStat.StatMod percent = stat.getPercentStatMod(MOD_ID);
        return percent == null ? 0f : percent.getValue();
    }

    private static float multPercentOn(MutableStat stat) {
        MutableStat.StatMod mult = stat.getMultMods().get(MOD_ID);
        return mult == null ? 0f : (mult.getValue() - 1f) * 100f;
    }

    private static float changeOn(SkillEffect effect, MutableStat stat) {
        return effect.isMultiplicative() ? multPercentOn(stat) : percentOn(stat);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conditionalStats")
    void theStatChangesOnlyWhileTheConditionHolds(SkillEffect effect, Condition condition, float magnitude,
                                                  List<Function<MutableShipStatsAPI, MutableStat>> statReaders) {
        MutableShipStatsAPI stats = TestStats.create();
        assertTrue(effect.advancesInCombat());

        effect.advanceInCombat(condition.inState().apply(stats), MOD_ID, magnitude);
        for (Function<MutableShipStatsAPI, MutableStat> statReader : statReaders) {
            assertEquals(magnitude, changeOn(effect, statReader.apply(stats)), 1e-4f);
        }

        effect.advanceInCombat(condition.outOfState().apply(stats), MOD_ID, magnitude);
        for (Function<MutableShipStatsAPI, MutableStat> statReader : statReaders) {
            assertEquals(0f, changeOn(effect, statReader.apply(stats)), 1e-4f);
        }
    }

    @Test
    void lessDamageTakenSourcesCompoundInsteadOfSumming() {
        MutableShipStatsAPI stats = TestStats.create();

        DefenseSkillEffect.DAMAGE_TAKEN_MULT.apply(stats, "decree", -15f);
        DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_AT_LOW_SPEED_MULT.advanceInCombat(STANDING_STILL.inState().apply(stats), "holdTheLine", -15f);
        DefenseSkillEffect.DAMAGE_TAKEN_WHILE_RETREATING_MULT.advanceInCombat(RETREATING.inState().apply(stats), "cutAndRun", -15f);

        assertEquals(0.85f * 0.85f * 0.85f, stats.getArmorDamageTakenMult().getModifiedValue(), 1e-4f);
        assertEquals(0.7225f, stats.getHullDamageTakenMult().getModifiedValue(), 1e-4f);
        assertEquals(0.7225f, stats.getShieldDamageTakenMult().getModifiedValue(), 1e-4f);
        assertTrue(stats.getArmorDamageTakenMult().getPercentMods().isEmpty());
    }
}
