package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.CombatGate;
import exiledsector.skills.skilleffect.weapon.TargetDamageBonusListener;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StrikecraftTargetDamageBonusTest {

    private static final float PERCENT = 8f;
    private static final int PLAYER_SIDE = 0;
    private static final int ENEMY_SIDE = 1;

    private static ShipAPI ship(int owner, boolean fighter, float minCrew, float hullLevel) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getOwner()).thenReturn(owner);
        when(ship.isFighter()).thenReturn(fighter);
        when(ship.getHullSpec().getMinCrew()).thenReturn(minCrew);
        when(ship.getHullLevel()).thenReturn(hullLevel);
        return ship;
    }

    private static ShipAPI enemy(boolean fighter, float minCrew, float hullLevel) {
        return ship(ENEMY_SIDE, fighter, minCrew, hullLevel);
    }

    private static ShipAPI fighter() {
        return ship(PLAYER_SIDE, true, 1f, 1f);
    }

    private static ShipAPI carrier(String damagePercentKey, float percent) {
        ShipAPI carrier = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(carrier.getMutableStats().getDynamic().getValue(damagePercentKey, 0f)).thenReturn(percent);
        return carrier;
    }

    static Stream<Arguments> strikecraftTargetBonuses() {
        return Stream.of(
                Arguments.of("enemy drones",
                        (Function<Float, TargetDamageBonusListener>) percent -> new DroneDamageListener(fighter(),
                                carrier(DroneDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.<Supplier<ShipAPI>>of(() -> enemy(true, 0f, 1f)),
                        List.<Supplier<ShipAPI>>of(() -> enemy(true, 1f, 1f), () -> enemy(false, 0f, 1f))),
                Arguments.of("damaged enemy ships",
                        (Function<Float, TargetDamageBonusListener>) percent -> new DamagedShipDamageListener(fighter(),
                                carrier(DamagedShipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        List.<Supplier<ShipAPI>>of(() -> enemy(false, 1f, 0.3f)),
                        List.<Supplier<ShipAPI>>of(() -> enemy(false, 1f, CombatGate.LOW_HULL_LEVEL), () -> enemy(true, 1f, 0.1f))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strikecraftTargetBonuses")
    void onlyQualifyingTargetsTakeTheCarriersBonus(String targets, Function<Float, TargetDamageBonusListener> listenerWith,
                                                   List<Supplier<ShipAPI>> qualifying, List<Supplier<ShipAPI>> notQualifying) {
        TargetDamageBonusListener listener = listenerWith.apply(PERCENT);

        for (Supplier<ShipAPI> target : qualifying) {
            DamageAPI hit = damage();
            String modId = listener.modifyDamageDealt(null, target.get(), hit, new Vector2f(), false);
            assertNotNull(modId);
            verify(hit.getModifier()).modifyPercent(modId, PERCENT);
        }
        for (Supplier<ShipAPI> target : notQualifying) {
            DamageAPI hit = damage();
            assertNull(listener.modifyDamageDealt(null, target.get(), hit, new Vector2f(), false));
            verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
        }
    }
}
