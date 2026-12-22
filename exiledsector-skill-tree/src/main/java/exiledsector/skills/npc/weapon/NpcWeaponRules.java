package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Collection;
import java.util.List;

public record NpcWeaponRules(List<NpcWeaponRule> rules) {

    public static final NpcWeaponRules NONE = new NpcWeaponRules(List.of());
    private static final float TOLERANCE = 0.001f;

    public NpcWeaponRules {
        rules = List.copyOf(rules);
    }

    public boolean isEmpty() {
        return rules.isEmpty();
    }

    public boolean metBy(Collection<WeaponSpecAPI> fitted) {
        return rules.stream().allMatch(rule -> rule.metBy(fitted));
    }

    public List<NpcWeaponRule> brokenBy(Collection<WeaponSpecAPI> fitted) {
        return rules.stream().filter(rule -> !rule.metBy(fitted)).toList();
    }

    public float shortfall(Collection<WeaponSpecAPI> fitted) {
        float shortfall = 0f;
        for (NpcWeaponRule rule : rules) {
            shortfall += rule.shortfall(fitted);
        }
        return shortfall;
    }

    public boolean wants(WeaponSpecAPI weapon) {
        return rules.stream().anyMatch(rule -> rule.minimum() && rule.property().match(weapon) > 0f);
    }

    public boolean keeps(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        return rules.isEmpty() || shortfall(after) <= shortfall(before) + TOLERANCE;
    }
}
