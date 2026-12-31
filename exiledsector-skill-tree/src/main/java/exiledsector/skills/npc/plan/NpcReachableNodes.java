package exiledsector.skills.npc.plan;

import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;

import java.util.List;

final class NpcReachableNodes {

    private NpcReachableNodes() {
    }

    static List<SkillNode> of(String typeId) {
        return SkillTree.topology().sortedById().stream().filter(node -> isOfOpenVolume(node, typeId) && lockingGateTag(node) == null).toList();
    }

    static String lockingGateTag(String typeId) {
        for (SkillNode node : SkillTree.topology().sortedById()) {
            String gateTag = isOfOpenVolume(node, typeId) ? lockingGateTag(node) : null;
            if (gateTag != null) {
                return gateTag;
            }
        }
        return null;
    }

    static boolean inCoreVolume(SkillNode node) {
        return node.getVolume() == null || SkillTags.CORE_VOLUME.equals(node.getVolume());
    }

    static boolean lockedWormhole(SkillType type) {
        return type.getTier().isWormhole() && SkillTypeUnlockStatus.lockedFor(null).test(type);
    }

    private static boolean isOfOpenVolume(SkillNode node, String typeId) {
        return node.getType().getId().equals(typeId) && (inCoreVolume(node) || volumeOpens(node.getVolume()));
    }

    private static boolean volumeOpens(String volume) {
        String definitionId = WormholeAnchorDefinitions.definitionIdFor(volume);
        return definitionId != null && WormholeAnchorDefinitions.volumeActive(definitionId);
    }

    private static String lockingGateTag(SkillNode node) {
        String gateTag = NodeGates.lockingGateTag(node, null);
        if (gateTag != null || inCoreVolume(node)) {
            return gateTag;
        }
        String exitId = WormholeAnchorDefinitions.exitNodeId(WormholeAnchorDefinitions.definitionIdFor(node.getVolume()));
        return exitId == null ? null : NodeGates.lockingGateTag(SkillTree.get(exitId), null);
    }
}
