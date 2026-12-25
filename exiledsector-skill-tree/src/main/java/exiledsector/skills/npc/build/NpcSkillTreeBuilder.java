package exiledsector.skills.npc.build;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;

import java.util.List;
import java.util.Random;

public final class NpcSkillTreeBuilder {

    public static final int MAX_NODE_COUNT = 60;

    private NpcSkillTreeBuilder() {
    }

    public static NpcTreeBuild generate(NpcBuildRequest request, Random random) {
        return start(request, random).finish();
    }

    public static Growth start(NpcBuildRequest request, Random random) {
        int targetNodeCount = Math.max(0, Math.min(request.nodeCount(), request.freedOp().maxNodeCount()));
        SkillNode rootNode = NpcTreeRoots.choose(request.designType(), random);
        ShipSkillData shipData = NpcTreeRoots.rootedTree(rootNode, targetNodeCount);
        if (shipData == null) {
            String rootId = rootNode == null ? "none" : rootNode.getId();
            return new Growth(null, new NpcTreeBuild(NpcTreeRoots.emptyTree(), List.of(new NpcBuildStep(rootId, NpcBuildStep.INVALID_ROOT + rootId))));
        }
        return new Growth(new NpcTreeGeneration(request, shipData, targetNodeCount, random), null);
    }

    public static final class Growth {

        private final NpcTreeGeneration generation;
        private NpcTreeBuild treeBuild;

        private Growth(NpcTreeGeneration generation, NpcTreeBuild treeBuild) {
            this.generation = generation;
            this.treeBuild = treeBuild;
        }

        public boolean step() {
            if (treeBuild == null && generation.step()) {
                treeBuild = generation.treeBuild();
            }
            return treeBuild != null;
        }

        public NpcTreeBuild finish() {
            boolean complete = step();
            while (!complete) {
                complete = step();
            }
            return treeBuild;
        }
    }
}
