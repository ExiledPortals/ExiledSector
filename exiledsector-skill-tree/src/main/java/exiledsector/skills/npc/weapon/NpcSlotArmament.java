package exiledsector.skills.npc.weapon;

import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Set;

public record NpcSlotArmament(Set<NpcWeaponFamily> groups, Set<NpcWeaponFamily> pressureGroups, Set<NpcWeaponFamily> finisherGroups,
                              float minAnchor, float maxAnchor) {

    public NpcSlotArmament {
        groups = Set.copyOf(groups);
        pressureGroups = Set.copyOf(pressureGroups);
        finisherGroups = Set.copyOf(finisherGroups);
    }

    public NpcSlotArmament withoutDamageNeeds() {
        return new NpcSlotArmament(groups, Set.of(), Set.of(), minAnchor, maxAnchor);
    }

    public boolean admits(NpcWeaponFamily family) {
        return family == null || groups.contains(family);
    }

    float anchorWithinBand(float anchor) {
        return Math.max(minAnchor, Math.min(maxAnchor, anchor));
    }
}
