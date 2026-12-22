package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

record NpcSlotLean(NpcSlotBuild slot) implements NpcPaletteBias {

    static final int MAIN_GROUP = 6;
    static final int COMPLEMENT_GROUP = 3;

    static NpcSlotLean of(NpcSlotBuild slot) {
        return slot == null ? null : new NpcSlotLean(slot);
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        if (weapon == null || NpcArmamentRules.isPointDefense(weapon)) {
            return NEUTRAL;
        }
        NpcWeaponFamily family = NpcWeaponProfiles.familyOf(weapon.getWeaponId());
        if (family == slot.mainGroup()) {
            return MAIN_GROUP;
        }
        return family != null && slot.complementGroups().contains(family) ? COMPLEMENT_GROUP : NEUTRAL;
    }
}
