package exiledsector.skills.npc.plan;

import exiledsector.skills.npc.identity.NpcWeaponFamily;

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
}
