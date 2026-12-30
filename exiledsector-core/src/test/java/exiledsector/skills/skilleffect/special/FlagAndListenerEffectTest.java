package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.FlagEffect;
import exiledsector.skills.skilleffect.ListenerEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FlagAndListenerEffectTest {

    /*
     * @sps backing.families
     * @what Collect the matching effects from each participating enum in declaration order.
     * @params included - Selects a non-null backing for the contract under test.
     * @sideEffects none
     * @returns One argument row per nonempty family, containing its name and matching effects.
     */
    private static Stream<Arguments> families(Predicate<EffectBacking> included) {
        return SkillEffectNames.families().flatMap(family -> {
            List<BackedSkillEffect> effects = Arrays.stream(family)
                    .filter(BackedSkillEffect.class::isInstance)
                    .map(BackedSkillEffect.class::cast)
                    .filter(effect -> effect.backing() != null && included.test(effect.backing()))
                    .toList();
            return effects.isEmpty() ? Stream.empty() : Stream.of(Arguments.of(family.getClass().getComponentType().getSimpleName(), effects));
        });
    }

    /*
     * @sps backing.flags
     * @what Select effects that store a flag, including flags with a listener.
     * @params none
     * @sideEffects none
     * @returns Flag effects grouped by enum.
     */
    static Stream<Arguments> flagEffects() {
        return families(FlagEffect.class::isInstance);
    }

    /*
     * @sps backing.listeners
     * @what Select flags and listener effects that declare a listener type.
     * @params none
     * @sideEffects none
     * @returns Listener-bearing effects grouped by enum.
     */
    static Stream<Arguments> listenerEffects() {
        return families(backing -> backing.listenerType() != null && (backing instanceof ListenerEffect<?> || backing instanceof FlagEffect));
    }

    /*
     * @sps backing.flag-contract
     * @what Check that zero magnitude still sets each flag to one and that flags cannot be gated.
     * @params family - Enum name for failure reports.
     * @params effects - Flag-backed effects in this family.
     * @sideEffects Opens and closes a test combat per flag and applies it to fresh stats.
     * @throws AssertionError - Any effect violates the flag contract.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("flagEffects")
    void flagsAreSetEvenAtZeroMagnitude(String family, List<BackedSkillEffect> effects) {
        assertAll(family, effects.stream().map(effect -> () -> assertAll(effect.name(), () -> {
            try (TestGame game = TestGame.openInCombat()) {
                game.combat().listeners();
                MutableShipStatsAPI stats = TestStats.create();
                effect.apply(stats, "mod_id", 0f);

                assertEquals(1f, stats.getDynamic().getMod(((FlagEffect) effect.backing()).flagKey()).getFlatBonus());
                assertFalse(effect.supportsTemporaryGating());
            }
        })));
    }

    /*
     * @sps backing.listener-contract
     * @what Check that each effect attaches one instance of its declared listener after ship creation.
     * @params family - Enum name for failure reports.
     * @params effects - Listener-bearing effects in this family.
     * @sideEffects Opens and closes a fresh combat, listener manager and test ship for each effect.
     * @throws AssertionError - Any listener count differs from one.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("listenerEffects")
    void eachEffectAttachesItsDeclaredListener(String family, List<BackedSkillEffect> effects) {
        assertAll(family, effects.stream().map(effect -> () -> assertAll(effect.name(), () -> {
            try (TestGame game = TestGame.openInCombat()) {
                game.combat().listeners();
                ShipAPI ship = TestShip.ship().build();
                Class<?> listenerType = effect.backing().listenerType();
                effect.applyAfterShipCreation(ship, "mod_id", 0f);

                assertEquals(1, ship.getListeners(listenerType).size());
            }
        })));
    }
}
