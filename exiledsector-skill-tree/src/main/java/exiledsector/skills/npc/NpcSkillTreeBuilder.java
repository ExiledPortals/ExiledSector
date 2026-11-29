package exiledsector.skills.npc;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import exiledsector.data.WeightedPick;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.AllocationCheck;
import exiledsector.skills.AnchorLinks;
import exiledsector.skills.NodeEligibility;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTreeLinks;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.ThemeTags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

public final class NpcSkillTreeBuilder {

    public static final int MAX_NODE_COUNT = 60;
    static final int SECONDARY_ROLE_NODE_COUNT = 40;
    static final float SECONDARY_ROLE_SHARE = 0.5f;
    static final float DIRECTION_SHARE = 2f / 3f;
    static final float PAYOFF_WEIGHT = 3f;
    static final float GOAL_SHARPNESS = 2f;
    static final float FACTION_BONUS = 1.5f;
    static final float FACTION_CAP_SHARE = 0.5f;
    static final float FACTION_ROLE_LEAN = 1.25f;
    static final int FACTION_NODES_FOR_FULL_LEAN = 3;
    static final float SYNERGY_THRESHOLD = 1.2f;
    static final float ON_THEME_STEP_COST = 0.7f;
    static final float OFF_THEME_STEP_COST = 1f;
    private static final float UNBIASED = 1f;
    private static final String SHIELD_THEME = "shield";
    private static final String SHIELD_REQUIREMENT = "req_shields";
    static final Map<String, String> ROOT_TYPE_BY_DESIGN_TYPE = Map.of(
            "Low Tech", "root_low_tech", "Midline", "root_midline", "High Tech", "root_high_tech");

    private NpcSkillTreeBuilder() {
    }

    public static NpcTreeBuild generate(NpcBuildRequest request, Random random) {
        int targetNodeCount = Math.max(0, Math.min(request.nodeCount(), MAX_NODE_COUNT));
        SkillNode rootNode = chooseRoot(request.designType(), random);
        ShipSkillData shipData = rootedTree(rootNode, targetNodeCount);
        if (shipData == null) {
            String rootId = rootNode == null ? "none" : rootNode.getId();
            return new NpcTreeBuild(emptyTree(), List.of(new NpcBuildStep(rootId, NpcBuildStep.INVALID_ROOT + rootId)));
        }
        Generation generation = new Generation(request, shipData, targetNodeCount, random);
        generation.run();
        return new NpcTreeBuild(shipData, generation.steps, generation.roleId(), generation.integrationPriority());
    }

    public static boolean hasRootFor(String designType) {
        return designType != null && ROOT_TYPE_BY_DESIGN_TYPE.containsKey(designType.trim());
    }

    static SkillNode chooseRoot(String designType, Random random) {
        List<SkillNode> roots = new ArrayList<>();
        for (SkillNode node : SkillTree.topology().sortedById()) {
            if (node.getType().getTier() == SkillTier.ROOT) {
                roots.add(node);
            }
        }
        String rootTypeId = designType == null ? null : ROOT_TYPE_BY_DESIGN_TYPE.get(designType.trim());
        for (SkillNode rootNode : roots) {
            if (rootNode.getType().getId().equals(rootTypeId)) {
                return rootNode;
            }
        }
        return roots.isEmpty() ? null : roots.get(random.nextInt(roots.size()));
    }

    public static ShipSkillData emptyTree() {
        ShipSkillData shipData = new ShipSkillData();
        shipData.markNpcBuild();
        return shipData;
    }

    public static ShipSkillData rootedTree(SkillNode rootNode, int startingLevel) {
        ShipSkillData shipData = emptyTree();
        if (rootNode == null || !ShipTrees.chooseStartingRoot(shipData, rootNode)) {
            return null;
        }
        for (int i = 0; i < startingLevel; i++) {
            shipData.addFreeAllocation();
            shipData.incrementLevel();
        }
        return shipData;
    }

    static String optionSkipReason(SkillType skillType, String optionTypeId) {
        NodeEligibility.OptionProblem problem = NodeEligibility.optionProblem(skillType, optionTypeId);
        if (problem == null) {
            return null;
        }
        return switch (problem) {
            case UNEXPECTED -> NpcBuildStep.UNEXPECTED_OPTION + optionTypeId;
            case MISSING -> NpcBuildStep.MISSING_OPTION;
            case INVALID -> NpcBuildStep.INVALID_OPTION + optionTypeId;
        };
    }

    static boolean isGoalTier(SkillTier tier) {
        return tier == SkillTier.NOTABLE || tier == SkillTier.KEYSTONE;
    }

    private record State(AllocationCheck gate, boolean shieldInvested) {
    }

    private record PathStep(SkillNode node, SkillType option, boolean wormholeExit) {
    }

    private record ChoiceKey(String nodeId, String optionId) {
    }

    private record Search(TreeSearch treeSearch, List<String> reached, Set<String> fitInstalled, Map<String, SkillType> options) {

