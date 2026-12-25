package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.DamageType;

import static exiledsector.skills.skilleffect.damage.HitConversions.EMP;
import static exiledsector.skills.skilleffect.damage.HitConversions.portionOf;

public final class DamageMix {

    private final float[] amounts;
    private final float totalDamage;
    private final float beamHardFluxPercent;

    DamageMix(float[] amounts, float beamHardFluxPercent) {
        this.amounts = amounts.clone();
        this.beamHardFluxPercent = beamHardFluxPercent;
        float damageSum = 0f;
        for (int portion = 0; portion < EMP; portion++) {
            damageSum += this.amounts[portion];
        }
        this.totalDamage = damageSum;
    }

    public float damage(DamageType type) {
        return amounts[portionOf(type)];
    }

    public float emp() {
        return amounts[EMP];
    }

    public float totalDamage() {
        return totalDamage;
    }

    public float beamHardFluxPercent() {
        return beamHardFluxPercent;
    }

    public float share(DamageType type) {
        return totalDamage > 0f ? damage(type) / totalDamage : 0f;
    }
}
