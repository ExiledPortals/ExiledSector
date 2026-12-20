package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class StrikecraftDeathBurstTest {

    private final List<Object> gridShips = new ArrayList<>();
    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private CombatEngineAPI engine;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        game.combat().shipGridOver(gridShips);
        CombatEntityAPI flare = mock(CombatEntityAPI.class);
        when(flare.getLocation()).thenReturn(new Vector2f());
        when(flare.getVelocity()).thenReturn(new Vector2f());
        when(engine.addLayeredRenderingPlugin(any())).thenReturn(flare);
        game.global().when(Global::getSoundPlayer).thenReturn(mock(SoundPlayerAPI.class));
        SettingsAPI settings = mock(SettingsAPI.class);
        SpriteAPI sprite = mock(SpriteAPI.class);
        when(settings.getSprite(anyString())).thenReturn(sprite);
        when(settings.getSprite(anyString(), anyString())).thenReturn(sprite);
        game.global().when(Global::getSettings).thenReturn(settings);
    }

    static Stream<Arguments> bursts() {
        return Stream.of(
                Arguments.of("cinder", (BiFunction<ShipAPI, ShipAPI, StrikecraftDeathBurst>) CinderBurstListener::new,
                        CinderBurstListener.DAMAGE_KEY, DamageType.FRAGMENTATION, CinderBurstListener.BURST_RADIUS),
                Arguments.of("shroud", (BiFunction<ShipAPI, ShipAPI, StrikecraftDeathBurst>) ShroudBurstListener::new,
                        ShroudBurstListener.DAMAGE_KEY, DamageType.ENERGY, ShroudBurstListener.BURST_RADIUS));
    }

    private static ShipAPI ship(int owner, float x, float collisionRadius) {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getOwner()).thenReturn(owner);
        when(ship.getLocation()).thenReturn(new Vector2f(x, 0f));
        when(ship.getVelocity()).thenReturn(new Vector2f());
        when(ship.getCollisionRadius()).thenReturn(collisionRadius);
        when(ship.getCollisionClass()).thenReturn(CollisionClass.SHIP);
        when(ship.isAlive()).thenReturn(true);
        when(ship.getHitpoints()).thenReturn(100f);
        return ship;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bursts")
    void aLethalHitBurstsOnceOntoEnemiesInRange(String name, BiFunction<ShipAPI, ShipAPI, StrikecraftDeathBurst> factory, String damageKey,
                                                DamageType damageType, float burstRadius) {
        ShipAPI fighter = ship(0, 0f, 10f);
        ShipAPI enemy = ship(1, burstRadius * 0.5f, 20f);
        ShipAPI enemyCapital = ship(1, burstRadius + 250f, 300f);
        ShipAPI distantEnemy = ship(1, burstRadius + 250f, 20f);
        ShipAPI ally = ship(0, burstRadius / 3f, 20f);
        gridShips.addAll(List.of(fighter, enemy, enemyCapital, distantEnemy, ally));
        StrikecraftDeathBurst listener = factory.apply(fighter, TestShip.withDynamic(damageKey, 120f));

        assertFalse(listener.notifyAboutToTakeHullDamage(null, fighter, new Vector2f(), 50f));
        verify(engine, never()).applyDamage(any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());

        listener.notifyAboutToTakeHullDamage(null, fighter, new Vector2f(), 150f);
        listener.notifyAboutToTakeHullDamage(null, fighter, new Vector2f(), 150f);

        verify(engine, times(1)).applyDamage(eq(enemy), any(), eq(120f), eq(damageType), eq(0f), eq(false), eq(false), eq(fighter));
        verify(engine, times(1)).applyDamage(eq(enemyCapital), any(), eq(120f), eq(damageType), eq(0f), eq(false), eq(false), eq(fighter));
        verify(engine, never()).applyDamage(eq(distantEnemy), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        verify(engine, never()).applyDamage(eq(ally), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bursts")
    void aCarrierWithoutTheEffectLeavesNoBurst(String name, BiFunction<ShipAPI, ShipAPI, StrikecraftDeathBurst> factory, String damageKey,
                                               DamageType damageType, float burstRadius) {
        ShipAPI fighter = ship(0, 0f, 10f);
        gridShips.addAll(List.of(fighter, ship(1, burstRadius * 0.5f, 20f)));

        factory.apply(fighter, null).notifyAboutToTakeHullDamage(null, fighter, new Vector2f(), 150f);

        verify(engine, never()).applyDamage(any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        verify(engine, never()).addLayeredRenderingPlugin(any());
    }

    @Test
    void theBurstReachesShipsWhoseEdgeIsInRange() {
        ShipAPI fighter = ship(0, 0f, 10f);
        Vector2f burstPoint = new Vector2f();
        float radius = CinderBurstListener.BURST_RADIUS;

        assertTrue(StrikecraftDeathBurst.caughtInBurst(fighter, ship(1, radius + 50f, 50f + 10f), burstPoint, radius));
        assertFalse(StrikecraftDeathBurst.caughtInBurst(fighter, ship(1, radius + 50f, 50f - 10f), burstPoint, radius));
        assertFalse(StrikecraftDeathBurst.caughtInBurst(fighter, fighter, burstPoint, radius));
    }
}
