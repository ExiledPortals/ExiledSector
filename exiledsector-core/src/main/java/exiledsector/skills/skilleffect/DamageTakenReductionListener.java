package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import org.lwjgl.util.vector.Vector2f;

public abstract class DamageTakenReductionListener extends ShipCombatListener implements DamageTakenModifier {

    private final String reductionPercentKey;

    protected DamageTakenReductionListener(ShipAPI ownerShip, String modIdPrefix, String reductionPercentKey) {
        super(ownerShip, modIdPrefix);
        this.reductionPercentKey = reductionPercentKey;
    }

    protected abstract boolean isReducedHit(Object param, DamageAPI damage, boolean shieldHit);

    protected float reductionPercent(Object param, float magnitude) {
        return magnitude;
    }

    @Override
    public final String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target != ownerShip) {
            return null;
        }
        float magnitude = magnitude(reductionPercentKey);
        if (magnitude <= 0f || !isReducedHit(param, damage, shieldHit)) {
            return null;
        }
        float percent = reductionPercent(param, magnitude);
        if (percent <= 0f) {
            return null;
        }
        damage.getModifier().modifyMult(modId, SkillEffectSupport.reductionMult(percent));
        return modId;
    }
}