        static Search of(TreeSearch treeSearch, Set<String> fitInstalled, Map<String, SkillType> options) {
            List<String> reached = new ArrayList<>();
            for (String nodeId : treeSearch.reached()) {
                if (!treeSearch.isSeed(nodeId) && !treeSearch.isJump(nodeId)) {
                    reached.add(nodeId);
                }
            }
            return new Search(treeSearch, List.copyOf(reached), fitInstalled, options);
        }

        boolean reaches(String nodeId) {
            return treeSearch.reaches(nodeId) && !treeSearch.isSeed(nodeId) && !treeSearch.isJump(nodeId);
        }

        int nodesTo(String nodeId) {
            return reaches(nodeId) ? treeSearch.distance(nodeId) : Integer.MAX_VALUE;
        }

        double travel(String nodeId) {
            return reaches(nodeId) ? treeSearch.cost(nodeId) : Double.MAX_VALUE;
        }

        String parent(String nodeId) {
            return treeSearch.parent(nodeId);
        }

        boolean isExit(String nodeId) {
            return treeSearch.isJump(nodeId);
        }
    }

    private static final class Generation {

        private final ShipSkillData shipData;
        private final ShipProfile profile;
        private final NpcWeaponShare weaponShare;
        private final String factionVolume;
        private final NpcHullMods hullMods;
        private final NpcFreedOp freedOp;
        private final int freeNodeCount;
        private final int maxNodes;
        private final Random random;
        private final NpcRelevance shipRelevance;
        private final Map<String, Float> roleBias;
        private final SkillTreeTopology topology = SkillTree.topology();
        private final NpcMomentum momentum;
        private final Set<String> installedHullModIds;
        private final Map<ChoiceKey, Float> tagScoreByChoice = new HashMap<>();
        private final Map<SkillType, Boolean> rootAffinityByOption = new HashMap<>();
        private final Set<String> rejectedNodeIds = new HashSet<>();
        private final List<NpcBuildStep> steps = new ArrayList<>();
        private final List<String> strippedHullModIds = new ArrayList<>();
        private final Predicate<SkillType> lockedWormhole;
        private final String factionAnchorItemId;
        private final Set<SkillEffect> rootAffinities;
        private final String hullId;
        private final List<String> grantedNodeIds;
        private NpcRelevance relevance;
        private NpcRole primaryRole;
        private Set<String> roleFocusKeys = Set.of();
        private String payoffNodeId;
        private String factionExitId;
        private String anchorSocketId;
        private int factionNodesTaken;
        private int nodeBudget;
        private boolean budgetSettled;
        private int nodesSpent;

        Generation(NpcBuildRequest request, ShipSkillData shipData, int targetNodeCount, Random random) {
            this.shipData = shipData;
            this.hullId = request.hullId();
            this.grantedNodeIds = request.grantedNodeIds();
            this.profile = request.profile();
            this.weaponShare = request.weaponShare();
            this.factionVolume = request.factionVolume() != null && SkillTags.FACTION_VOLUMES.contains(request.factionVolume())
                    ? request.factionVolume() : null;
            this.hullMods = request.hullMods();
            this.freedOp = request.freedOp();
            this.freeNodeCount = targetNodeCount;
            this.maxNodes = Math.min(freedOp.maxNodeCount(), MAX_NODE_COUNT);
            this.random = random;
            this.shipRelevance = NpcRelevance.of(profile, weaponShare, hullMods.permanent(), focusSourcesOf(request));
            this.relevance = shipRelevance;
            this.roleBias = request.roleBias();
            this.momentum = NpcMomentum.over(topology);
            this.installedHullModIds = new TreeSet<>(hullMods.installed());
            this.nodeBudget = Math.min(targetNodeCount, maxNodes);
            Predicate<SkillType> lockedTypes = request.lockedTypes();
            this.lockedWormhole = type -> type.getTier().isWormhole() && lockedTypes.test(type);
            this.factionAnchorItemId = request.factionAnchorItemId();
            this.factionExitId = openableExitOf(topology, factionVolume, factionAnchorItemId, lockedWormhole);
            SkillNode root = topology.node(ShipTrees.resolveStartingRootId(shipData));
            this.rootAffinities = root == null ? Set.of() : affinitiesOf(root.getType());
        }

        private static List<Map<String, Float>> focusSourcesOf(NpcBuildRequest request) {
            Map<String, Float> personalityFocus = NpcFocus.ofPersonality(request.personality());
            if (personalityFocus.isEmpty()) {
                return request.focusSources();
            }
            List<Map<String, Float>> focusSources = new ArrayList<>(request.focusSources());
            focusSources.add(personalityFocus);
            return focusSources;
        }

        private static String openableExitOf(SkillTreeTopology topology, String volume, String anchorItemId,
                                             Predicate<SkillType> lockedWormhole) {
            String exitId = volume == null || anchorItemId == null ? null : AnchorLinks.lookup().exitNodeId(anchorItemId);
            SkillNode exit = exitId == null ? null : topology.node(exitId);
            boolean openable = exit != null && exit.getType().getTier() == SkillTier.WORMHOLE_EXIT && volume.equals(exit.getVolume())
                    && !lockedWormhole.test(exit.getType());
            return openable ? exitId : null;
        }

