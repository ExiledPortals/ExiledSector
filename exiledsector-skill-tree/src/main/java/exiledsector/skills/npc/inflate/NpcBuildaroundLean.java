package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import exiledsector.skills.npc.weapon.NpcWeaponTags;

import java.util.Map;
import java.util.Set;

record NpcBuildaroundLean(NpcWeaponRules weaponRules, Map<String, Float> weaponLean) implements NpcPaletteBias {

    static final int WANTED = 8;
    static final int CAPPED = -8;
    static final int LEAN_PER_WEIGHT = 2;

    static NpcBuildaroundLean of(NpcSlotBuild slotBuild) {
        NpcBuildaround buildaround = slotBuild == null ? NpcBuildaround.NONE : slotBuild.buildaround();
        boolean leansNowhere = buildaround.weaponRules().isEmpty() && buildaround.weaponLean().isEmpty();
        return leansNowhere ? null : new NpcBuildaroundLean(buildaround.weaponRules(), buildaround.weaponLean());
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        if (weapon == null) {
            return NEUTRAL;
        }
        int preference = NEUTRAL;
        for (NpcWeaponRule rule : weaponRules.rules()) {
            float match = rule.property().match(weapon);
            if (rule.minimum() && match > 0f) {
                preference += Math.round(WANTED * match);
            } else if (!rule.minimum() && match > 0f) {
                preference += Math.round(CAPPED * match);
            }
        }
        if (!weaponLean.isEmpty()) {
            Set<String> weaponTags = NpcWeaponTags.of(weapon);
            for (Map.Entry<String, Float> lean : weaponLean.entrySet()) {
                if (weaponTags.contains(lean.getKey())) {
                    preference += Math.round(LEAN_PER_WEIGHT * lean.getValue());
                }
            }
        }
        return preference;
    }
}
