package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcBuildaroundNeeds;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcLayerBalance;
import exiledsector.skills.npc.plan.NpcRequiredNode.Taking;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.Stream;

public final class NpcHullNodes {

    private static final float FULL_COVERAGE = 360f;
    private static final NpcTreeCache<String> NEAREST_ALTERNATIVE = new NpcTreeCache<>();
    private static final NpcTreeCache<NpcDefenceLayer> MAIN_LAYER = new NpcTreeCache<>();

    private NpcHullNodes() {
    }

    public static List<NpcRequiredNode> required(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return withArcCopies(listed(buildaround, hullSpec, Taking.REQUIRED), hullSpec);
    }

    public static List<String> requiredTypeIds(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return typeIdsOf(required(buildaround, hullSpec));
    }

    public static List<NpcRequiredNode> listed(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Taking taking) {
        return buildaround.nodes().stream().filter(node -> node.taking() == taking).map(node -> resolved(node, buildaround, hullSpec))
                .filter(node -> appliesTo(node, hullSpec) && (!node.neverTurnsHullsAway() || NpcNodeFit.hullTakes(node, hullSpec))).toList();
    }

    static NpcBuildaroundNeeds roll(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Predicate<NpcRoleFact> shipHolds, Random random) {
        List<NpcRequiredNode> held = new ArrayList<>(listed(buildaround, hullSpec, Taking.REQUIRED));
        held.addAll(rolled(buildaround, hullSpec, Taking.SOMETIMES, shipHolds, random));
        held.addAll(rolled(buildaround, hullSpec, Taking.CONDITIONAL, shipHolds, random));
        List<NpcRequiredNode> needed = withArcCopies(held, hullSpec);
        List<NpcRequiredNode> optional = rolled(buildaround, hullSpec, Taking.OPTIONAL, shipHolds, random);
        List<String> integratedTypeIds = Stream.concat(needed.stream(), optional.stream()).filter(NpcRequiredNode::integrated)
                .map(NpcRequiredNode::typeId).distinct().toList();
        return new NpcBuildaroundNeeds(typeIdsOf(needed), integratedTypeIds, buildaround.affinity(),
                alternativeTypeIdsByTypeId(buildaround, hullSpec), typeIdsOf(optional), followedLayer(buildaround, hullSpec));
    }

    private static List<NpcRequiredNode> rolled(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Taking taking, Predicate<NpcRoleFact> shipHolds,
                                                Random random) {
        return listed(buildaround, hullSpec, taking).stream().filter(node -> node.rolls(shipHolds, random)).toList();
    }

    private static List<String> typeIdsOf(List<NpcRequiredNode> nodes) {
        return nodes.stream().map(NpcRequiredNode::typeId).toList();
    }

    private static boolean appliesTo(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        return node.appliesTo(hullSpec.getHullSize()) && (node.hullLayer() == null || node.hullLayer() == mainLayer(hullSpec));
    }

    static NpcDefenceLayer followedLayer(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return buildaround.nodes().stream().allMatch(node -> node.hullLayer() == null) ? null : mainLayer(hullSpec);
    }

    private static NpcDefenceLayer mainLayer(ShipHullSpecAPI hullSpec) {
        return MAIN_LAYER.valueOf(hullSpec.getHullId(), () -> NpcLayerBalance.mainLayer(hullSpec));
    }

    static Map<String, List<String>> alternativeTypeIdsByTypeId(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        Map<String, List<String>> alternativesByTypeId = new LinkedHashMap<>();
        for (NpcRequiredNode node : buildaround.nodes()) {
            if (!node.alternativeTypeIds().isEmpty()) {
                String chosenTypeId = resolved(node, buildaround, hullSpec).typeId();
                alternativesByTypeId.put(chosenTypeId, node.typeIds().stream().filter(typeId -> !typeId.equals(chosenTypeId)).toList());
            }
        }
        return alternativesByTypeId;
    }

    private static NpcRequiredNode resolved(NpcRequiredNode node, NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        if (node.alternativeTypeIds().isEmpty()) {
            return node;
        }
        NpcTechLevel rootTech = buildaround.rootTech(hullSpec);
        String key = String.join("|", node.typeIds()) + "|" + node.integrated() + "|" + hullSpec.getHullId() + "|" + rootTech;
        return node.resolvedTo(NEAREST_ALTERNATIVE.valueOf(key, () -> nearestTypeId(node, rootTech, hullSpec)));
    }

    private static String nearestTypeId(NpcRequiredNode node, NpcTechLevel rootTech, ShipHullSpecAPI hullSpec) {
        String nearestTypeId = null;
        int fewestNodes = NpcRequiredTreePath.UNREACHABLE;
        for (String typeId : node.typeIds()) {
            if (!NpcNodeFit.hullTakes(node.resolvedTo(typeId), hullSpec)) {
                continue;
            }
            int nodesNeeded = NpcRequiredTreePath.nodesNeeded(List.of(typeId), rootTech);
            if (nearestTypeId == null || nodesNeeded < fewestNodes) {
                nearestTypeId = typeId;
                fewestNodes = nodesNeeded;
            }
        }
        return nearestTypeId == null ? node.typeId() : nearestTypeId;
    }

    private static List<NpcRequiredNode> withArcCopies(List<NpcRequiredNode> nodes, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> copied = new ArrayList<>();
        float shieldArc = frontShieldArc(hullSpec);
        for (NpcRequiredNode node : nodes) {
            if (!node.hasArcTarget()) {
                copied.add(node);
                continue;
            }
            float arcPerNode = flatArcOf(node.typeId(), hullSpec);
            int nodesInTree = NpcReachableNodes.of(node.typeId()).size();
            for (int copy = 0; copy < nodesInTree && arcPerNode > 0f && shieldArc < node.arcTarget(); copy++) {
                copied.add(node);
                shieldArc += arcPerNode;
            }
        }
        return copied;
    }

    private static float frontShieldArc(ShipHullSpecAPI hullSpec) {
        ShieldSpecAPI shield = hullSpec.getShieldSpec();
        return shield == null || hullSpec.getShieldType() != ShieldType.FRONT ? FULL_COVERAGE : shield.getArc();
    }

    private static float flatArcOf(String typeId, ShipHullSpecAPI hullSpec) {
        SkillType type = SkillTree.getType(typeId);
        float arc = 0f;
        for (SkillTypeEffect typeEffect : type == null ? List.<SkillTypeEffect>of() : type.effectsFor(hullSpec.getHullSize(), false)) {
            arc += typeEffect.effect() == ShieldSkillEffect.SHIELD_ARC_FLAT ? typeEffect.magnitude() : 0f;
        }
        return arc;
    }
}
