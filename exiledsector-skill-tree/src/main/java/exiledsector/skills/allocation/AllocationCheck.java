package exiledsector.skills.allocation;

import exiledsector.effectsource.FluxReservationPreview;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.shiptree.ResearchStationNodes;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.shiptree.TreeReach;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

public final class AllocationCheck {

    public enum Refusal {
        ALREADY_ALLOCATED, NOT_ALLOCATED, NOT_CONNECTED, NODE_CAP, OUT_OF_OP, INELIGIBLE, STARTING_ROOT, STRANDS_NODES, SAME_OPTION,
        HELD_BY_SUBROUTINE, LOGISTICS_UNDOCKED, STATION_SUBSYSTEM, OVER_RESERVED
    }

    public record Verdict(Refusal refusal, NodeEligibility.Block block, String reservationRefusal) {

        public static final Verdict GRANTED = new Verdict(null, null);

        public Verdict(Refusal refusal, NodeEligibility.Block block) {
            this(refusal, block, null);
        }

        static Verdict refused(Refusal refusal) {
            return new Verdict(refusal, null);
        }

        static Verdict fromBlock(NodeEligibility.Block block) {
            return block == null ? GRANTED : new Verdict(Refusal.INELIGIBLE, block);
        }

        public boolean allowed() {
            return refusal == null;
        }

        public boolean worthExplaining() {
            return refusal == Refusal.NODE_CAP || refusal == Refusal.OUT_OF_OP || refusal == Refusal.INELIGIBLE || refusal == Refusal.OVER_RESERVED;
        }
    }

    public record Budget(int totalOp, int opCostPerNode, int maxAllocatedNodes) {
    }

    private static final class NodeVerdicts {
        private Verdict allocation;
        private Verdict deallocation;
        private Map<String, Verdict> optionAllocations;
        private Map<String, Verdict> optionEligibilities;
        private Map<String, Verdict> optionSwitches;
    }

    private final ShipSkillData data;
    private final SkillTreeTopology topology;
    private final String rootId;
    private final Budget budget;
    private final NodeEligibility.Context eligibility;
    private final int spentOp;
    private final Map<String, NodeVerdicts> verdictsByNodeId = new HashMap<>();
    private final Map<String, Verdict> grantVerdictsByNodeId = new HashMap<>();
    private final Map<List<SkillType>, Optional<AllocatedNode>> conflictsByCandidateTypes = new HashMap<>();
    private Set<String> grantOnlyNodeIds;
    private int allocatedLogisticsNodes = -1;
    private FluxReservationPreview.Guard reservationGuard;

    public AllocationCheck(ShipSkillData data, SkillTreeTopology topology, String rootId, Budget budget, NodeEligibility.Context eligibility) {
        this.data = data;
        this.topology = topology;
        this.rootId = rootId;
        this.budget = budget;
        this.eligibility = eligibility;
        this.spentOp = ShipTrees.getSpentOp(data, budget.opCostPerNode());
    }

    public static AllocationCheck forPlayerShip(ShipSkillData data, ShipFacts shipFacts, String rootId, Budget budget,
                                                ToDoubleFunction<String> heldItems, boolean logisticsChangesAllowed) {
        NodeEligibility.Context eligibility = NodeEligibility.Context.forShip(data, shipFacts, heldItems)
                .withLogisticsChangesAllowed(logisticsChangesAllowed);
        return new AllocationCheck(data, SkillTree.topology(), rootId, budget, eligibility);
    }

    public AllocationCheck guardingReservation(FluxReservationPreview.Guard guard) {
        this.reservationGuard = guard;
        return this;
    }

    public NodeEligibility.LogisticsRule logisticsRule() {
        return eligibility.logistics();
    }

    public int allocatedLogisticsNodes() {
        if (allocatedLogisticsNodes < 0) {
            allocatedLogisticsNodes = LogisticsNodes.allocated(eligibility.allocated());
        }
        return allocatedLogisticsNodes;
    }

    public ShipSkillData data() {
        return data;
    }

    public String rootId() {
        return rootId;
    }

    public Budget budget() {
        return budget;
    }

    public int spentOp() {
        return spentOp;
    }

    public int freeOp() {
        return Math.max(0, budget.totalOp() - spentOp);
    }

    public int opCostFor(SkillNode node) {
        return node.getId().equals(rootId) ? 0 : budget.opCostPerNode();
    }

    public Verdict allocation(SkillNode node) {
        NodeVerdicts verdicts = verdictsFor(node);
        if (verdicts.allocation == null) {
            verdicts.allocation = computeAllocation(node);
        }
        return verdicts.allocation;
    }

