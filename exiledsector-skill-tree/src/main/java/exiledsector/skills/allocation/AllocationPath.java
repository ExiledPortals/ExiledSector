package exiledsector.skills.allocation;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.TypeAffinity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

public final class AllocationPath {

    public record Step(SkillNode node, SkillType option) {
    }

    public record Choices(SkillType preferredOption, List<SkillType> templateSelections) {

        public Choices {
            templateSelections = List.copyOf(templateSelections);
        }
    }

    private AllocationPath() {
    }

    public static List<Step> to(SkillNode target, AllocationCheck gate, SkillTreeTopology topology, Predicate<SkillNode> hidden,
                                Choices choices, RandomGenerator random) {
        List<SkillNode> nodes = route(target, Set.of(), gate, topology, hidden);
        if (nodes.isEmpty()) {
            return List.of();
        }
        Map<String, SkillType> pickedByChoiceTypeId = new HashMap<>();
        List<Step> steps = new ArrayList<>(nodes.size());
        for (SkillNode node : nodes) {
            steps.add(step(node, gate, topology, choices, pickedByChoiceTypeId, random));
        }
        return List.copyOf(steps);
    }

    public static Step towardNearest(Collection<SkillNode> targets, AllocationCheck gate, SkillTreeTopology topology, Predicate<SkillNode> hidden,
                                     Choices choices, RandomGenerator random) {
        TreeSearch search = search(Set.of(), gate, topology, hidden);
        List<SkillNode> nearestPath = List.of();
        for (SkillNode target : targets) {
            String targetId = target.getId();
            boolean reachable = search.reaches(targetId) && !search.isSeed(targetId) && !hidden.test(target) && eligible(target, gate);
            if (reachable && (nearestPath.isEmpty() || search.distance(targetId) < nearestPath.size())) {
                List<SkillNode> path = pathFrom(search, targetId, topology);
                if (!path.get(0).getId().equals(targetId)) {
                    nearestPath = path;
                }
            }
        }
        return nearestPath.isEmpty() ? null : step(nearestPath.get(0), gate, topology, choices, new HashMap<>(), random);
    }

    static List<SkillNode> route(SkillNode target, Set<String> extraSeedIds, AllocationCheck gate, SkillTreeTopology topology,
                                 Predicate<SkillNode> hidden) {
        if (target == null || gate.data().isAllocated(target.getId()) || hidden.test(target) || !eligible(target, gate)) {
            return List.of();
        }
        TreeSearch search = search(extraSeedIds, gate, topology, hidden);
        String targetId = target.getId();
        if (!search.reaches(targetId) || search.isSeed(targetId)) {
            return List.of();
        }
        return pathFrom(search, targetId, topology);
    }

    private static List<SkillNode> pathFrom(TreeSearch search, String targetId, SkillTreeTopology topology) {
        Deque<SkillNode> path = new ArrayDeque<>();
        for (String id = targetId; !search.isSeed(id); id = search.parent(id)) {
            if (!search.isJump(id)) {
                path.addFirst(topology.node(id));
            }
        }
        return List.copyOf(path);
    }

    static TreeSearch search(Set<String> extraSeedIds, AllocationCheck gate, SkillTreeTopology topology, Predicate<SkillNode> hidden) {
        ShipSkillData data = gate.data();
        Set<String> seeds = new TreeSet<>(data.getAllocatedNodeIds());
        seeds.removeAll(gate.grantOnlyNodeIds());
        if (gate.rootId() != null) {
            seeds.add(gate.rootId());
        }
        seeds.addAll(extraSeedIds);
        return TreeSearch.from(topology, seeds, candidate -> passable(candidate, gate, hidden), entered -> unallocatedPartner(entered, data));
    }

    private static String unallocatedPartner(SkillNode node, ShipSkillData data) {
        String partnerId = ShipTreeLinks.wormholePartner(data, node);
        return partnerId != null && !data.isAllocated(partnerId) ? partnerId : null;
    }

