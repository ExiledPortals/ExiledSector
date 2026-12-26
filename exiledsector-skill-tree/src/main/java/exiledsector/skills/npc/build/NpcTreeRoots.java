package exiledsector.skills.npc.build;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class NpcTreeRoots {

    private static final Map<String, String> ROOT_TYPE_BY_DESIGN_TYPE = Map.of(
            "Low Tech", "root_low_tech", "Midline", "root_midline", "High Tech", "root_high_tech");
    private static final Map<String, String> DESIGN_TYPE_BY_ROOT_TAG = Map.of("low_tech", "Low Tech", "midline", "Midline", "high_tech", "High Tech");
    public static final Set<String> ROOT_TAGS = DESIGN_TYPE_BY_ROOT_TAG.keySet();

    private NpcTreeRoots() {
    }

    public static boolean hasRootFor(String designType) {
        return designType != null && ROOT_TYPE_BY_DESIGN_TYPE.containsKey(designType.trim());
    }

    public static String designTypeFor(String rootTag) {
        return rootTag == null ? null : DESIGN_TYPE_BY_ROOT_TAG.get(rootTag);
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

    public static SkillNode rootFor(String designType) {
        String rootTypeId = designType == null ? null : ROOT_TYPE_BY_DESIGN_TYPE.get(designType.trim());
        for (SkillNode rootNode : roots()) {
            if (rootNode.getType().getId().equals(rootTypeId)) {
                return rootNode;
            }
        }
        return null;
    }

    static SkillNode choose(String designType, Random random) {
        SkillNode designRoot = rootFor(designType);
        if (designRoot != null) {
            return designRoot;
        }
        List<SkillNode> roots = roots();
        return roots.isEmpty() ? null : roots.get(random.nextInt(roots.size()));
    }

    private static List<SkillNode> roots() {
        List<SkillNode> roots = new ArrayList<>();
        for (SkillNode node : SkillTree.topology().sortedById()) {
            if (node.getType().getTier() == SkillTier.ROOT) {
                roots.add(node);
            }
        }
        return roots;
    }
}
