package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.DamageType;

import static exiledsector.skills.skilleffect.HitConversions.EMP;
import static exiledsector.skills.skilleffect.HitConversions.PORTIONS;
import static exiledsector.skills.skilleffect.HitConversions.portionOf;

public final class DamageMixPreview {

    private static final DamageType[] DAMAGE_TYPES = DamageType.values();
    private static final float FULL_PERCENT = 100f;

    private final float[] basePortions = new float[PORTIONS];
    private final HitConversions conversions = new HitConversions();
    private final HitScaling scaling = new HitScaling();
    private float beamHardFluxPercent;

    public DamageMixPreview(DamageType type, float damage, float emp) {
        basePortions[portionOf(type)] = damage;
        basePortions[EMP] = emp;
    }

    public void convert(DamageType fromType, DamageType toType, float share) {
        for (DamageType type : DAMAGE_TYPES) {
            if (fromType == null || type == fromType) {
                conversions.convert(portionOf(type), portionOf(toType), share);
            }
        }
    }

    public void convertToEmp(DamageType fromType, float share) {
        for (DamageType type : DAMAGE_TYPES) {
            if (fromType == null || type == fromType) {
                conversions.convert(portionOf(type), EMP, share);
            }
        }
    }

    public void gainDamage(DamageType toType, float shareOfDamage) {
        for (DamageType type : DAMAGE_TYPES) {
            conversions.gain(portionOf(type), portionOf(toType), shareOfDamage);
        }
    }

    public void gainEmp(float shareOfDamage) {
        for (DamageType type : DAMAGE_TYPES) {
            conversions.gain(portionOf(type), EMP, shareOfDamage);
        }
    }

    public void increase(DamageType type, float percent) {
        scaling.increase(portionOf(type), percent);
    }

    public void more(DamageType type, float mult) {
        scaling.more(portionOf(type), mult);
    }

    public void increaseEmp(float percent) {
        scaling.increase(EMP, percent);
    }

    public void moreEmp(float mult) {
        scaling.more(EMP, mult);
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
