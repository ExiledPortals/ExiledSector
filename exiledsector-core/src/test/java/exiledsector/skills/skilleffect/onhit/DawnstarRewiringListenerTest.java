package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class DawnstarRewiringListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private CombatEngineAPI engine;

    @BeforeEach
    void setUp() {
        engine = game.engine();
        game.combat().listeners();
    }

    private static WeaponAPI weapon(String id, boolean beam, boolean burst) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(id);
        when(weapon.isBeam()).thenReturn(beam);
        when(weapon.isBurstBeam()).thenReturn(burst);
        return weapon;
    }

    private static ShipAPI ship(int owner, String modeHullMod, List<WeaponAPI> weapons) {
        TestShip builder = TestShip.ship().owner(owner).dynamic(DawnstarRewiringListener.BONUS_PERCENT_KEY, 100f);
        if (modeHullMod != null) {
            builder.mods(modeHullMod);
        }
        ShipAPI ship = builder.build();
        when(ship.getAllWeapons()).thenReturn(weapons);
        return ship;
    }

    private static WeaponAPI firingBeamAt(ShipAPI target) {
        WeaponAPI weapon = weapon("hil", true, false);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getBrightness()).thenReturn(1f);
        when(beam.getDamageTarget()).thenReturn(target);
        when(beam.getRayEndPrevFrame()).thenReturn(new Vector2f(10f, 0f));
        when(weapon.getBeams()).thenReturn(List.of(beam));
        return weapon;
    }

    @Test
    void onlyContinuousBeamsOtherThanDawnstarAndDaythornEmittersAreRewired() {
        assertTrue(DawnstarRewiringListener.isRewired(weapon("hil", true, false)));
        assertFalse(DawnstarRewiringListener.isRewired(weapon("phasebeam", true, true)));
        assertFalse(DawnstarRewiringListener.isRewired(weapon("heavymauler", false, false)));
        for (String id : DawnstarRewiringListener.IX_PARTICLE_BEAM_IDS) {
            assertFalse(DawnstarRewiringListener.isRewired(weapon(id, true, false)));
        }
    }

    @Test
    void bonusesScaleWithTheMagnitudePercent() {
        assertEquals(DawnstarRewiringListener.PROTON_DAMAGE, DawnstarRewiringListener.scaled(DawnstarRewiringListener.PROTON_DAMAGE, 100f), 1e-4f);
        assertEquals(DawnstarRewiringListener.ELECTRON_EMP * 1.5f, DawnstarRewiringListener.scaled(DawnstarRewiringListener.ELECTRON_EMP, 150f), 1e-4f);
    }

    @Test
    void shieldHitsNeedARaisedShieldFacingThePoint() {
        ShipAPI target = mock(ShipAPI.class);
        ShieldAPI shield = mock(ShieldAPI.class);
        Vector2f point = new Vector2f();
        when(target.getShield()).thenReturn(shield);
        when(shield.isOn()).thenReturn(true);
        when(shield.isWithinArc(point)).thenReturn(true);
        assertTrue(DawnstarRewiringListener.isShieldHit(target, point));
        when(shield.isWithinArc(point)).thenReturn(false);
        assertFalse(DawnstarRewiringListener.isShieldHit(target, point));
    }

    @Test
    void protonModePulsesHighExplosiveDamageOncePerSecondOfFiring() {
        ShipAPI target = ship(1, null, List.of());
        ShipAPI owner = ship(0, "ix_dawnstar_proton", List.of(firingBeamAt(target)));
        DawnstarRewiringListener listener = new DawnstarRewiringListener(owner);

        listener.advance(0.6f);
        verify(engine, never()).applyDamage(any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
        listener.advance(0.6f);
        listener.advance(1f);

        verify(engine, times(2)).applyDamage(eq(target), any(), eq(DawnstarRewiringListener.PROTON_DAMAGE), eq(DamageType.HIGH_EXPLOSIVE), eq(0f), eq(false), eq(false), eq(owner));
    }

    @Test
    void nothingHappensWithoutADawnstarMode() {
        ShipAPI target = ship(1, null, List.of());
        DawnstarRewiringListener listener = new DawnstarRewiringListener(ship(0, null, List.of(firingBeamAt(target))));

        listener.advance(5f);

        verify(engine, never()).applyDamage(any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any());
    }
}
