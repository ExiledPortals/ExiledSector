package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import exiledsector.testkit.TestCombat;
import exiledsector.testkit.TestShip;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

final class MixedHitCombat {

    private final TestCombat combat;

    MixedHitCombat(TestCombat combat) {
        this.combat = combat;
        combat.listeners();
    }

    void nextFrame() {
        combat.advance(0.016f);
    }

    MixedHitBlender blender() {
        return MixedHitBlender.ensureInCombat();
    }

    HitDamageRestorer restorer() {
        return SkillEffectSupport.existingEngineListener(HitDamageRestorer.class);
    }

    void report(ShipAPI target, DamageType reportedType) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getType()).thenReturn(reportedType);
        restorer().reportDamageApplied(null, target, result);
    }

    static DamageAPI damage(DamageType type) {
        DamageAPI damage = mock(DamageAPI.class, RETURNS_DEEP_STUBS);
        AtomicReference<DamageType> currentType = new AtomicReference<>(type);
        when(damage.getType()).thenAnswer(call -> currentType.get());
        doAnswer(call -> {
            currentType.set(call.getArgument(0));
            return null;
        }).when(damage).setType(any());
        return damage;
    }

    static DamageAPI trackedDamage(DamageType type, float baseDamage, float emp) {
        DamageAPI damage = damage(type);
        float[] base = {baseDamage};
        float[] flux = {emp};
        when(damage.getBaseDamage()).thenAnswer(call -> base[0]);
        doAnswer(call -> {
            base[0] = call.getArgument(0);
            return null;
        }).when(damage).setDamage(anyFloat());
        when(damage.getFluxComponent()).thenAnswer(call -> flux[0]);
        doAnswer(call -> {
            flux[0] = call.getArgument(0);
            return null;
        }).when(damage).setFluxComponent(anyFloat());
        MutableStat modifier = new MutableStat(1f);
        when(damage.getModifier()).thenReturn(modifier);
        return damage;
    }

    static ShipAPI ship() {
        return TestShip.create();
    }

    static TypeShares mix(DamageType from, DamageType to, float share) {
        float[] amounts = new float[HitConversions.PORTIONS];
        amounts[from.ordinal()] = 1f - share;
        amounts[to.ordinal()] += share;
        return TypeShares.ofAmounts(amounts);
    }
}