        void run() {
            placeGrants();
            convertHullMods();
            chooseRoles();
            anchorAllocatedSocket();
            pursuePayoff();
            pursueFirstGoals();
            tasteFactionVolume();
            pursueGoals();
            if (closeUnusedFactionVolume()) {
                pursueGoals();
            }
        }

        String roleId() {
            return primaryRole == null ? null : primaryRole.id();
        }

        List<String> integrationPriority() {
            List<String> priority = new ArrayList<>();
            if (payoffNodeId != null && shipData.isAllocated(payoffNodeId)) {
                priority.add(payoffNodeId);
            }
            Map<String, Double> scoreByNodeId = new HashMap<>();
            for (String nodeId : shipData.getAllocatedNodeIds()) {
                SkillNode node = topology.node(nodeId);
                if (node == null || nodeId.equals(payoffNodeId) || shipData.isFleetGranted(nodeId) || !isGoalTier(node.getType().getTier())) {
                    continue;
                }
                String optionId = shipData.getChoiceSelection(nodeId);
                scoreByNodeId.put(nodeId, score(node, optionId == null ? null : SkillTree.getType(optionId)));
            }
            List<String> ranked = new ArrayList<>(scoreByNodeId.keySet());
            ranked.sort(Comparator.comparing((String nodeId) -> -scoreByNodeId.get(nodeId)).thenComparing(Comparator.naturalOrder()));
            priority.addAll(ranked);
            return priority;
        }

        private void placeGrants() {
            for (String nodeId : grantedNodeIds) {
                SkillNode node = topology.node(nodeId);
                if (node == null || shipData.isAllocated(nodeId)) {
                    continue;
                }
                Set<String> strippable = new TreeSet<>(AllocatedNode.planned(node, null).exclusiveHullModIds());
                strippable.retainAll(hullMods.removable());
                Set<String> fitInstalled = currentInstalled();
                fitInstalled.removeAll(strippable);
                if (!ShipTrees.isFleetGrantable(node) || !usable(node, null, state(fitInstalled))) {
                    steps.add(new NpcBuildStep(nodeId, NpcBuildStep.GRANT_SKIPPED));
                    continue;
                }
                ShipTrees.allocateFleetGrant(shipData, node);
                momentum.record(AllocatedNode.planned(node, null).effectiveType());
                strippedHullModIds.addAll(strippable);
                steps.add(new NpcBuildStep(nodeId, NpcBuildStep.GRANTED));
            }
        }

        private String emptyAllocatedSocket() {
            for (String nodeId : shipData.getAllocatedNodeIds()) {
                SkillNode node = topology.node(nodeId);
                if (node != null && node.getType().getTier() == SkillTier.SOCKET && shipData.getSocketedItem(nodeId) == null) {
                    return nodeId;
                }
            }
            return null;
        }

        private int remaining() {
            return nodeBudget - nodesSpent;
        }

        private int slotsLeft() {
            return maxNodes - (shipData.usedNodeSlots() - 1);
        }

        private boolean affordable(Search search, String nodeId, int allowance) {
            return search.nodesTo(nodeId) <= allowance && pathSize(search, nodeId) <= slotsLeft();
        }

        private void convertHullMods() {
            Map<String, List<SkillNode>> equivalentsByHullMod = equivalentNodesByHullMod(hullMods.removable());
            Set<String> pendingHullModIds = new TreeSet<>(equivalentsByHullMod.keySet());
            pendingHullModIds.removeAll(strippedHullModIds);
            int convertedOp = 0;
            while (!pendingHullModIds.isEmpty()) {
                String bestHullModId = null;
                String bestNodeId = null;
                Search bestSearch = null;
                for (String hullModId : pendingHullModIds) {
                    Set<String> fitInstalled = new TreeSet<>(installedHullModIds);
                    fitInstalled.removeAll(strippedHullModIds);
                    fitInstalled.remove(hullModId);
                    Search search = search(fitInstalled);
                    int allowance = Math.min(freeNodeCount + (convertedOp + opCost(hullModId)) / freedOp.opCostPerNode(), maxNodes) - nodesSpent;
                    for (SkillNode node : equivalentsByHullMod.get(hullModId)) {
                        String nodeId = node.getId();
                        if (search.reaches(nodeId) && !rejectedNodeIds.contains(nodeId) && affordable(search, nodeId, allowance)
                                && (bestNodeId == null || search.nodesTo(nodeId) < bestSearch.nodesTo(bestNodeId))) {
                            bestHullModId = hullModId;
                            bestNodeId = nodeId;
                            bestSearch = search;
                        }
                    }
                }
                if (bestHullModId == null) {
                    break;
                }
                if (!allocatePath(bestSearch, bestNodeId, NpcBuildStep.CONVERTED_HULLMOD + bestHullModId,
                        NpcBuildStep.PATH_TO_CONVERTED_HULLMOD + bestHullModId)) {
                    rejectedNodeIds.add(bestNodeId);
                    continue;
                }
                convertedOp += opCost(bestHullModId);
                strippedHullModIds.add(bestHullModId);
                pendingHullModIds.remove(bestHullModId);
            }
            for (String hullModId : pendingHullModIds) {
                steps.add(new NpcBuildStep(equivalentsByHullMod.get(hullModId).get(0).getId(), NpcBuildStep.HULLMOD_KEPT + hullModId));
            }
            nodeBudget = Math.min(freeNodeCount + convertedOp / freedOp.opCostPerNode(), maxNodes);
            budgetSettled = true;
            passHalfwayIfReached();
        }