    private static boolean passable(SkillNode node, AllocationCheck gate, Predicate<SkillNode> hidden) {
        SkillTier tier = node.getType().getTier();
        return tier != SkillTier.WORMHOLE_EXIT && tier != SkillTier.ROOT && !gate.data().isAllocated(node.getId()) && !hidden.test(node)
                && eligible(node, gate);
    }

    private static boolean eligible(SkillNode node, AllocationCheck gate) {
        if (!gate.offersOptions(node)) {
            return gate.eligibility(node, null).allowed();
        }
        return !usableOptions(node, gate).isEmpty();
    }

    private static List<SkillType> usableOptions(SkillNode node, AllocationCheck gate) {
        List<SkillType> usable = new ArrayList<>();
        for (SkillType option : gate.options(node)) {
            if (gate.eligibility(node, option).allowed()) {
                usable.add(option);
            }
        }
        return usable;
    }

    private static Step step(SkillNode node, AllocationCheck gate, SkillTreeTopology topology, Choices choices,
                             Map<String, SkillType> pickedByChoiceTypeId, RandomGenerator random) {
        SkillType option = gate.offersOptions(node) ? option(node, gate, topology, choices, pickedByChoiceTypeId, random) : null;
        return new Step(node, option);
    }

    private static SkillType option(SkillNode node, AllocationCheck gate, SkillTreeTopology topology, Choices choices,
                                    Map<String, SkillType> pickedByChoiceTypeId, RandomGenerator random) {
        List<SkillType> usable = usableOptions(node, gate);
        String choiceTypeId = node.getType().getId();
        List<SkillType> candidates = new ArrayList<>();
        candidates.add(choices.preferredOption());
        candidates.add(pickedByChoiceTypeId.get(choiceTypeId));
        candidates.addAll(allocatedSelections(choiceTypeId, gate.data(), topology));
        candidates.add(templateFavourite(usable, choices.templateSelections()));
        candidates.add(rootAffinityOption(usable, gate, topology));
        SkillType picked = firstUsable(candidates, usable);
        if (picked == null) {
            picked = usable.get(random.nextInt(usable.size()));
        }
        pickedByChoiceTypeId.put(choiceTypeId, picked);
        return picked;
    }

    private static List<SkillType> allocatedSelections(String choiceTypeId, ShipSkillData data, SkillTreeTopology topology) {
        List<SkillType> selections = new ArrayList<>();
        for (String allocatedId : new TreeSet<>(data.getAllocatedNodeIds())) {
            SkillNode allocated = topology.node(allocatedId);
            String selectionId = data.getChoiceSelection(allocatedId);
            if (allocated != null && selectionId != null && allocated.getType().getId().equals(choiceTypeId)) {
                selections.add(SkillTree.getType(selectionId));
            }
        }
        return selections;
    }

    private static SkillType templateFavourite(List<SkillType> usable, List<SkillType> templateSelections) {
        SkillType favourite = null;
        int mostVotes = 0;
        boolean tied = false;
        for (SkillType option : usable) {
            int votes = 0;
            for (SkillType selection : templateSelections) {
                if (sameChoice(option, selection)) {
                    votes++;
                }
            }
            if (votes > mostVotes) {
                favourite = option;
                mostVotes = votes;
                tied = false;
            } else if (votes > 0 && votes == mostVotes) {
                tied = true;
            }
        }
        return tied ? null : favourite;
    }

    private static boolean sameChoice(SkillType option, SkillType selection) {
        return TypeAffinity.of(option) == null ? option.getId().equals(selection.getId()) : TypeAffinity.same(option, selection);
    }

    private static SkillType rootAffinityOption(List<SkillType> usable, AllocationCheck gate, SkillTreeTopology topology) {
        SkillNode root = gate.rootId() == null ? null : topology.node(gate.rootId());
        if (root == null) {
            return null;
        }
        for (SkillType option : usable) {
            if (TypeAffinity.same(option, root.getType())) {
                return option;
            }
        }
        return null;
    }

    private static SkillType firstUsable(List<SkillType> candidates, List<SkillType> usable) {
        for (SkillType candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            for (SkillType option : usable) {
                if (option.getId().equals(candidate.getId())) {
                    return option;
                }
            }
        }
        return null;
    }
}
