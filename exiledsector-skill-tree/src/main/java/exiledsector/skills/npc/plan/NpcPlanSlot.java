package exiledsector.skills.npc.plan;

import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcSlotArmament;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public record NpcPlanSlot(String id, NpcPlanHulls hulls, NpcPlanShare share, NpcWeaponFamily mainGroup, Set<NpcWeaponFamily> complementGroups,
                          NpcPlanRange range, String roleId, String jobId, Set<NpcWeaponFamily> pressureGroups, Set<NpcWeaponFamily> spikeGroups,
                          Set<NpcWeaponFamily> finisherGroups, Map<String, Float> treeFocus, Map<String, Float> officerSkills,
                          float safetyOverridesChance, float convertedHangarChance) {

    public NpcPlanSlot {
        complementGroups = Set.copyOf(complementGroups);
        pressureGroups = Set.copyOf(pressureGroups);
        spikeGroups = Set.copyOf(spikeGroups);
        finisherGroups = Set.copyOf(finisherGroups);
        treeFocus = Map.copyOf(treeFocus);
        officerSkills = Map.copyOf(officerSkills);
    }

    public boolean admits(NpcPlanHull hull) {
        return hulls.admits(hull, mainGroup);
    }

    public Set<NpcWeaponFamily> groups() {
        Set<NpcWeaponFamily> groups = EnumSet.of(mainGroup);
        groups.addAll(complementGroups);
        return Collections.unmodifiableSet(groups);
    }

    public Set<NpcWeaponFamily> focusFamilies(NpcBuildIdentity weaponFocus) {
        NpcBuildIdentity.Frame frame = weaponFocus.frame();
        if (mainGroup == NpcWeaponFamily.STRIKECRAFT && frame == NpcBuildIdentity.Frame.GUNSHIP) {
            return weaponFocus.focusFamilies();
        }
        Set<NpcWeaponFamily> focusFamilies = EnumSet.of(mainGroup);
        if (frame != NpcBuildIdentity.Frame.GUNSHIP) {
            focusFamilies.add(NpcWeaponFamily.STRIKECRAFT);
        }
        if (mainGroup == NpcWeaponFamily.STRIKECRAFT && frame == NpcBuildIdentity.Frame.BATTLECARRIER) {
            weaponFocus.focusFamilies().stream().filter(complementGroups::contains).forEach(focusFamilies::add);
        }
        return Collections.unmodifiableSet(focusFamilies);
    }

    public NpcSlotArmament armament() {
        return new NpcSlotArmament(groups(), pressureGroups, finisherGroups, range.minAnchor(), range.maxAnchor());
    }
}