        private int opCost(String hullModId) {
            return Math.max(0, freedOp.hullModOpCosts().getOrDefault(hullModId, 0));
        }

        private Map<String, List<SkillNode>> equivalentNodesByHullMod(Set<String> removableHullModIds) {
            Map<String, List<SkillNode>> equivalentsByHullMod = new TreeMap<>();
            for (SkillNode node : topology.sortedById()) {
                String hullModId = node.getType().getEquivalentHullModId();
                SkillTier tier = node.getType().getTier();
                if (hullModId != null && removableHullModIds.contains(hullModId) && !tier.isWormhole() && tier != SkillTier.ROOT) {
                    equivalentsByHullMod.computeIfAbsent(hullModId, key -> new ArrayList<>()).add(node);
                }
            }
            return equivalentsByHullMod;
        }

        private Set<String> currentInstalled() {
            Set<String> remainingInstalled = new TreeSet<>(installedHullModIds);
            remainingInstalled.removeAll(strippedHullModIds);
            return remainingInstalled;
        }

        private void chooseRoles() {
            if (remaining() <= 0) {
                return;
            }
            Map<NpcRole, Float> weightByRole = new LinkedHashMap<>();
            for (NpcRole role : NpcRoles.all()) {
                weightByRole.put(role, roleWeight(role));
            }
            primaryRole = WeightedPick.pick(weightByRole, random);
            if (primaryRole == null) {
                return;
            }
            String rootId = ShipTrees.resolveStartingRootId(shipData);
            relevance = shipRelevance.withRoleFocus(primaryRole.focus(), 1f);
            Set<String> focusKeys = new LinkedHashSet<>(primaryRole.focusKeys());
            steps.add(new NpcBuildStep(rootId, NpcBuildStep.ROLE_CHOSEN + primaryRole.id()));
            if (nodeBudget >= SECONDARY_ROLE_NODE_COUNT) {
                weightByRole.remove(primaryRole);
                NpcRole secondaryRole = WeightedPick.pick(weightByRole, random);
                if (secondaryRole != null) {
                    relevance = relevance.withRoleFocus(secondaryRole.focus(), SECONDARY_ROLE_SHARE);
                    focusKeys.addAll(secondaryRole.focusKeys());
                    steps.add(new NpcBuildStep(rootId, NpcBuildStep.SECONDARY_ROLE_CHOSEN + secondaryRole.id()));
                }
            }
            roleFocusKeys = Set.copyOf(focusKeys);
            tagScoreByChoice.clear();
        }

        private float roleWeight(NpcRole role) {
            float fit = role.fitFor(profile, weaponShare);
            if (fit <= 0f) {
                return 0f;
            }
            Set<String> expandedFocus = new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
            float focusMultiplier = shipRelevance.focusWeights().multiplier(expandedFocus);
            return fit * focusMultiplier * momentum.strongestKeyMultiplier(role.focusKeys()) * factionLean(role)
                    * roleBias.getOrDefault(role.id(), UNBIASED);
        }

        private float factionLean(NpcRole role) {
            if (factionExitId == null) {
                return UNBIASED;
            }
            int servingNodes = 0;
            for (SkillNode node : topology.sortedById()) {
                SkillType type = node.getType();
                if (factionVolume.equals(node.getVolume()) && isGoalTier(type.getTier()) && !neverTaken(type)
                        && !NpcMomentum.doesNothingInBattle(type) && momentum.sharesKey(type, role.focusKeys())) {
                    servingNodes++;
                }
            }
            return UNBIASED + (FACTION_ROLE_LEAN - UNBIASED) * Math.min(1f, servingNodes / (float) FACTION_NODES_FOR_FULL_LEAN);
        }

        private void pursuePayoff() {
            if (primaryRole == null || remaining() <= 0 || slotsLeft() <= 0) {
                return;
            }
            Search search = search(currentInstalled());
            int allowance = (int) Math.ceil(remaining() * DIRECTION_SHARE);
            List<String> candidates = goalCandidates(search, allowance);
            String pickedNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> sharpened(payoffWeight(search, nodeId)), random);
            if (pickedNodeId == null) {
                return;
            }
            if (allocatePath(search, pickedNodeId, NpcBuildStep.PAYOFF, NpcBuildStep.PATH_TO_PAYOFF)) {
                payoffNodeId = pickedNodeId;
            } else {
                rejectedNodeIds.add(pickedNodeId);
            }
        }

        private double payoffWeight(Search search, String nodeId) {
            SkillNode node = topology.node(nodeId);
            SkillType option = search.options().get(nodeId);
            boolean named = primaryRole.isPayoff(node.getType().getId()) || option != null && primaryRole.isPayoff(option.getId());
            return score(node, option) * (named ? PAYOFF_WEIGHT : UNBIASED);
        }

