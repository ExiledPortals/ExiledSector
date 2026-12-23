package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class UniqueWeaponEffectsTest {

    private static final float TOLERANCE = 0.001f;
    private static final float FRAME_SECONDS = 0.05f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private CombatEngineAPI engine;
    private ShipAPI ownerShip;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        ownerShip = TestShip.ship("owner").build();
    }

    private BeamAPI beamAt(Vector2f impact, ShipAPI hitShip) {
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getTo()).thenReturn(impact);
        when(beam.getDamageTarget()).thenReturn(hitShip);
        return beam;
    }

    private WeaponAPI lance(BeamAPI beam) {
        DerivedWeaponStatsAPI derivedStats = mock(DerivedWeaponStatsAPI.class);
        when(derivedStats.getDps()).thenReturn(400f);
        BeamWeaponSpecAPI spec = mock(BeamWeaponSpecAPI.class);
        when(spec.isBeam()).thenReturn(true);
        when(spec.getDerivedStats()).thenReturn(derivedStats);
        when(spec.getChargeupTime()).thenReturn(0.5f);
        when(spec.getBurstDuration()).thenReturn(1f);
        when(spec.getChargedownTime()).thenReturn(1f);
        WeaponAPI lance = mock(WeaponAPI.class);
        when(lance.getId()).thenReturn("sunlance");
        when(lance.getShip()).thenReturn(ownerShip);
        when(lance.getSpec()).thenReturn(spec);
        when(lance.getBeams()).thenReturn(List.of(beam));
        when(lance.getChargeLevel()).thenReturn(1f);
        return lance;
    }

    private static void advanceTo(SolarLanceListener listener, float fromSeconds, float toSeconds) {
        for (float elapsed = fromSeconds; elapsed < toSeconds - TOLERANCE; elapsed += FRAME_SECONDS) {
            listener.advance(FRAME_SECONDS);
        }
    }

    private SolarLanceListener solarLance(WeaponAPI lance, float explosions) {
        WeaponLocalMagnitudes.add(ownerShip, lance.getId(), SolarLanceListener.EXPLOSIONS_KEY, explosions);
        SolarLanceListener listener = new SolarLanceListener(ownerShip, new Random(1));
        listener.track(lance);
        return listener;
    }

    private List<Vector2f> solarExplosionPoints(int expected) {
        ArgumentCaptor<Vector2f> points = ArgumentCaptor.forClass(Vector2f.class);
        verify(engine, times(expected)).spawnProjectile(eq(ownerShip), isNull(), eq(SolarRiftExplosion.MINELAYER_WEAPON_ID), points.capture(),
                anyFloat(), isNull());
        return points.getAllValues();
    }

    private DamagingProjectileAPI needle(String weaponId) {
        WeaponAPI needler = mock(WeaponAPI.class);
        when(needler.getId()).thenReturn(weaponId);
        when(needler.getShip()).thenReturn(ownerShip);
        DamagingProjectileAPI needle = mock(DamagingProjectileAPI.class);
        when(needle.getWeapon()).thenReturn(needler);
        return needle;
    }

    private static WeaponAPI partAt(float x, float y) {
        WeaponAPI part = mock(WeaponAPI.class);
        when(part.getLocation()).thenReturn(new Vector2f(x, y));
        return part;
    }

    private ShipAPI enemyWithParts(WeaponAPI... parts) {
        ShipAPI enemy = TestShip.ship("enemy").enemy().build();
        when(enemy.getAllWeapons()).thenReturn(List.of(parts));
        return enemy;
    }

    private UnlockedWeaponArcListener arcListener(String weaponId, float chancePercent) {
        WeaponLocalMagnitudes.add(ownerShip, weaponId, UnlockedWeaponArcListener.CHANCE_PERCENT_KEY, chancePercent);
        return new UnlockedWeaponArcListener(ownerShip, new Random(1));
    }

    @Test
    void aSunlanceShotStaggersItsExplosionsAcrossTheWholeShotAroundTheImpactPoint() {
        Vector2f impact = new Vector2f(300f, 0f);
        SolarLanceListener listener = solarLance(lance(beamAt(impact, TestShip.ship("enemy").enemy().build())), 3f);

        advanceTo(listener, 0f, 0.4f);
        solarExplosionPoints(0);
        advanceTo(listener, 0.4f, 0.5f);
        solarExplosionPoints(1);
        advanceTo(listener, 0.5f, 1.3f);
        solarExplosionPoints(2);
        advanceTo(listener, 1.3f, 2.5f);

        for (Vector2f point : solarExplosionPoints(3)) {
            assertTrue(Vector2f.sub(point, impact, null).length() <= SolarLanceListener.IMPACT_OFFSET + TOLERANCE);
        }
    }

    @Test
    void aSunlanceBeamThatHitsNoEnemyShipTriggersNothing() {
        SolarLanceListener missing = solarLance(lance(beamAt(new Vector2f(300f, 0f), null)), 3f);
        SolarLanceListener onAlly = solarLance(lance(beamAt(new Vector2f(300f, 0f), TestShip.ship("ally").build())), 3f);

        advanceTo(missing, 0f, 2.5f);
        advanceTo(onAlly, 0f, 2.5f);

        solarExplosionPoints(0);
    }

    @Test
    void eachNewSunlanceShotTriggersItsExplosionsAgain() {
        WeaponAPI lance = lance(beamAt(new Vector2f(300f, 0f), TestShip.ship("enemy").enemy().build()));
        SolarLanceListener listener = solarLance(lance, 3f);

        advanceTo(listener, 0f, 4f);
        solarExplosionPoints(3);

        when(lance.getChargeLevel()).thenReturn(0f);
        listener.advance(FRAME_SECONDS);
        when(lance.getChargeLevel()).thenReturn(1f);
        advanceTo(listener, 0f, 2.5f);
        solarExplosionPoints(6);
    }

    @Test
    void anUnchargedSunlanceTriggersNothing() {
        WeaponAPI lance = lance(beamAt(new Vector2f(300f, 0f), TestShip.ship("enemy").enemy().build()));
        when(lance.getChargeLevel()).thenReturn(0f);
        SolarLanceListener listener = solarLance(lance, 3f);

        advanceTo(listener, 0f, 2.5f);

        solarExplosionPoints(0);
    }

    @Test
    void anIonStormHullHitArcsToTheNearestWeaponForItsEmp() {
        UnlockedWeaponArcListener listener = arcListener("ion_storm", 100f);
        ShipAPI enemy = enemyWithParts(partAt(500f, 0f), partAt(50f, 0f));

        listener.modifyDamageDealt(needle("ion_storm"), enemy, mock(DamageAPI.class), new Vector2f(40f, 0f), false);

        ArgumentCaptor<Vector2f> arcEnd = ArgumentCaptor.forClass(Vector2f.class);
        verify(engine).applyDamage(eq(enemy), arcEnd.capture(), eq(0f), eq(DamageType.ENERGY), eq(UnlockedWeaponArcListener.ARC_EMP),
                eq(true), eq(false), eq(ownerShip));
        assertEquals(50f, arcEnd.getValue().x, TOLERANCE);
    }

    @Test
    void anIonStormArcsNeitherFromShieldHitsNorFromOtherWeapons() {
        UnlockedWeaponArcListener listener = arcListener("ion_storm", 100f);
        ShipAPI enemy = enemyWithParts(partAt(50f, 0f));

        listener.modifyDamageDealt(needle("ion_storm"), enemy, mock(DamageAPI.class), new Vector2f(40f, 0f), true);
        listener.modifyDamageDealt(needle("plain_needler"), enemy, mock(DamageAPI.class), new Vector2f(40f, 0f), false);

        verify(engine, never()).applyDamage(any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
    }

    @Test
    void theUniqueLinesReadAsDesigned() {
        assertEquals("Each shot triggers 3 solar explosions over its duration where the beam hits an enemy ship.",
                UnlockedWeaponModifier.UNLOCKED_WEAPON_SOLAR_EXPLOSIONS_FLAT.description(3f).plain());
        assertEquals("Hits on an enemy ship's armor or hull have a 5% chance to arc to the nearest weapon or engine, dealing 150 EMP damage.",
                UnlockedWeaponModifier.UNLOCKED_WEAPON_HULL_HIT_ARC_CHANCE_PERCENT.description(5f).plain());
        assertEquals("20% less missile top speed.", UnlockedWeaponModifier.UNLOCKED_WEAPON_MISSILE_TOP_SPEED_MULT.description(20f).plain());
        assertEquals("Missiles home in on enemy ships.", UnlockedWeaponModifier.UNLOCKED_WEAPON_HOMING_MISSILES.description(1f).plain());
    }
}
