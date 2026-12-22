package exiledsector.skills.npc.plan;

import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.List;
import java.util.Map;

public record NpcBuildaround(String id, List<NpcRequiredNode> nodes, List<String> wingIds, String personalityId, NpcWeaponRules weaponRules,
                             Map<String, Float> weaponLean, Map<String, Float> treeFocus) {

    public NpcBuildaround {
        nodes = List.copyOf(nodes);
        wingIds = wingIds == null ? List.of() : List.copyOf(wingIds);
        weaponRules = weaponRules == null ? NpcWeaponRules.NONE : weaponRules;
        weaponLean = weaponLean == null ? Map.of() : Map.copyOf(weaponLean);
        treeFocus = treeFocus == null ? Map.of() : Map.copyOf(treeFocus);
    }

    public static NpcBuildaround ofNodes(String id, List<String> nodeTypeIds, NpcWeaponRules weaponRules) {
        return new NpcBuildaround(id, nodeTypeIds.stream().map(NpcRequiredNode::always).toList(), List.of(), null, weaponRules, Map.of(), Map.of());
    }

    public List<String> nodeTypeIds() {
        return nodes.stream().map(NpcRequiredNode::typeId).toList();
    }
}