        private void pursueFirstGoals() {
            while (remaining() > 0 && slotsLeft() > 0) {
                Search search = search(currentInstalled());
                List<String> candidates = new ArrayList<>(goalCandidates(search, remaining()));
                candidates.removeIf(nodeId -> !takenFirst(search, nodeId));
                String goalNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> sharpened(value(search, nodeId)), random);
                if (goalNodeId == null) {
                    return;
                }
                if (!allocatePath(search, goalNodeId, NpcBuildStep.GOAL, NpcBuildStep.PATH_TO_GOAL)) {
                    rejectedNodeIds.add(goalNodeId);
                }
            }
        }

        private boolean takenFirst(Search search, String nodeId) {
            SkillType option = search.options().get(nodeId);
            return NpcNodeTags.takenFirstBy(topology.node(nodeId).getType(), profile, weaponShare)
                    || NpcNodeTags.takenFirstBy(option, profile, weaponShare);
        }

        private void tasteFactionVolume() {
            if (factionExitId == null || remaining() <= 0 || slotsLeft() <= 0 || takesFactionGoal()) {
                return;
            }
            Search search = search(currentInstalled());
            List<String> candidates = new ArrayList<>(goalCandidates(search, remaining()));
            candidates.removeIf(nodeId -> !factionGoal(nodeId));
            String goalNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> sharpened(value(search, nodeId)), random);
            if (goalNodeId != null && !allocatePath(search, goalNodeId, NpcBuildStep.FACTION_GOAL, NpcBuildStep.PATH_TO_GOAL)) {
                rejectedNodeIds.add(goalNodeId);
            }
        }

        private boolean takesFactionGoal() {
            for (String nodeId : shipData.getAllocatedNodeIds()) {
                SkillNode node = topology.node(nodeId);
                if (node != null && !shipData.isFleetGranted(nodeId) && factionGoal(nodeId) && isGoalTier(node.getType().getTier())) {
                    return true;
                }
            }
            return false;
        }

        private void pursueGoals() {
            while (remaining() > 0 && slotsLeft() > 0) {
                Search search = search(currentInstalled());
                List<String> goals = goalCandidates(search, remaining());
                if (goals.isEmpty()) {
                    if (!fillOne(search)) {
                        return;
                    }
                    continue;
                }
                String goalNodeId = WeightedPick.pickOrUniform(goals, nodeId -> sharpened(value(search, nodeId)), random);
                if (!allocatePath(search, goalNodeId, factionGoal(goalNodeId) ? NpcBuildStep.FACTION_GOAL : NpcBuildStep.GOAL,
                        NpcBuildStep.PATH_TO_GOAL)) {
                    rejectedNodeIds.add(goalNodeId);
                }
            }
        }

        private boolean factionGoal(String nodeId) {
            return factionVolume != null && factionVolume.equals(topology.node(nodeId).getVolume());
        }

        private List<String> goalCandidates(Search search, int allowance) {
            List<String> candidates = new ArrayList<>();
            for (String nodeId : search.reached()) {
                if (isGoalTier(topology.node(nodeId).getType().getTier()) && !rejectedNodeIds.contains(nodeId)
                        && !wastedOnStation(search, nodeId) && affordable(search, nodeId, allowance)) {
                    candidates.add(nodeId);
                }
            }
            return candidates;
        }

        private boolean fillOne(Search search) {
            List<String> candidates = new ArrayList<>();
            for (String nodeId : search.reached()) {
                if (isFillTier(topology.node(nodeId).getType().getTier()) && !rejectedNodeIds.contains(nodeId) && !wastedOnStation(search, nodeId)
                        && affordable(search, nodeId, remaining())) {
                    candidates.add(nodeId);
                }
            }
            String pickedNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> sharpened(value(search, nodeId)), random);
            if (pickedNodeId == null) {
                return false;
            }
            if (!allocatePath(search, pickedNodeId, NpcBuildStep.ALLOCATED, NpcBuildStep.PATH_TO_GOAL)) {
                rejectedNodeIds.add(pickedNodeId);
            }
            return true;
        }

        private static double sharpened(double weight) {
            return Math.pow(Math.max(0d, weight), GOAL_SHARPNESS);
        }

        private double value(Search search, String nodeId) {
            return score(topology.node(nodeId), search.options().get(nodeId)) / Math.max(ON_THEME_STEP_COST, search.travel(nodeId));
        }

        private static boolean isFillTier(SkillTier tier) {
            return tier == SkillTier.SMALL || tier == SkillTier.ROOT;
        }

        private boolean wastedOnStation(Search search, String nodeId) {
            return NpcStationNodes.isWasted(AllocatedNode.planned(topology.node(nodeId), search.options().get(nodeId)).effectiveType(), profile);
        }

        private double score(SkillNode node, SkillType option) {
            SkillType effectiveType = AllocatedNode.planned(node, option).effectiveType();
            if (effectiveType == null) {
                return NpcRelevance.UNTHEMED;
            }
            return tagScore(node, option, effectiveType) * momentum.multiplier(effectiveType) * factionBonus(node, effectiveType);
        }

        private float tagScore(SkillNode node, SkillType option, SkillType effectiveType) {
            ChoiceKey choiceKey = new ChoiceKey(node.getId(), option == null ? null : option.getId());
            return tagScoreByChoice.computeIfAbsent(choiceKey, key -> relevance.of(node.effectiveTags(option), NpcNodeTags.of(effectiveType)));
        }

        private float factionBonus(SkillNode node, SkillType effectiveType) {
            if (factionVolume == null || !factionVolume.equals(node.getVolume()) || node.getType().getTier().isWormhole()
                    || NpcMomentum.doesNothingInBattle(effectiveType) || factionNodesTaken >= factionNodeCap()) {
                return UNBIASED;
            }
            boolean synergises = momentum.sharesKey(effectiveType, roleFocusKeys) || momentum.linksTo(effectiveType, SYNERGY_THRESHOLD);
            return synergises ? FACTION_BONUS : UNBIASED;
        }

        private int factionNodeCap() {
            return Math.max(1, Math.round(nodeBudget * DIRECTION_SHARE * FACTION_CAP_SHARE));
        }

        private float stepCost(SkillNode node, SkillType option) {
            float onTheme = (float) Math.min(1d, score(node, option) / NpcRelevance.FOCUS);
            return OFF_THEME_STEP_COST - (OFF_THEME_STEP_COST - ON_THEME_STEP_COST) * onTheme;
        }

        private Search search(Set<String> fitInstalled) {
            State fitState = state(fitInstalled);
            Map<String, SkillType> searchOptions = new HashMap<>();
            Set<String> seeds = new TreeSet<>(shipData.getAllocatedNodeIds());
            seeds.removeAll(ShipTrees.grantOnlyNodeIds(shipData, topology, ShipTrees.resolveStartingRootId(shipData)));
            return Search.of(TreeSearch.weighted(topology, seeds,
                    candidate -> traversable(candidate, fitState, searchOptions),
                    this::jumpTarget,
                    candidate -> stepCost(candidate, searchOptions.get(candidate.getId()))), fitInstalled, searchOptions);
        }

        private State state(Set<String> fitInstalled) {
            List<AllocatedNode> allocatedNodes = AllocatedNode.of(shipData);
            ShieldType shieldType = NodeEligibility.currentShieldType(shipData, profile.hullSize(), profile.shieldType());
            int fighterBays = profile.fighterBays();
            for (String hullModId : hullMods.installed()) {
                if (!fitInstalled.contains(hullModId)) {
                    fighterBays -= freedOp.hullModFighterBays().getOrDefault(hullModId, 0);
                }
            }
            ShipProfile fittedProfile = new ShipProfile(profile.hullSize(), shieldType, Math.max(0, fighterBays), profile.weaponKinds(),
                    profile.flagship(), profile.baseArmor(), profile.phaseHull(), profile.limitedSystemCharges(), profile.onlyBuiltInWings(),
                    profile.station(), profile.automated(), profile.scriptedHull(), profile.concordShift());
            boolean shieldInvested = false;
            for (AllocatedNode node : allocatedNodes) {
                List<String> tags = node.effectiveType().getTags();
                shieldInvested |= tags.contains(SHIELD_THEME) || tags.contains(SHIELD_REQUIREMENT);
            }
            ShipFacts fittedFacts = fittedProfile.facts(fitInstalled::contains, hullId,
                    hullModId -> fitInstalled.contains(hullModId) && hullMods.permanent().contains(hullModId));
            NodeEligibility.Context eligibility = new NodeEligibility.Context(allocatedNodes, shieldType, fittedFacts,
                    lockedWormhole, fittedProfile).withLogistics(NodeEligibility.LogisticsRule.forShip(shipData));
            AllocationCheck.Budget budget = new AllocationCheck.Budget(Integer.MAX_VALUE, freedOp.opCostPerNode(), maxNodes + 1);
            return new State(new AllocationCheck(shipData, topology, ShipTrees.resolveStartingRootId(shipData), budget, eligibility), shieldInvested);
        }

        private boolean traversable(SkillNode node, State fitState, Map<String, SkillType> searchOptions) {
            if (shipData.isAllocated(node.getId()) || !volumeAllowed(node.getVolume())) {
                return false;
            }
            if (node.getType().getTier().isWormhole() || neverTaken(node.getType())) {
                return false;
            }
            SkillType chosenOption = option(node, fitState, searchOptions);
            if (node.getType().isChoice() && chosenOption == null) {
                return false;
            }
            return stillLegal(node, chosenOption, fitState);
        }

        private boolean neverTaken(SkillType type) {
            return NpcNodeTags.neverTakenBy(type, profile, weaponShare);
        }

        private boolean stillLegal(SkillNode node, SkillType chosenOption, State fitState) {
            SkillType effectiveType = AllocatedNode.planned(node, chosenOption).effectiveType();
            if (fitState.shieldInvested() && removesShield(effectiveType)) {
                return false;
            }
            if (isGoalTier(node.getType().getTier()) && momentum.conflicts(effectiveType)) {
                return false;
            }
            return usable(node, chosenOption, fitState);
        }

        private boolean usable(SkillNode node, SkillType chosenOption, State fitState) {
            return fitState.gate().eligibility(node, chosenOption).allowed();
        }

        private boolean placeable(PathStep step, State fitState) {
            return stillLegal(step.node(), step.option(), fitState) && fitState.gate().allocation(step.node(), step.option()).allowed();
        }

        private boolean removesShield(SkillType skillType) {
            for (SkillTypeEffect effect : skillType.effectsFor(profile.hullSize())) {
                if (effect.effect() == ShieldSkillEffect.REMOVE_SHIELD) {
                    return true;
                }
            }
            return false;
        }

        private boolean volumeAllowed(String volume) {
            return volume == null || SkillTags.CORE_VOLUME.equals(volume) || volume.equals(factionVolume);
        }

        private SkillType option(SkillNode node, State fitState, Map<String, SkillType> searchOptions) {
            if (!node.getType().isChoice()) {
                return null;
            }
            SkillType searchOption = searchOptions.get(node.getId());
            if (searchOption != null) {
                return searchOption;
            }
            List<SkillType> options = new ArrayList<>();
            for (String optionId : node.getType().getChoiceOptionIds()) {
                SkillType optionType = SkillTree.getType(optionId);
                if (optionType != null && optionSkipReason(node.getType(), optionId) == null && !neverTaken(optionType)
                        && optionType.allowsHullSize(profile.hullSize()) && usable(node, optionType, fitState)) {
                    options.add(optionType);
                }
            }
            if (options.stream().anyMatch(optionType -> !NpcStationNodes.isWasted(optionType, profile))) {
                options.removeIf(optionType -> NpcStationNodes.isWasted(optionType, profile));
            }
            if (options.stream().anyMatch(this::sharesRootAffinity)) {
                options.removeIf(optionType -> !sharesRootAffinity(optionType));
            }
            SkillType pickedOption = WeightedPick.pickOrUniform(options, optionType -> score(node, optionType), random);
            if (pickedOption != null) {
                searchOptions.put(node.getId(), pickedOption);
            }
            return pickedOption;
        }

        private boolean sharesRootAffinity(SkillType option) {
            return rootAffinityByOption.computeIfAbsent(option, type -> !Collections.disjoint(affinitiesOf(type), rootAffinities));
        }

        private static Set<SkillEffect> affinitiesOf(SkillType type) {
            Set<SkillEffect> affinities = new HashSet<>();
            for (SkillTypeEffect effect : type.getEffects()) {
                if (AffinitySteps.isAffinity(effect.effect())) {
                    affinities.add(effect.effect());
                }
            }
            return affinities;
        }

        private void anchorAllocatedSocket() {
            if (factionExitId == null || anchorSocketId != null || slotsLeft() <= 0 || remaining() <= 0) {
                return;
            }
            String socketId = emptyAllocatedSocket();
            if (socketId != null && socketAnchor(socketId)) {
                steps.add(new NpcBuildStep(factionExitId, NpcBuildStep.WORMHOLE_EXIT));
            }
        }

        private boolean socketAnchor(String socketId) {
            shipData.socketItem(socketId, factionAnchorItemId);
            if (factionExitId.equals(ShipTreeLinks.anchorExit(shipData, socketId))) {
                anchorSocketId = socketId;
                ShipTrees.openAnchorWormholes(shipData, maxNodes + 1);
                if (shipData.isAllocated(factionExitId)) {
                    return true;
                }
            }
            releaseAnchor(socketId);
            return false;
        }

        private void releaseAnchor(String socketId) {
            shipData.unsocketItem(socketId);
            SkillNode exit = topology.node(factionExitId);
            if (exit != null && shipData.isAllocated(factionExitId)) {
                ShipTrees.deallocate(shipData, exit);
            }
            anchorSocketId = null;
        }

        private boolean closeUnusedFactionVolume() {
            if (factionExitId == null || allocatesFactionVolumeNode()) {
                return false;
            }
            boolean released = anchorSocketId != null;
            if (released) {
                steps.removeIf(step -> step.nodeId().equals(factionExitId) && NpcBuildStep.WORMHOLE_EXIT.equals(step.outcome()));
                steps.add(new NpcBuildStep(factionExitId, NpcBuildStep.ANCHOR_REMOVED));
                releaseAnchor(anchorSocketId);
            }
            factionExitId = null;
            return released;
        }

        private boolean allocatesFactionVolumeNode() {
            for (String nodeId : shipData.getAllocatedNodeIds()) {
                SkillNode node = topology.node(nodeId);
                if (node != null && !shipData.isFleetGranted(nodeId) && factionVolume.equals(node.getVolume())
                        && node.getType().getTier() != SkillTier.WORMHOLE_EXIT) {
                    return true;
                }
            }
            return false;
        }

        private String jumpTarget(SkillNode node) {
            String partnerId = ShipTreeLinks.wormholePartner(shipData, node);
            if (partnerId != null) {
                return partnerId;
            }
            return canTakeFactionAnchor(node) ? factionExitId : null;
        }

        private boolean canTakeFactionAnchor(SkillNode socket) {
            return factionExitId != null && socket.getType().getTier() == SkillTier.SOCKET && anchorSocketId == null
                    && shipData.getSocketedItem(socket.getId()) == null && !shipData.isAllocated(factionExitId);
        }

        private int pathSize(Search search, String targetId) {
            int pathLength = 0;
            String pathNodeId = targetId;
            while (pathNodeId != null && !shipData.isAllocated(pathNodeId)) {
                pathLength++;
                pathNodeId = search.parent(pathNodeId);
            }
            return pathLength;
        }

        private List<PathStep> path(Search search, String targetId) {
            List<PathStep> pathSteps = new ArrayList<>();
            String pathNodeId = targetId;
            while (pathNodeId != null && !shipData.isAllocated(pathNodeId)) {
                SkillNode node = topology.node(pathNodeId);
                pathSteps.add(new PathStep(node, search.options().get(pathNodeId), search.isExit(pathNodeId)));
                pathNodeId = search.parent(pathNodeId);
            }
            Collections.reverse(pathSteps);
            return pathSteps;
        }

        private boolean allocatePath(Search search, String targetId, String goalOutcome, String pathOutcome) {
            List<PathStep> pathSteps = path(search, targetId);
            if (hasInternalConflict(pathSteps)) {
                return false;
            }
            int stepsBefore = steps.size();
            List<PathStep> placedSteps = new ArrayList<>();
            boolean anchoredInPath = false;
            for (int i = 0; i < pathSteps.size(); i++) {
                PathStep step = pathSteps.get(i);
                String outcome = i == pathSteps.size() - 1 ? goalOutcome : pathOutcome;
                if (step.wormholeExit()) {
                    if (!shipData.isAllocated(step.node().getId())) {
                        if (!socketAnchor(search.parent(step.node().getId()))) {
                            undoPath(placedSteps, stepsBefore, anchoredInPath);
                            return false;
                        }
                        anchoredInPath = true;
                    }
                    steps.add(new NpcBuildStep(step.node().getId(), NpcBuildStep.WORMHOLE_EXIT));
                    continue;
                }
                if (!placedSteps.isEmpty() && !placeable(step, state(search.fitInstalled()))) {
                    undoPath(placedSteps, stepsBefore, anchoredInPath);
                    return false;
                }
                placedSteps.add(step);
                if (step.option() != null) {
                    ShipTrees.selectOption(shipData, step.node(), step.option(), freedOp.opCostPerNode());
                } else {
                    ShipTrees.allocate(shipData, step.node(), freedOp.opCostPerNode());
                }
                nodesSpent++;
                steps.add(new NpcBuildStep(step.node().getId(), nodesSpent > freeNodeCount ? outcome + NpcBuildStep.FREED_OP_SUFFIX : outcome));
            }
            commit(placedSteps);
            return true;
        }

        private void commit(List<PathStep> placedSteps) {
            for (PathStep step : placedSteps) {
                momentum.record(AllocatedNode.planned(step.node(), step.option()).effectiveType());
                if (factionVolume != null && factionVolume.equals(step.node().getVolume())) {
                    factionNodesTaken++;
                }
            }
            passHalfwayIfReached();
        }

        private void passHalfwayIfReached() {
            if (budgetSettled && !momentum.isPastHalfway() && nodeBudget > 0 && nodesSpent * 2 >= nodeBudget) {
                momentum.passHalfway();
            }
        }

        private void undoPath(List<PathStep> placedSteps, int stepsBefore, boolean anchoredInPath) {
            for (int i = placedSteps.size() - 1; i >= 0; i--) {
                ShipTrees.deallocate(shipData, placedSteps.get(i).node());
                nodesSpent--;
            }
            if (anchoredInPath && anchorSocketId != null) {
                releaseAnchor(anchorSocketId);
            }
            steps.subList(stepsBefore, steps.size()).clear();
        }

        private static boolean opposedGoals(PathStep earlierStep, AllocatedNode earlier, PathStep laterStep, AllocatedNode later) {
            return isGoalTier(earlierStep.node().getType().getTier()) && isGoalTier(laterStep.node().getType().getTier())
                    && NpcNodeTags.opposed(earlier.effectiveType(), later.effectiveType());
        }

        private static boolean hasInternalConflict(List<PathStep> pathSteps) {
            for (int i = 0; i < pathSteps.size(); i++) {
                for (int j = i + 1; j < pathSteps.size(); j++) {
                    PathStep earlierStep = pathSteps.get(i);
                    PathStep laterStep = pathSteps.get(j);
                    AllocatedNode earlier = AllocatedNode.planned(earlierStep.node(), earlierStep.option());
                    AllocatedNode later = AllocatedNode.planned(laterStep.node(), laterStep.option());
                    if (earlier.isExclusiveWith(later) || opposedGoals(earlierStep, earlier, laterStep, later)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
