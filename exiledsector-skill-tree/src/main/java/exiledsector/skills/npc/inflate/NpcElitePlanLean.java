package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.weapon.NpcWeaponTags;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

record NpcElitePlanLean(Set<String> leanedTags) implements NpcPaletteBias {

    static final int FAVOURED = 1;

    NpcElitePlanLean {
        leanedTags = Collections.unmodifiableSet(new TreeSet<>(leanedTags));
    }

    static NpcElitePlanLean of(NpcElitePlan elitePlan) {
        if (elitePlan == null) {
            return null;
        }
        float topWeight = elitePlan.weaponBias().values().stream().max(Float::compare).orElse(0f);
        if (topWeight <= 0f) {
            return null;
        }
        Set<String> leanedTags = new TreeSet<>();
        elitePlan.weaponBias().forEach((tag, weight) -> {
            if (weight >= topWeight) {
                leanedTags.add(tag);
            }
        });
        return new NpcElitePlanLean(leanedTags);
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        return weapon != null && NpcWeaponTags.of(weapon).stream().anyMatch(leanedTags::contains) ? FAVOURED : NEUTRAL;
    }
}