    public Verdict allocation(SkillNode node, SkillType option) {
        if (option == null && !offersOptions(node)) {
            return allocation(node);
        }
        NodeVerdicts verdicts = verdictsFor(node);
        if (verdicts.optionAllocations == null) {
            verdicts.optionAllocations = new HashMap<>();
        }
        return verdicts.optionAllocations.computeIfAbsent(optionKey(option), key -> {
            Verdict placement = placement(node);
            return placement.allowed() ? allocationReservation(node, option, eligibility(node, option)) : placement;
        });
    }

    public Verdict eligibility(SkillNode node, SkillType option) {
        NodeVerdicts verdicts = verdictsFor(node);
        if (verdicts.optionEligibilities == null) {
            verdicts.optionEligibilities = new HashMap<>();
        }
        return verdicts.optionEligibilities.computeIfAbsent(optionKey(option),
                key -> Verdict.fromBlock(NodeEligibility.check(checkedNode(node), option, eligibility, this::conflictFor)));
    }

    private AllocatedNode conflictFor(AllocatedNode candidate) {
        return conflictsByCandidateTypes.computeIfAbsent(candidate.conflictKey(),
                key -> Optional.ofNullable(NodeEligibility.firstConflict(candidate, eligibility.allocated()))).orElse(null);
    }

    public boolean offersOptions(SkillNode node) {
        return node.offersOptions(data);
    }

    public SkillItemCost itemCost(SkillNode node, SkillType option) {
        return NodeEligibility.itemCost(checkedNode(node), option);
    }

    public Verdict grant(SkillNode node) {
        return grantVerdictsByNodeId.computeIfAbsent(node.getId(), id -> {
            if (data.isAllocated(node.getId())) {
                return Verdict.refused(Refusal.ALREADY_ALLOCATED);
            }
            Verdict eligibilityVerdict = eligibility(node, null);
            boolean onlyItemCost = eligibilityVerdict.block() != null && eligibilityVerdict.block().kind() == NodeEligibility.Kind.ITEM_COST;
            return onlyItemCost ? Verdict.GRANTED : eligibilityVerdict;
        });
    }

    public Set<String> grantOnlyNodeIds() {
        if (grantOnlyNodeIds == null) {
            grantOnlyNodeIds = TreeReach.grantOnlyNodeIds(data, topology, rootId);
        }
        return grantOnlyNodeIds;
    }

    public Verdict deallocation(SkillNode node) {
        NodeVerdicts verdicts = verdictsFor(node);
        if (verdicts.deallocation == null) {
            verdicts.deallocation = computeDeallocation(node);
        }
        return verdicts.deallocation;
    }

    public Verdict optionSwitch(SkillNode node, SkillType option) {
        NodeVerdicts verdicts = verdictsFor(node);
        if (verdicts.optionSwitches == null) {
            verdicts.optionSwitches = new HashMap<>();
        }
        return verdicts.optionSwitches.computeIfAbsent(optionKey(option), key -> computeOptionSwitch(node, option));
    }

    public List<SkillType> options(SkillNode node) {
        List<SkillType> options = new ArrayList<>();
        if (!offersOptions(node)) {
            return options;
        }
        for (String optionId : node.getType().getChoiceOptionIds()) {
            SkillType option = SkillTree.getType(optionId);
            if (option != null) {
                options.add(option);
            }
        }
        return options;
    }

    private Verdict computeAllocation(SkillNode node) {
        if (!offersOptions(node)) {
            Verdict placement = placement(node);
            return placement.allowed() ? allocationReservation(node, null, eligibility(node, null)) : placement;
        }
        Verdict firstRefusal = null;
        for (SkillType option : options(node)) {
            Verdict optionVerdict = allocation(node, option);
            if (optionVerdict.allowed()) {
                return Verdict.GRANTED;
            }
            if (firstRefusal == null) {
                firstRefusal = optionVerdict;
            }
        }
        return firstRefusal != null ? firstRefusal : allocation(node, null);
    }

    private Verdict placement(SkillNode node) {
        if (data.isAllocated(node.getId())) {
            return Verdict.refused(Refusal.ALREADY_ALLOCATED);
        }
        if (ResearchStationNodes.isStationNode(node)) {
            return Verdict.refused(Refusal.STATION_SUBSYSTEM);
        }
        if (!isConnected(node)) {
            return Verdict.refused(Refusal.NOT_CONNECTED);
        }
        if (ShipTrees.usedNodeSlots(data) >= budget.maxAllocatedNodes()) {
            return Verdict.refused(Refusal.NODE_CAP);
        }
        int opCost = opCostFor(node);
        if (opCost > 0 && data.getBankedFreeAllocations() <= 0 && spentOp + opCost > budget.totalOp()) {
            return Verdict.refused(Refusal.OUT_OF_OP);
        }
        return Verdict.GRANTED;
    }

