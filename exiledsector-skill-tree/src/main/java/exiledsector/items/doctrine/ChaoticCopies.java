package exiledsector.items.doctrine;

import exiledsector.items.Item;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.skills.shiptree.NodeReplacements;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class ChaoticCopies {

    private ChaoticCopies() {
    }

    static boolean copiesNotables(Item item) {
        return item instanceof Subroutine && RadiusUniques.copiesNotables(item);
    }

    static DoctrineLayer layerFor(ShipSkillData data, SkillNode socket, Item chaotic, DoctrineLayer.Stamp stamp) {
        SubroutineRadius.Footprint footprint = SubroutineRadius.footprint(chaotic, socket.getId());
        if (footprint == null) {
            return DoctrineLayer.empty(data);
        }
        Set<String> radiusNodeIds = new TreeSet<>(SkillTree.radii().nodeIdsWithin(footprint.centreNodeId(), footprint.size()));
        List<SkillNode> copies = new ArrayList<>();
        for (String nodeId : radiusNodeIds) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && node.getType().getTier() == SkillTier.NOTABLE) {
                copies.add(node);
            }
        }
        List<String> sourceIds = sourceIds(data, radiusNodeIds);
        List<String> frozenSourceIds = frozenSourceIds((Subroutine) chaotic, sourceIds);
        int revision = DoctrineRewriter.revision(chaotic.seed());
        Map<String, DoctrineRewrite> rewrites = new LinkedHashMap<>();
        Map<String, String> partners = new LinkedHashMap<>();
        Set<String> copiedTypeIds = new HashSet<>();
        for (SkillNode copy : copies) {
            for (String sourceId : DoctrineRewriter.candidateOrder(chaotic.seed(), copy.getId(), frozenSourceIds, sourceIds)) {
                SkillNode source = SkillTree.get(sourceId);
                SkillType sourceType = source.getType();
                boolean bothAllocated = data.isAllocated(copy.getId()) && data.isAllocated(sourceId);
                if (!partners.containsKey(sourceId) && !copiedTypeIds.contains(sourceType.getId()) && !sourceType.getId().equals(copy.getType().getId())
                        && !bothAllocated) {
                    rewrites.put(copy.getId(), new DoctrineRewrite(copy.getId(), chaotic.definitionId(), revision, copy.resolveBaseType(data),
                            sourceType.withoutAcquisitionCosts(), List.of()));
                    partners.put(copy.getId(), sourceId);
                    partners.put(sourceId, copy.getId());
                    copiedTypeIds.add(sourceType.getId());
                    break;
                }
            }
        }
        return new DoctrineLayer(socket.getId(), null, rewrites, partners, stamp, null);
    }

    private static List<String> frozenSourceIds(Subroutine chaotic, List<String> sourceIds) {
        List<String> frozen = chaotic.frozenDoctrineNodes().copySourceNodeIds();
        if (frozen == null) {
            chaotic.writableFrozenDoctrineNodes().freezeCopySources(sourceIds);
            return sourceIds;
        }
        return frozen.stream().map(NodeReplacements::current).distinct().toList();
    }

    private static List<String> sourceIds(ShipSkillData data, Set<String> radiusNodeIds) {
        List<String> sourceIds = new ArrayList<>();
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            SkillType type = node.getType();
            if (type.getTier() == SkillTier.NOTABLE && !radiusNodeIds.contains(node.getId()) && !type.isChoice()
                    && !NodeGates.isHidden(node, data) && !SkillTypeUnlockStatus.isHidden(type, data)) {
                sourceIds.add(node.getId());
            }
        }
        sourceIds.sort(String::compareTo);
        return sourceIds;
    }
}
