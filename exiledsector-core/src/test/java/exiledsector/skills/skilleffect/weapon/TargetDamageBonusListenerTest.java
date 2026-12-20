package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class TargetDamageBonusListenerTest {

    private static final float PERCENT = 10f;
    private static final String ANY_TARGET_KEY = "test_anyTargetBonusPercent";
    private static final float HUNTER_TOP_SPEED = 120f;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.dMods("degraded_engines");
        game.hullMod("heavyarmor");
    }

    private static final class AnyTargetBonusListener extends TargetDamageBonusListener {

        AnyTargetBonusListener(ShipAPI ownerShip) {
            super(ownerShip, "test_anyTargetBonus_", ANY_TARGET_KEY);
        }

        @Override
        protected boolean qualifies(ShipAPI target) {
            return true;
        }
    }

    private record TargetCondition(Function<Float, TargetDamageBonusListener> listener, List<Supplier<ShipAPI>> qualifying,
                                   List<Supplier<ShipAPI>> notQualifying) {
    }

    private static ShipAPI owner(String damagePercentKey, float percent) {
        return TestShip.ship("hunter").at(0f, 0f).dynamic(damagePercentKey, percent).build();
    }

    private static ShipAPI enemy(String id, String... hullMods) {
        return TestShip.ship(id).enemy().mods(hullMods).build();
    }

    private static ShipAPI enemyAt(float x) {
        return TestShip.ship("enemy_" + x).enemy().at(x, 0f).build();
    }

    private static ShipAPI helplessEnemy(boolean overloaded, boolean venting, boolean flamedOut) {
        ShipAPI ship = enemy("helpless");
        when(ship.getFluxTracker().isOverloaded()).thenReturn(overloaded);
        when(ship.getFluxTracker().isVenting()).thenReturn(venting);
        when(ship.getEngineController().isFlamedOut()).thenReturn(flamedOut);
        return ship;
    }

    private static ShipAPI withTopSpeed(ShipAPI ship, float topSpeed) {
        when(ship.getMaxSpeed()).thenReturn(topSpeed);
        return ship;
    }

    private static ShipAPI flamedOutFasterEnemy() {
        ShipAPI ship = withTopSpeed(enemy("flamed out"), HUNTER_TOP_SPEED * 2f);
        when(ship.getEngineController().isFlamedOut()).thenReturn(true);
        return ship;
    }

    private static ShipAPI timeDilatedFasterEnemy() {
        ShipAPI ship = withTopSpeed(enemy("dilated"), HUNTER_TOP_SPEED * 1.5f);
        ship.getMutableStats().getTimeMult().setBaseValue(0.5f);
        return ship;
    }

    private static ShipAPI automatedTaggedHull() {
        return TestShip.ship("modded drone").enemy().variant(TestVariant.of(TestHullSpec.hullSpec().tags(HullMods.AUTOMATED).build())).build();
    }

    private static ShipAPI enemyFighter() {
        return TestShip.fighter().id("fighter").enemy().build();
    }

    static Stream<Arguments> targetConditions() {
        return Stream.of(
                Arguments.of("automated ships", new TargetCondition(
                        percent -> new AutomatedShipDamageListener(owner(AutomatedShipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.of(() -> enemy("remnant", HullMods.AUTOMATED), TargetDamageBonusListenerTest::automatedTaggedHull),
                        List.of(() -> enemy("crewed")))),
                Arguments.of("crewed ships", new TargetCondition(
                        percent -> new CrewedShipDamageListener(owner(CrewedShipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.of(() -> enemy("onslaught")),
                        List.of(() -> enemy("drone", HullMods.AUTOMATED)))),
                Arguments.of("distant targets", new TargetCondition(
                        percent -> new DistantTargetDamageListener(owner(DistantTargetDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.of(() -> enemyAt(DistantTargetDamageListener.MIN_DISTANCE + 50f)),
                        List.of(() -> enemyAt(DistantTargetDamageListener.MIN_DISTANCE - 50f)))),
                Arguments.of("helpless ships", new TargetCondition(
                        percent -> new HelplessShipDamageListener(owner(HelplessShipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.of(() -> helplessEnemy(true, false, false), () -> helplessEnemy(false, true, false),
                                () -> helplessEnemy(false, false, true)),
                        List.of(() -> helplessEnemy(false, false, false)))),
                Arguments.of("pristine ships", new TargetCondition(
                        percent -> new PristineShipDamageListener(owner(PristineShipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.of(() -> enemy("pristine", "heavyarmor")),
                        List.of(() -> enemy("scarred", "heavyarmor", "degraded_engines"), TargetDamageBonusListenerTest::enemyFighter))),
                Arguments.of("slower ships", new TargetCondition(
                        percent -> new SlowerShipDamageListener(withTopSpeed(owner(SlowerShipDamageListener.DAMAGE_PERCENT_KEY, percent),
                                HUNTER_TOP_SPEED)),
                        List.of(() -> withTopSpeed(enemy("prey"), HUNTER_TOP_SPEED * 0.5f), TargetDamageBonusListenerTest::flamedOutFasterEnemy,
                                TargetDamageBonusListenerTest::timeDilatedFasterEnemy),
                        List.of(() -> withTopSpeed(enemy("faster"), HUNTER_TOP_SPEED * 1.5f), () -> withTopSpeed(enemy("equal"), HUNTER_TOP_SPEED),
                                () -> withTopSpeed(enemyFighter(), HUNTER_TOP_SPEED * 0.5f)))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("targetConditions")
    void onlyTargetsMeetingTheConditionTakeTheBonus(String condition, TargetCondition targets) {
        TargetDamageBonusListener listener = targets.listener().apply(PERCENT);

        for (Supplier<ShipAPI> qualifying : targets.qualifying()) {
            DamageAPI hit = damage();
            String modId = listener.modifyDamageDealt(null, qualifying.get(), hit, new Vector2f(), false);
            assertNotNull(modId);
            verify(hit.getModifier()).modifyPercent(modId, PERCENT);
        }
        for (Supplier<ShipAPI> notQualifying : targets.notQualifying()) {
            DamageAPI hit = damage();
            assertNull(listener.modifyDamageDealt(null, notQualifying.get(), hit, new Vector2f(), false));
            verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
        }
    }

    @Test
    void aQualifyingHitAddsThePercentUnderTheOwnersModId() {
        DamageAPI hit = damage();

        String modId = new AnyTargetBonusListener(owner(ANY_TARGET_KEY, PERCENT)).modifyDamageDealt(null, enemy("target"), hit, new Vector2f(), false);

        assertEquals("test_anyTargetBonus_hunter", modId);
        verify(hit.getModifier()).modifyPercent(modId, PERCENT);
    }

    @Test
    void alliesNeutralsAndNonShipsGetNoBonus() {
        AnyTargetBonusListener listener = new AnyTargetBonusListener(owner(ANY_TARGET_KEY, PERCENT));
        DamageAPI hit = damage();

        assertNull(listener.modifyDamageDealt(null, TestShip.ship("ally").owner(0).build(), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, TestShip.ship("neutral").owner(100).build(), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, null, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void aShipWithoutTheEffectLeavesTheHitAlone() {
        DamageAPI hit = damage();

        assertNull(new AnyTargetBonusListener(owner(ANY_TARGET_KEY, 0f)).modifyDamageDealt(null, enemy("target"), hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void pristineChecksEachTargetsDModsOnlyOnce() {
        PristineShipDamageListener listener = new PristineShipDamageListener(owner(PristineShipDamageListener.DAMAGE_PERCENT_KEY, PERCENT));
        ShipAPI pristine = enemy("pristine", "heavyarmor");

        listener.modifyDamageDealt(null, pristine, damage(), new Vector2f(), false);
        listener.modifyDamageDealt(null, pristine, damage(), new Vector2f(), true);

        verify(pristine.getVariant(), times(1)).getHullMods();
    }
}
