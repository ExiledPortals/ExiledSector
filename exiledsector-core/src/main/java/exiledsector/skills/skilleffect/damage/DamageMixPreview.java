package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.DamageType;

import static exiledsector.skills.skilleffect.damage.HitConversions.EMP;
import static exiledsector.skills.skilleffect.damage.HitConversions.PORTIONS;
import static exiledsector.skills.skilleffect.damage.HitConversions.portionOf;

public final class DamageMixPreview extends DamageShaping {

    private static final DamageType[] DAMAGE_TYPES = DamageType.values();
    private static final float FULL_PERCENT = 100f;

    private final float[] basePortions = new float[PORTIONS];
    private float beamHardFluxPercent;

    public DamageMixPreview(DamageType type, float damage, float emp) {
        basePortions[portionOf(type)] = damage;
        basePortions[EMP] = emp;
    }

    public void addBeamHardFlux(float percent) {
        beamHardFluxPercent += percent;
    }

    public DamageMix mix(float genericPool, float damageMult) {
        float[] converted = conversions.applyTo(basePortions);
        float[] amounts = new float[PORTIONS];
        for (DamageType type : DAMAGE_TYPES) {
            int portion = portionOf(type);
            amounts[portion] = converted[portion] * damageMult * scaling.factor(portion, genericPool);
        }
        amounts[EMP] = converted[EMP] * scaling.factor(EMP, genericPool);
        return new DamageMix(amounts, Math.max(0f, Math.min(beamHardFluxPercent, FULL_PERCENT)));
    }
}
