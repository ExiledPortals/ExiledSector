package exiledsector.skills.npc.weapon;

import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Set;

public record NpcSlotArmament(Set<NpcWeaponFamily> groups, Set<NpcWeaponFamily> pressureGroups, Set<NpcWeaponFamily> finisherGroups,
                              float minAnchor, float maxAnchor, NpcWeaponRules weaponRules) {

    public NpcSlotArmament {
        groups = Set.copyOf(groups);
        pressureGroups = Set.copyOf(pressureGroups);
        finisherGroups = Set.copyOf(finisherGroups);
        weaponRules = weaponRules == null ? NpcWeaponRules.NONE : weaponRules;
    }

    public NpcSlotArmament(Set<NpcWeaponFamily> groups, Set<NpcWeaponFamily> pressureGroups, Set<NpcWeaponFamily> finisherGroups,
                           float minAnchor, float maxAnchor) {
        this(groups, pressureGroups, finisherGroups, minAnchor, maxAnchor, NpcWeaponRules.NONE);
    }

    public NpcSlotArmament withoutDamageNeeds() {
        return new NpcSlotArmament(groups, Set.of(), Set.of(), minAnchor, maxAnchor, weaponRules);
    }

    public boolean admits(NpcWeaponFamily family) {
        return family == null || groups.contains(family);
    }

    float anchorWithinBand(float anchor) {
        return Math.max(minAnchor, Math.min(maxAnchor, anchor));
    }
}
