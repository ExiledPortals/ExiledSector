package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.DamageType;

import static exiledsector.skills.skilleffect.damage.HitConversions.EMP;
import static exiledsector.skills.skilleffect.damage.HitConversions.portionOf;

public abstract class DamageShaping {

    private static final DamageType[] DAMAGE_TYPES = DamageType.values();

    final HitConversions conversions = new HitConversions();
    final HitScaling scaling = new HitScaling();

    DamageShaping() {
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
}
