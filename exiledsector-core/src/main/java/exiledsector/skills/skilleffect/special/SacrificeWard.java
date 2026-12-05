package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.TimedGrantListener;

final class SacrificeWard extends TimedGrantListener<SacrificeWard.Grant> {

    static final String MOD_ID = "exiledSector_sacrificeWard";

    record Grant(float damageTakenPercent) {
    }

    private float appliedPercent;

    SacrificeWard(ShipAPI wardedShip) {
        super(wardedShip);
    }

    static SacrificeWard refresh(ShipAPI ally, float damageTakenPercent, float seconds) {
        SacrificeWard ward = SkillEffectSupport.ensureListener(ally, SacrificeWard.class, SacrificeWard::new);
        ward.grant(new Grant(damageTakenPercent), seconds);
        return ward;
    }

    float appliedPercent() {
        return appliedPercent;
    }

    @Override
    protected void grantsChanged() {
        if (grants().isEmpty()) {
            StatTarget.DAMAGE_TAKEN.remove(grantedShip.getMutableStats(), MOD_ID);
            appliedPercent = 0f;
            return;
        }
        applyStrongest();
    }

    private void applyStrongest() {
        float strongest = 0f;
        for (Grant grant : grants()) {
            if (Math.abs(grant.damageTakenPercent()) > Math.abs(strongest)) {
                strongest = grant.damageTakenPercent();
            }
        }
        if (strongest != appliedPercent) {
            appliedPercent = strongest;
            StatTarget.DAMAGE_TAKEN.apply(grantedShip.getMutableStats(), MOD_ID, StatMode.MULT, strongest);
        }
    }
}