    private boolean isConnected(SkillNode node) {
        if (node.getType().getTier() == SkillTier.WORMHOLE_EXIT) {
            return false;
        }
        if (node.getConnectedNodeIds().isEmpty() || RadiusUniques.of(data).entersFreely(node.getId())) {
            return true;
        }
        for (String connectedId : node.getConnectedNodeIds()) {
            if (data.isSatisfied(connectedId, rootId) && !grantOnlyNodeIds().contains(connectedId)) {
                return true;
            }
        }
        return false;
    }

    private Verdict computeDeallocation(SkillNode node) {
        if (!data.isAllocated(node.getId())) {
            return Verdict.refused(Refusal.NOT_ALLOCATED);
        }
        if (node.getId().equals(rootId)) {
            return Verdict.refused(Refusal.STARTING_ROOT);
        }
        if (ResearchStationNodes.isStationNode(node)) {
            return Verdict.refused(Refusal.STATION_SUBSYSTEM);
        }
        if (grantOnlyNodeIds().contains(node.getId())) {
            return Verdict.refused(Refusal.HELD_BY_SUBROUTINE);
        }
        NodeEligibility.LogisticsRule logistics = eligibility.logistics();
        if (logistics != null && !logistics.changesAllowed() && LogisticsNodes.isLogistics(node, data)) {
            return Verdict.refused(Refusal.LOGISTICS_UNDOCKED);
        }
        if (!TreeReach.canDeallocate(data, node, topology, rootId)) {
            return Verdict.refused(Refusal.STRANDS_NODES);
        }
        return Verdict.GRANTED;
    }

    private Verdict computeOptionSwitch(SkillNode node, SkillType option) {
        if (!data.isAllocated(node.getId())) {
            return Verdict.refused(Refusal.NOT_ALLOCATED);
        }
        if (option != null && option.getId().equals(data.getChoiceSelection(node.getId()))) {
            return Verdict.refused(Refusal.SAME_OPTION);
        }
        Verdict verdict = Verdict.fromBlock(NodeEligibility.check(checkedNode(node), option, eligibility.excluding(node.getId(), data)));
        boolean relevant = touchesReservation(selectedType(node)) || touchesReservation(option);
        return reservation(verdict, relevant, FluxReservationPreview.Action.CHOOSE_OPTION, copy -> ShipTrees.selectOption(copy, node, option, opCostFor(node)));
    }

    private Verdict allocationReservation(SkillNode node, SkillType option, Verdict verdict) {
        boolean relevant = touchesReservation(checkedNode(node).getType()) || touchesReservation(option) || doctrineTouchesReservation(node);
        return reservation(verdict, relevant, FluxReservationPreview.Action.ALLOCATE_NODE, copy -> ShipTrees.allocate(copy, node, option, opCostFor(node)));
    }

    private Verdict reservation(Verdict verdict, boolean relevant, FluxReservationPreview.Action action, Consumer<ShipSkillData> change) {
        if (!verdict.allowed() || reservationGuard == null || !relevant && !reservationGuard.reactsToAffinity()) {
            return verdict;
        }
        FluxReservationPreview.Change preview = reservationGuard.preview(change);
        return preview.pushesOverLimit() ? new Verdict(Refusal.OVER_RESERVED, null, preview.refusal(action)) : verdict;
    }

    private SkillType selectedType(SkillNode node) {
        String selectedOptionId = data.getChoiceSelection(node.getId());
        SkillType selected = selectedOptionId == null ? null : SkillTree.getType(selectedOptionId);
        return selected != null ? selected : checkedNode(node).getType();
    }

    private boolean doctrineTouchesReservation(SkillNode node) {
        ShipFacts shipFacts = eligibility.shipFacts();
        return shipFacts != null && DoctrineOverrides.addedEffects(data, node, shipFacts.hullSize()).stream()
                .anyMatch(effect -> FluxReservation.affectsReservedPercent(effect.effect()));
    }

    private static boolean touchesReservation(SkillType type) {
        return type != null && type.hasAnyEffect(FluxReservation::affectsReservedPercent);
    }

    private SkillNode checkedNode(SkillNode node) {
        return DoctrineOverrides.asRewritten(data, node);
    }

    private NodeVerdicts verdictsFor(SkillNode node) {
        return verdictsByNodeId.computeIfAbsent(node.getId(), id -> new NodeVerdicts());
    }

    private static String optionKey(SkillType option) {
        return option == null ? "" : option.getId();
    }
}
