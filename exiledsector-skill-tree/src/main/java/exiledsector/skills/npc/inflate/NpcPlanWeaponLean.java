package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;

record NpcPlanWeaponLean(NpcElitePlan plan) implements NpcPaletteBias {

    static NpcPlanWeaponLean of(NpcElitePlan plan) {
        return plan == null || plan.weaponWeights().isEmpty() ? null : new NpcPlanWeaponLean(plan);
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        return weapon == null ? NEUTRAL : Math.round(plan.weaponWeight(weapon.getWeaponId()));
    }
}
