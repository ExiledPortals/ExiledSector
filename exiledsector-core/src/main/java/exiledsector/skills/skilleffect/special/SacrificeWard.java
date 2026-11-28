package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

import java.util.ArrayList;
import java.util.List;

final class SacrificeWard implements AdvanceableListener {

    static final String MOD_ID = "exiledSector_sacrificeWard";

    private final ShipAPI wardedShip;
    private final List<Grant> grants = new ArrayList<>(2);
    private float appliedPercent;

    SacrificeWard(ShipAPI wardedShip) {
        this.wardedShip = wardedShip;
    }

    static SacrificeWard refresh(ShipAPI ally, float damageTakenPercent, float seconds) {
        SacrificeWard ward = SkillEffectSupport.ensureListener(ally, SacrificeWard.class, SacrificeWard::new);
        ward.grants.add(new Grant(damageTakenPercent, seconds));
        ward.applyStrongest();
        return ward;
    }

    float appliedPercent() {
        return appliedPercent;
    }

    @Override
    public void advance(float amount) {
        boolean expired = false;
        for (Grant grant : grants) {
            grant.remainingSeconds -= amount;
            expired |= grant.remainingSeconds <= 0f;
        }
        if (!expired) {
            return;
        }
        grants.removeIf(grant -> grant.remainingSeconds <= 0f);
        if (grants.isEmpty()) {
            StatTarget.DAMAGE_TAKEN.remove(wardedShip.getMutableStats(), MOD_ID);
            appliedPercent = 0f;
            wardedShip.removeListener(this);
            return;
        }
        applyStrongest();
    }

    private void applyStrongest() {
        float strongest = 0f;
        for (Grant grant : grants) {
            if (Math.abs(grant.damageTakenPercent) > Math.abs(strongest)) {
                strongest = grant.damageTakenPercent;
            }
        }
        if (strongest != appliedPercent) {
            appliedPercent = strongest;
            StatTarget.DAMAGE_TAKEN.apply(wardedShip.getMutableStats(), MOD_ID, StatMode.MULT, strongest);
        }
    }

    private static final class Grant {

        private final float damageTakenPercent;
        private float remainingSeconds;

        private Grant(float damageTakenPercent, float remainingSeconds) {
            this.damageTakenPercent = damageTakenPercent;
            this.remainingSeconds = remainingSeconds;
        }
    }
}
