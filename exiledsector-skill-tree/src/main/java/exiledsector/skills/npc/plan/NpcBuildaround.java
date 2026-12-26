package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcBuildaround(String id, List<NpcRequiredNode> nodes, List<String> wingIds, String personalityId, NpcWeaponRules weaponRules,
                             Map<String, Float> weaponLean, Map<String, Float> treeFocus, List<String> officerSkillIds, String affinityTag,
                             Set<HullSize> hullSizes, String rootTag, WingRole wingRole) {

    public NpcBuildaround {
        nodes = List.copyOf(nodes);
        wingIds = wingIds == null ? List.of() : List.copyOf(wingIds);
        weaponRules = weaponRules == null ? NpcWeaponRules.NONE : weaponRules;
        weaponLean = weaponLean == null ? Map.of() : Map.copyOf(weaponLean);
        treeFocus = treeFocus == null ? Map.of() : Map.copyOf(treeFocus);
        officerSkillIds = officerSkillIds == null ? List.of() : List.copyOf(officerSkillIds);
        hullSizes = hullSizes == null || hullSizes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(hullSizes));
    }

    public NpcBuildaround(String id, List<NpcRequiredNode> nodes, List<String> wingIds, String personalityId, NpcWeaponRules weaponRules,
                          Map<String, Float> weaponLean, Map<String, Float> treeFocus, List<String> officerSkillIds, String affinityTag,
                          Set<HullSize> hullSizes, String rootTag) {
        this(id, nodes, wingIds, personalityId, weaponRules, weaponLean, treeFocus, officerSkillIds, affinityTag, hullSizes, rootTag, null);
    }

    public NpcBuildaround(String id, List<NpcRequiredNode> nodes, List<String> wingIds, String personalityId, NpcWeaponRules weaponRules,
                          Map<String, Float> weaponLean, Map<String, Float> treeFocus, List<String> officerSkillIds, String affinityTag) {
        this(id, nodes, wingIds, personalityId, weaponRules, weaponLean, treeFocus, officerSkillIds, affinityTag, Set.of(), null);
    }

    public NpcBuildaround(String id, List<NpcRequiredNode> nodes, List<String> wingIds, String personalityId, NpcWeaponRules weaponRules,
                          Map<String, Float> weaponLean, Map<String, Float> treeFocus) {
        this(id, nodes, wingIds, personalityId, weaponRules, weaponLean, treeFocus, List.of(), null);
    }

    public static NpcBuildaround ofNodes(String id, List<String> nodeTypeIds, NpcWeaponRules weaponRules) {
        return new NpcBuildaround(id, nodeTypeIds.stream().map(NpcRequiredNode::always).toList(), List.of(), null, weaponRules, Map.of(), Map.of());
    }

    public List<String> nodeTypeIds() {
        return nodes.stream().flatMap(node -> node.typeIds().stream()).toList();
    }

    public boolean takesHullSize(HullSize hullSize) {
        return hullSizes.isEmpty() || hullSizes.contains(hullSize);
    }
}
