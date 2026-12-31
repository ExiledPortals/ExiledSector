package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.NpcArchetypes.Archetype;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.tags.NodeRequirements;
import exiledsector.skills.tags.SkillTags;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcGenerationDataTest {

    private static final List<NpcTechLevel> ROOT_TECHS = Arrays.asList(NpcTechLevel.LOW_TECH, NpcTechLevel.MIDLINE, NpcTechLevel.HIGH_TECH, null);
    private static final List<Integer> NODE_COUNTS = List.of(8, 30);
    private static final int HULLMOD_OP = 10;
    private static final int OP_PER_NODE = 2;
    private static final int CONVERTIBLE_HULLMODS = 6;

    @BeforeAll
    static void loadRealTree() throws Exception {
        RealSkillData.load();
    }

    @Test
    void everyGeneratedTreeIsConnectedUsableAndStaysInTheCoreVolume() {
        List<String> problems = new ArrayList<>();
        int combination = 0;
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (NpcTechLevel rootTech : ROOT_TECHS) {
                for (int count : NODE_COUNTS) {
                    String label = archetype.name() + " / " + rootTech + " / " + count + " / " + combination++;
                    NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(NpcBuildRequestFixture.of(archetype.profile(), count)
                            .rootTech(rootTech).build()), new Random(label.hashCode()));
                    check(label, build, archetype, problems);
                    long charged = build.steps().stream().filter(NpcBuildSimulator::isCharged).count();
                    if (charged != count) {
                        problems.add(label + ": allocated " + charged + " of " + count);
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), problems.size() + " problems:\n" + String.join("\n", problems));
    }

    @Test
    void everyAffinityNodeAnNpcTakesMatchesItsRoot() {
        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (NpcTechLevel rootTech : ROOT_TECHS) {
                String label = archetype.name() + " / " + rootTech;
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(NpcBuildRequestFixture.of(archetype.profile(), 30)
                        .rootTech(rootTech).build()), new Random(label.hashCode()));
                ShipSkillData data = build.shipData();
                SkillNode root = SkillTree.get(ShipTrees.resolveStartingRootId(data));
                Set<String> rootEffects = new TreeSet<>();
                root.getType().getEffects().forEach(effect -> rootEffects.add(effect.effect().name()));
                for (String nodeId : data.getAllocatedNodeIds()) {
                    SkillNode node = SkillTree.get(nodeId);
                    if (node != null && "affinity".equals(node.getType().getId())) {
                        SkillType option = SkillTree.getType(data.getChoiceSelection(nodeId));
                        if (option == null || option.getEffects().stream().noneMatch(effect -> rootEffects.contains(effect.effect().name()))) {
                            problems.add(label + ": " + nodeId + " took " + data.getChoiceSelection(nodeId) + " on " + root.getId());
                        }
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), problems.size() + " problems:\n" + String.join("\n", problems));
    }

    @Test
    void realHullmodsAreConvertedOrKeptAndTheirOpBuysExactlyTheExtraNodes() {
        Set<String> convertible = new TreeSet<>();
        for (SkillNode node : SkillTree.topology().sortedById()) {
            String hullModId = node.getType().getEquivalentHullModId();
            SkillTier tier = node.getType().getTier();
            if (hullModId != null && tier != SkillTier.ROOT && tier != SkillTier.WORMHOLE) {
                convertible.add(hullModId);
            }
        }
        Set<String> removable = new TreeSet<>(new ArrayList<>(convertible).subList(0, Math.min(CONVERTIBLE_HULLMODS, convertible.size())));
        Map<String, Integer> costs = new HashMap<>();
        removable.forEach(id -> costs.put(id, HULLMOD_OP));
        assertFalse(removable.isEmpty());
        NpcFreedOp freedOp = new NpcFreedOp(OP_PER_NODE, costs, NpcSkillTreeBuilder.MAX_NODE_COUNT);

        List<String> problems = new ArrayList<>();
        for (Archetype archetype : NpcArchetypes.ALL) {
            for (int count : NODE_COUNTS) {
                String label = archetype.name() + " / hullmods " + removable + " / " + count;
                NpcTreeBuild build = NpcSkillTreeBuilder.generate(archetype.fitted(NpcBuildRequestFixture.of(archetype.profile(), count)
                        .rootTech(NpcTechLevel.MIDLINE).hullMods(new NpcHullMods(removable, Set.of()))
                        .freedOp(freedOp).build()),
                        new Random(label.hashCode()));
                check(label, build, archetype, problems);
                long charged = build.steps().stream().filter(NpcBuildSimulator::isCharged).count();
                List<String> stripped = NpcBuildSimulator.convertedHullModIds(build);
                long expected = Math.min(NpcSkillTreeBuilder.MAX_NODE_COUNT, count + freedOp.paidNodesWith(stripped.size() * HULLMOD_OP));
                if (charged != expected) {
                    problems.add(label + ": allocated " + charged + ", expected " + expected + " after stripping " + stripped);
                }
                for (AllocatedNode node : AllocatedNode.of(build.shipData())) {
                    for (String hullModId : node.exclusiveHullModIds()) {
                        if (removable.contains(hullModId) && !stripped.contains(hullModId)) {
                            problems.add(label + ": " + node.node().getId() + " clashes with kept hullmod " + hullModId);
                        }
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), problems.size() + " problems:\n" + String.join("\n", problems));
    }

    private static void check(String label, NpcTreeBuild build, Archetype archetype, List<String> problems) {
        ShipSkillData data = build.shipData();
        for (String nodeId : data.getAllocatedNodeIds()) {
            SkillNode node = SkillTree.get(nodeId);
            SkillTier tier = node.getType().getTier();
            if (tier == SkillTier.ROOT) {
                continue;
            }
            String volume = node.getVolume();
            if (volume != null && !SkillTags.CORE_VOLUME.equals(volume)) {
                problems.add(label + ": " + nodeId + " is in " + volume);
            }
            if (node.getConnectedNodeIds().stream().noneMatch(data::isAllocated)) {
                problems.add(label + ": " + nodeId + " is not connected");
            }
            String optionId = data.getChoiceSelection(nodeId);
            SkillType option = optionId == null ? null : SkillTree.getType(optionId);
            String unmet = NodeRequirements.firstUnmet(node.effectiveTags(option), archetype.profile());
            if (unmet != null) {
                problems.add(label + ": " + nodeId + " needs " + unmet);
            }
            SkillType effective = option == null ? node.getType() : option;
            if (!node.getType().allowsHullSize(archetype.profile().hullSize()) || !effective.allowsHullSize(archetype.profile().hullSize())) {
                problems.add(label + ": " + nodeId + " is not allowed on " + archetype.profile().hullSize());
            }
        }
        List<AllocatedNode> allocated = AllocatedNode.of(data);
        for (int i = 0; i < allocated.size(); i++) {
            for (int j = i + 1; j < allocated.size(); j++) {
                if (allocated.get(i).isExclusiveWith(allocated.get(j))) {
                    problems.add(label + ": " + allocated.get(i).node().getId() + " and " + allocated.get(j).node().getId()
                            + " are mutually exclusive");
                }
            }
        }
    }
}
