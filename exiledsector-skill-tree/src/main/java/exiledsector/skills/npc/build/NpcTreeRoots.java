package exiledsector.skills.npc.build;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.faction.NpcTechLevel;

import java.util.List;
import java.util.Random;

public final class NpcTreeRoots {

    private NpcTreeRoots() {
    }

    public static ShipSkillData emptyTree() {
        ShipSkillData shipData = new ShipSkillData();
        shipData.markNpcBuild();
        return shipData;
    }

    public static ShipSkillData rootedTree(SkillNode rootNode, int startingLevel) {
        ShipSkillData shipData = emptyTree();
        if (rootNode == null || !StartingRoots.choose(shipData, rootNode)) {
            return null;
        }
        for (int i = 0; i < startingLevel; i++) {
            shipData.addFreeAllocation();
            shipData.incrementLevel();
        }
        return shipData;
    }

    public static List<SkillNode> startingChoices(NpcTechLevel techLevel) {
        List<SkillNode> roots = SkillTree.topology().sortedById().stream().filter(node -> node.getType().getTier() == SkillTier.ROOT).toList();
        List<SkillNode> techRoots = techLevel == null ? List.of()
                : roots.stream().filter(root -> root.getType().getId().equals(techLevel.rootTypeId())).limit(1).toList();
        return techRoots.isEmpty() ? roots : techRoots;
    }

    static SkillNode choose(NpcTechLevel techLevel, Random random) {
        List<SkillNode> choices = startingChoices(techLevel);
        return choices.isEmpty() ? null : choices.get(random.nextInt(choices.size()));
    }
}
