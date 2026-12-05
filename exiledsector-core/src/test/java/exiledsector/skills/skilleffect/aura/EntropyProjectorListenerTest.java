package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.EmpArcEntityAPI.EmpArcParams;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EntropyProjectorListenerTest {

    private static final float FRAME_SECONDS = 0.02f;

    private final List<Object> gridShips = new ArrayList<>();
    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();
    private CombatEngineAPI engine;
    private EmpArcEntityAPI spawnedArc;

    @BeforeEach
    void setUp() {
        engine = combat.engine();
        combat.shipGridOver(gridShips);
        spawnedArc = mock(EmpArcEntityAPI.class);
        when(engine.spawnEmpArc(any(), any(), any(), any(), any(), anyFloat(), anyFloat(), anyFloat(), any(), anyFloat(), any(), any(),
                any(EmpArcParams.class))).thenReturn(spawnedArc);
    }

    private static ShipAPI projector(float arcs) {
        return projector(arcs, 0f);
    }

    private static ShipAPI projector(float arcs, float chainChance) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getMutableStats().getDynamic().getValue(EntropyProjectorListener.CHAIN_CHANCE_KEY, 0f)).thenReturn(chainChance);
        when(ship.getOwner()).thenReturn(0);
        when(ship.getLocation()).thenReturn(new Vector2f());
        when(ship.isAlive()).thenReturn(true);
        when(ship.isHulk()).thenReturn(false);
        when(ship.isPhased()).thenReturn(false);
        when(ship.getMutableStats().getDynamic().getValue(EntropyProjectorListener.ARC_COUNT_KEY, 0f)).thenReturn(arcs);
        return ship;
    }

    private ShipAPI enemyAt(float x) {
        ShipAPI enemy = mock(ShipAPI.class);
        when(enemy.getOwner()).thenReturn(1);
        when(enemy.getLocation()).thenReturn(new Vector2f(x, 0f));
        when(enemy.isAlive()).thenReturn(true);
        when(enemy.getCollisionClass()).thenReturn(CollisionClass.SHIP);
        gridShips.add(enemy);
        return enemy;
    }

    private static void advanceFrames(EntropyProjectorListener listener, int frames) {
        for (int frame = 0; frame < frames; frame++) {
            listener.advance(FRAME_SECONDS);
        }
    }

    private void verifyStrikes(ShipAPI source, ShipAPI from, ShipAPI target, int strikes, float energy, float emp, Color fringe) {
        verify(engine, times(strikes)).spawnEmpArc(eq(source), any(Vector2f.class), eq(from), eq(target), eq(DamageType.ENERGY), eq(energy), eq(emp),
                anyFloat(), any(), eq(100f), eq(fringe), eq(Color.white), any(EmpArcParams.class));
    }

    private void verifyArcs(ShipAPI source, ShipAPI target, int arcs) {
        verifyStrikes(source, source, target, arcs, EntropyProjectorListener.ENERGY_DAMAGE, EntropyProjectorListener.EMP_DAMAGE,
                EntropyProjectorArcs.ADAPTIVE_FRINGE);
    }

    private void verifyChains(ShipAPI source, ShipAPI struck, ShipAPI next, int chains) {
        verifyStrikes(source, struck, next, chains, EntropyProjectorListener.ENERGY_DAMAGE, EntropyProjectorListener.EMP_DAMAGE,
                EntropyProjectorArcs.ABYSSAL_FRINGE);
    }

    private void verifyHullSparks(ShipAPI ship, int sparks, Color fringe) {
        verify(engine, times(sparks)).spawnEmpArcPierceShields(eq(ship), any(Vector2f.class), eq(ship), eq(ship), eq(DamageType.ENERGY), eq(0f), eq(0f),
                anyFloat(), isNull(), anyFloat(), eq(fringe), eq(Color.white));
    }

    @Test
    void firesOneStrikePerFrameAtTheNearestEnemyOnceCharged() {
        ShipAPI ship = projector(3f);
        ShipAPI farther = enemyAt(800f);
        ShipAPI nearest = enemyAt(400f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(9f);
        verifyArcs(ship, nearest, 0);

        listener.advance(1f);
        verifyArcs(ship, nearest, 1);

        advanceFrames(listener, 2);
        verifyArcs(ship, nearest, 3);
        verifyArcs(ship, farther, 0);
        assertEquals(0f, listener.chargedSeconds(), 0.001f);

        advanceFrames(listener, 5);
        verifyArcs(ship, nearest, 3);
    }

    @Test
    void eachStrikeIsAWideSingleFlickerArc() {
        ShipAPI ship = projector(1f);
        enemyAt(400f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(EntropyProjectorListener.CHARGE_SECONDS);

        verify(spawnedArc).setCoreWidthOverride(50f);
        verify(spawnedArc).setSingleFlickerMode(true);
    }

    @Test
    void theFirstStrikeFlashesAndTheHullCracklesUntilTheVolleyEnds() {
        ShipAPI ship = projector(2f);
        enemyAt(400f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(EntropyProjectorListener.CHARGE_SECONDS);
        advanceFrames(listener, 1);

        verify(engine).addHitParticle(any(Vector2f.class), any(Vector2f.class), eq(40f), eq(1f), eq(0.2f), eq(Color.white));
        verify(engine).addHitParticle(any(Vector2f.class), any(Vector2f.class), eq(100f), eq(2f), eq(0.2f), eq(EntropyProjectorArcs.ADAPTIVE_FRINGE));
        verifyHullSparks(ship, EntropyProjectorListener.SPARKS_PER_CRACKLE, EntropyProjectorArcs.ADAPTIVE_FRINGE);
    }

    @Test
    void aChargedProjectorWithNothingInRangeCracklesEveryHalfSecond() {
        ShipAPI ship = projector(2f, 20f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(EntropyProjectorListener.CHARGE_SECONDS);
        verifyHullSparks(ship, EntropyProjectorListener.SPARKS_PER_CRACKLE, EntropyProjectorArcs.ABYSSAL_FRINGE);

        listener.advance(EntropyProjectorListener.CHARGED_SPARK_SECONDS * 0.5f);
        verifyHullSparks(ship, EntropyProjectorListener.SPARKS_PER_CRACKLE, EntropyProjectorArcs.ABYSSAL_FRINGE);

        listener.advance(EntropyProjectorListener.CHARGED_SPARK_SECONDS * 0.5f);
        verifyHullSparks(ship, 2 * EntropyProjectorListener.SPARKS_PER_CRACKLE, EntropyProjectorArcs.ABYSSAL_FRINGE);
    }

    @Test
    void holdsTheChargeWhilePhasedOrWithNoEnemyInRange() {
        ShipAPI ship = projector(2f);
        ShipAPI distant = enemyAt(EntropyProjectorListener.BASE_RANGE + 500f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(12f);
        verifyArcs(ship, distant, 0);
        assertEquals(EntropyProjectorListener.CHARGE_SECONDS, listener.chargedSeconds(), 0.001f);

        ShipAPI close = enemyAt(300f);
        when(ship.isPhased()).thenReturn(true);
        listener.advance(1f);
        verifyArcs(ship, close, 0);

        when(ship.isPhased()).thenReturn(false);
        listener.advance(EntropyProjectorListener.TARGET_SEARCH_SECONDS);
        advanceFrames(listener, 1);
        verifyArcs(ship, close, 2);
    }

    @Test
    void aCertainChainCarriesEveryStrikeOnToTheEnemyNearestItsTargetInAbyssalRed() {
        ShipAPI ship = projector(2f, 100f);
        ShipAPI struck = enemyAt(400f);
        ShipAPI nextToStruck = enemyAt(900f);
        ShipAPI behindProjector = enemyAt(-700f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship, new Random(1L));

        listener.advance(EntropyProjectorListener.CHARGE_SECONDS);
        advanceFrames(listener, 1);

        verifyStrikes(ship, ship, struck, 2, EntropyProjectorListener.ENERGY_DAMAGE, EntropyProjectorListener.EMP_DAMAGE,
                EntropyProjectorArcs.ABYSSAL_FRINGE);
        verifyChains(ship, struck, nextToStruck, 2);
        verifyChains(ship, struck, behindProjector, 0);
    }

    @Test
    void withoutChainChanceNoStrikeJumpsOnAndTheArcsStayAdaptiveCyan() {
        ShipAPI ship = projector(2f, 0f);
        ShipAPI struck = enemyAt(400f);
        ShipAPI nextToStruck = enemyAt(900f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship, new Random(1L));

        listener.advance(EntropyProjectorListener.CHARGE_SECONDS);
        advanceFrames(listener, 1);

        verifyArcs(ship, struck, 2);
        verifyStrikes(ship, struck, nextToStruck, 0, EntropyProjectorListener.ENERGY_DAMAGE, EntropyProjectorListener.EMP_DAMAGE,
                EntropyProjectorArcs.ADAPTIVE_FRINGE);
    }

    @Test
    void auraRangeWidensTheSearchAndAuraEffectScalesEachStrikesDamage() {
        ShipAPI ship = projector(1f);
        when(ship.getMutableStats().getDynamic().getValue(AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 0f)).thenReturn(50f);
        when(ship.getMutableStats().getDynamic().getValue(AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 0f)).thenReturn(50f);
        ShipAPI beyondBaseRange = enemyAt(EntropyProjectorListener.BASE_RANGE * 1.4f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(EntropyProjectorListener.CHARGE_SECONDS);

        verifyStrikes(ship, ship, beyondBaseRange, 1, EntropyProjectorListener.ENERGY_DAMAGE * 1.5f, EntropyProjectorListener.EMP_DAMAGE * 1.5f,
                EntropyProjectorArcs.ADAPTIVE_FRINGE);
    }

    @Test
    void doesNothingWithoutArcs() {
        ShipAPI ship = projector(0f);
        ShipAPI close = enemyAt(300f);
        EntropyProjectorListener listener = new EntropyProjectorListener(ship);

        listener.advance(20f);
        verifyArcs(ship, close, 0);
        verifyHullSparks(ship, 0, EntropyProjectorArcs.ADAPTIVE_FRINGE);
    }
}
