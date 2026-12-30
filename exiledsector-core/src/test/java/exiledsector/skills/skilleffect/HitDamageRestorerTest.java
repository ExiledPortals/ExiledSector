package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerManagerAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HitDamageRestorerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private CombatListenerManagerAPI listeners;

    @BeforeEach
    void setUp() {
        listeners = game.combat().listeners();
    }

    private DamageListener registeredRestorer() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(listeners).addListener(captor.capture());
        return (DamageListener) captor.getValue();
    }

    private static DamageAPI trackedDamage(float[] base, float[] emp) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getBaseDamage()).thenAnswer(call -> base[0]);
        doAnswer(call -> base[0] = call.getArgument(0)).when(damage).setDamage(anyFloat());
        when(damage.getFluxComponent()).thenAnswer(call -> emp[0]);
        doAnswer(call -> emp[0] = call.getArgument(0)).when(damage).setFluxComponent(anyFloat());
        return damage;
    }

    @Test
    void anotherModsChangeBetweenTwoOfOurEditsIsKept() {
        float[] base = {100f};
        float[] emp = {0f};
        DamageAPI damage = trackedDamage(base, emp);
        ShipAPI target = mock(ShipAPI.class);

        HitDamageRestorer.scaleDamageForThisHit(damage, 2f, target);
        HitDamageRestorer restorer = (HitDamageRestorer) registeredRestorer();
        damage.setDamage(base[0] * 0.5f);
        HitDamageRestorer.scaleDamageForThisHit(damage, 1.5f, target);
        restorer.reportDamageApplied(null, target, null);

        assertEquals(50f, base[0], 1e-3f);
        assertEquals(0f, emp[0], 1e-3f);
    }

    @Test
    void aHitAnotherModDealsToTheSameTargetMidHitUndoesOnlyItsOwnChanges() {
        float[] outerBase = {100f};
        DamageAPI outer = trackedDamage(outerBase, new float[] {0f});
        float[] nestedBase = {60f};
        DamageAPI nested = trackedDamage(nestedBase, new float[] {0f});
        ShipAPI target = mock(ShipAPI.class);

        HitDamageRestorer.scaleDamageForThisHit(outer, 0.5f, target);
        HitDamageRestorer restorer = (HitDamageRestorer) registeredRestorer();
        restorer.hitStarted(outer, target);
        restorer.hitStarted(nested, target);
        HitDamageRestorer.scaleDamageForThisHit(nested, 0.5f, target);

        assertEquals(50f, outerBase[0]);
        restorer.reportDamageApplied(null, target, null);
        assertEquals(60f, nestedBase[0]);
        assertEquals(50f, outerBase[0]);

        restorer.reportDamageApplied(null, target, null);
        assertEquals(100f, outerBase[0]);
    }
}
