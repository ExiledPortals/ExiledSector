package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import exiledsector.skills.skilleffect.damage.HitDamageRestorer;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BeamEmpListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private CombatListenerManagerAPI listeners;

    @BeforeEach
    void setUp() {
        listeners = game.combat().listeners();
    }

    private static ShipAPI ship(int owner, float empPercent) {
        return TestShip.ship().owner(owner).dynamic(BeamEmpListener.EMP_PERCENT_KEY, empPercent).build();
    }

    private static DamageAPI beamDamage(float baseDamage, float emp) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getType()).thenReturn(DamageType.ENERGY);
        when(damage.getBaseDamage()).thenReturn(baseDamage);
        when(damage.getFluxComponent()).thenReturn(emp);
        return damage;
    }

    @Test
    void beamHitsOnArmorAndHullAddEmpFromTheirBaseDamageForThatHitOnly() {
        ShipAPI target = ship(1, 0f);
        DamageAPI damage = beamDamage(200f, 10f);

        assertNull(new BeamEmpListener(ship(0, 8f)).modifyDamageDealt(mock(BeamAPI.class), target, damage, new Vector2f(), false));

        verify(damage).setFluxComponent(26f);
        listeners.getListeners(HitDamageRestorer.class).get(0).reportDamageApplied(null, target, mock(ApplyDamageResultAPI.class));
        verify(damage).setFluxComponent(10f);
    }

    @Test
    void shieldHitsProjectilesAndAlliesGetNoExtraEmp() {
        BeamEmpListener listener = new BeamEmpListener(ship(0, 8f));
        DamageAPI damage = beamDamage(200f, 0f);

        listener.modifyDamageDealt(mock(BeamAPI.class), ship(1, 0f), damage, new Vector2f(), true);
        listener.modifyDamageDealt(mock(DamagingProjectileAPI.class), ship(1, 0f), damage, new Vector2f(), false);
        listener.modifyDamageDealt(mock(BeamAPI.class), ship(0, 0f), damage, new Vector2f(), false);

        verify(damage, never()).setFluxComponent(anyFloat());
    }
}
