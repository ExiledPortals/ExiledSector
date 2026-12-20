package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.theme.NpcFleetTheme;
import exiledsector.skills.npc.weapon.NpcWeaponTags;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

record NpcThemeLean(Set<String> leanedTags) implements NpcPaletteBias {

    static final int FAVOURED = 1;

    NpcThemeLean {
        leanedTags = Collections.unmodifiableSet(new TreeSet<>(leanedTags));
    }

    static NpcThemeLean of(NpcFleetTheme theme) {
        if (theme == null) {
            return null;
        }
        float topWeight = theme.weaponBias().values().stream().max(Float::compare).orElse(0f);
        if (topWeight <= 0f) {
            return null;
        }
        Set<String> leanedTags = new TreeSet<>();
        theme.weaponBias().forEach((tag, weight) -> {
            if (weight >= topWeight) {
                leanedTags.add(tag);
            }
        });
        return new NpcThemeLean(leanedTags);
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        return weapon != null && NpcWeaponTags.of(weapon).stream().anyMatch(leanedTags::contains) ? FAVOURED : NEUTRAL;
    }
}
