package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.skills.npc.faction.NpcHullTech;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.weapon.NpcWeaponRules;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcBuildaround(String id, List<NpcRequiredNode> nodes, NpcWingRule wings, String personalityId, NpcWeaponRules weaponRules,
                             Map<String, Float> weaponLean, Map<String, Float> treeFocus, List<String> officerSkillIds, NpcTechLevel affinity,
                             Set<HullSize> hullSizes, NpcTechLevel root, int dModCount, Set<String> preferredHullModIds,
                             float criticalStrikeChance, NpcAuraRule auraRule) {

    public static final int ANY_D_MODS = -1;
    public static final int MAX_D_MODS = 5;
    public static final NpcBuildaround NONE = new NpcBuildaround(null, List.of(), NpcWingRule.NONE, null, NpcWeaponRules.NONE, Map.of(), Map.of(),
            List.of(), null, Set.of(), null, ANY_D_MODS, Set.of(), 0f, NpcAuraRule.NONE);

    public NpcBuildaround {
        nodes = List.copyOf(nodes);
        weaponLean = Map.copyOf(weaponLean);
        treeFocus = Map.copyOf(treeFocus);
        officerSkillIds = List.copyOf(officerSkillIds);
        hullSizes = hullSizes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(hullSizes));
        preferredHullModIds = Set.copyOf(preferredHullModIds);
    }

    public boolean isNone() {
        return this == NONE;
    }

    public List<String> nodeTypeIds() {
        return nodes.stream().flatMap(node -> node.typeIds().stream()).toList();
    }

    public NpcTechLevel rootTech(ShipHullSpecAPI hullSpec) {
        return root != null ? root : NpcHullTech.of(hullSpec);
    }

    public boolean takesHullSize(HullSize hullSize) {
        return hullSizes.isEmpty() || hullSizes.contains(hullSize);
    }

    public boolean prefers(NpcPlanHull hull) {
        return hull != null && hull.builtInHullModIds().stream().anyMatch(preferredHullModIds::contains);
    }
}
