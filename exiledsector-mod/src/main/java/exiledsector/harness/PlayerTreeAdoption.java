package exiledsector.harness;

import exiledsector.effectsource.ShipTreeSync;
import exiledsector.items.drop.NpcItems;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.record.NpcTreeTag;

import java.util.ArrayList;
import java.util.List;

record PlayerTreeAdoption(ShipSkillData playerTree, List<String> grantedNodeIds, List<String> skippedGrantIds, List<String> droppedAnchorIds,
                          List<String> releasedNodeIds) {

    PlayerTreeAdoption {
        grantedNodeIds = List.copyOf(grantedNodeIds);
        skippedGrantIds = List.copyOf(skippedGrantIds);
        droppedAnchorIds = List.copyOf(droppedAnchorIds);
        releasedNodeIds = List.copyOf(releasedNodeIds);
    }

    static PlayerTreeAdoption of(String npcTreeTag, List<String> grantNodeIds) {
        ShipSkillData playerTree = NpcTreeTag.decode(npcTreeTag);
        if (playerTree == null) {
            return null;
        }
        playerTree.clearNpcBuild();
        playerTree.unlockSkillTree();
        List<String> droppedAnchorIds = new ArrayList<>();
        playerTree.getSocketedItems().forEach((socketId, itemId) -> {
            if (NpcItems.isNpcId(itemId)) {
                droppedAnchorIds.add(itemId);
            }
        });
        List<String> releasedNodeIds = droppedAnchorIds.isEmpty() ? List.of() : ShipTreeSync.dropNpcAnchors(playerTree);
        List<String> grantedNodeIds = new ArrayList<>();
        List<String> skippedGrantIds = new ArrayList<>();
        boolean rooted = StartingRoots.resolveId(playerTree) != null;
        for (String grantNodeId : grantNodeIds) {
            SkillNode node = SkillTree.get(grantNodeId);
            if (playerTree.isAllocated(grantNodeId)) {
                continue;
            }
            if (!rooted || node == null || !ShipTrees.isFleetGrantable(node)) {
                skippedGrantIds.add(grantNodeId);
                continue;
            }
            ShipTrees.allocateFleetGrant(playerTree, node);
            grantedNodeIds.add(grantNodeId);
        }
        return new PlayerTreeAdoption(playerTree, grantedNodeIds, skippedGrantIds, droppedAnchorIds, releasedNodeIds);
    }
}
