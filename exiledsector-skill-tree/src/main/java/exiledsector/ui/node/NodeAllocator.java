package exiledsector.ui.node;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.DockedStorage;
import exiledsector.items.doctrine.DoctrineRevertConflicts;
import exiledsector.items.doctrine.DoctrineRevertRelease;
import exiledsector.skills.allocation.FluxReservationPreview;
import exiledsector.skills.allocation.LogisticsDocking;
import exiledsector.effectsource.OpReserveParity;
import exiledsector.effectsource.phantom.PhantomConflictWatch;
import exiledsector.effectsource.PlayerShipFacts;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.SocketCustody;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.HullForms;
import exiledsector.skills.hullmod.HullModNames;
import exiledsector.skills.shiptree.ItemCostLedger;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.integration.NodeIntegration;
import exiledsector.skills.allocation.ReleasedNodes;
import exiledsector.skills.AiSubsystemAccess;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.allocation.RespecPlan;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.allocation.CostItems;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.TreeReach;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.ShipOpBudget;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.ui.refit.ShipEditSession;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class NodeAllocator {

    private static final String BEST_OF_THE_BEST_SKILL_ID = "best_of_the_best";

    static final class Snapshot {

        private final ShipSkillData skillData;
        private final ShipOpBudget opBudget;
        private final int statsRevision;
        private final int dataRevision;
        private final Set<String> hiddenNodeIds;
        private final Set<String> concealedNodeIds;
        private final AllocationCheck gate;
        private final RefusalDescriber describer;
        private final Map<String, String> reasonsByKey = new HashMap<>();
        private final Map<String, List<NodeGrantStatus>> grantStatusesBySocketId = new HashMap<>();
        private final Map<String, String> shownGhostItemIdsBySocketId = new HashMap<>();

        Snapshot(ShipSkillData skillData, ShipOpBudget opBudget, int statsRevision, Set<String> hiddenNodeIds, Set<String> concealedNodeIds,
                 AllocationCheck gate, RefusalDescriber describer) {
            this.skillData = skillData;
            this.opBudget = opBudget;
            this.statsRevision = statsRevision;
            this.dataRevision = skillData.revision();
            this.hiddenNodeIds = hiddenNodeIds;
            this.concealedNodeIds = concealedNodeIds;
            this.gate = gate;
            this.describer = describer;
        }

        ShipSkillData skillData() {
            return skillData;
        }

        String satisfiedRootId() {
            return gate.rootId();
        }

        ShipOpBudget opBudget() {
            return opBudget;
        }

        int totalOpBudget() {
            return gate.budget().totalOp();
        }

        int opCostPerNode() {
            return gate.budget().opCostPerNode();
        }

        int maxAllocatedNodes() {
            return gate.budget().maxAllocatedNodes();
        }

        int statsRevision() {
            return statsRevision;
        }

        AllocationCheck gate() {
            return gate;
        }

        boolean canAllocate(SkillNode node) {
            return gate.allocation(node).allowed();
        }

        boolean isHidden(SkillNode node) {
            return hiddenNodeIds.contains(node.getId());
        }

        boolean isConcealed(SkillNode node) {
            return concealedNodeIds.contains(node.getId());
        }

        Item ghostItem(SkillNode socket) {
            String socketId = socket.getId();
            if (socket.getType().getTier() != SkillTier.SOCKET || skillData.isAllocated(socketId) || skillData.getGhostedItem(socketId) == null) {
                return null;
            }
            String itemId = shownGhostItemIdsBySocketId.computeIfAbsent(socketId, id -> shownGhostItemId(skillData.getGhostedItem(id)));
            return itemId.isEmpty() ? null : ItemStore.lookup(itemId);
        }

        private static String shownGhostItemId(String ghostedItemId) {
            Item item = ItemStore.lookup(ghostedItemId);
            return item == null || SocketCustody.isInstalled(item) ? "" : ghostedItemId;
        }

        boolean isCurrent(ShipSkillData currentData) {
            return currentData == skillData && currentData.revision() == dataRevision;
        }

        String refusalReason(SkillNode node) {
            if (isHidden(node) || skillData.isAllocated(node.getId())) {
                return null;
            }
            return allocationRefusalReason(node, null);
        }

        String allocationRefusalReason(SkillNode node, SkillType option) {
            if (option == null) {
                return reason(node.getId(), gate.allocation(node), null);
            }
            return reason(node.getId() + '/' + option.getId(), gate.allocation(node, option), null);
        }

        String optionRefusalReason(SkillNode node, SkillType option) {
            if (!skillData.isAllocated(node.getId())) {
                return allocationRefusalReason(node, option);
            }
            return reason(node.getId() + '/' + option.getId(), gate.optionSwitch(node, option), ItemCostLedger.paidItemCost(skillData, node.getId()));
        }

        private String reason(String key, AllocationCheck.Verdict verdict, SkillItemCost refund) {
            if (!verdict.worthExplaining()) {
                return null;
            }
            return reasonsByKey.computeIfAbsent(key, ignored -> describer.describe(verdict, gate, refund));
        }

        List<NodeGrantStatus> nodeGrantStatuses(String socketId) {
            return grantStatusesBySocketId.computeIfAbsent(socketId, this::computeNodeGrantStatuses);
        }

        NodeGrantStatus nodeGrantStatus(String socketId, String nodeId) {
            return NodeGrantStatus.find(nodeGrantStatuses(socketId), nodeId);
        }

        private List<NodeGrantStatus> computeNodeGrantStatuses(String socketId) {
            List<String> grantedNodeIds = ShipTreeLinks.grantedNodesBySocket(skillData).getOrDefault(socketId, List.of());
            List<NodeGrantStatus> statuses = new ArrayList<>(grantedNodeIds.size());
            for (String grantedNodeId : grantedNodeIds) {
                statuses.add(computeNodeGrantStatus(socketId, grantedNodeId));
            }
            return List.copyOf(statuses);
        }

        private NodeGrantStatus computeNodeGrantStatus(String socketId, String grantedNodeId) {
            if (SkillTree.getDeclared(grantedNodeId) == null) {
                return NodeGrantStatus.of(grantedNodeId, NodeGrantStatus.State.UNKNOWN_NODE);
            }
            SkillNode grantedNode = SkillTree.get(grantedNodeId);
            if (grantedNode == null) {
                return NodeGrantStatus.of(grantedNodeId, NodeGrantStatus.State.VOLUME_OFF);
            }
            if (skillData.isAllocated(grantedNodeId)) {
                if (!skillData.isGrantFree(grantedNodeId)) {
                    return NodeGrantStatus.of(grantedNodeId, NodeGrantStatus.State.BY_PATH);
                }
                String grantingSocketId = ShipTreeLinks.grantingSocket(skillData, grantedNodeId);
                return grantingSocketId == null || grantingSocketId.equals(socketId) ? NodeGrantStatus.of(grantedNodeId, NodeGrantStatus.State.ACTIVE)
                        : NodeGrantStatus.of(grantedNodeId, NodeGrantStatus.State.DUPLICATE);
            }
            AllocationCheck.Verdict verdict = gate.grant(grantedNode);
            if (verdict.allowed()) {
                return NodeGrantStatus.of(grantedNodeId, NodeGrantStatus.State.READY);
            }
            return new NodeGrantStatus(grantedNodeId, NodeGrantStatus.State.INELIGIBLE, reason("grant/" + grantedNodeId, verdict, null));
        }
    }

    private final FleetMemberAPI fleetMember;
    private final ShipVariantAPI shipVariant;
    private final Supplier<SkillNode> startingRootSupplier;
    private final ShipEditSession shipEdit;
    private boolean variantHullModsRefreshed;
    private String pendingRefusal;

    NodeAllocator(FleetMemberAPI fleetMember, ShipVariantAPI shipVariant, Supplier<SkillNode> startingRootSupplier) {
        this.fleetMember = fleetMember;
        this.shipVariant = shipVariant;
        this.startingRootSupplier = startingRootSupplier;
        this.shipEdit = new ShipEditSession(fleetMember, shipVariant);
    }

    ShipSkillData data() {
        return ShipSkillDataManager.get(fleetMember.getId());
    }

    String satisfiedRootId() {
        SkillNode root = startingRootSupplier.get();
        return root == null ? null : root.getId();
    }

    String shipId() {
        return fleetMember.getId();
    }

    ShipProfile currentFit() {
        return shipEdit.currentFit();
    }

    int opCostPerNode() {
        return SkillNodeOpCost.perNode(fleetMember.getHullSpec());
    }

    private boolean isStartingRoot(SkillNode node) {
        SkillNode root = startingRootSupplier.get();
        return root != null && node.getId().equals(root.getId());
    }

    List<String> hullModNamesLostOnDoctrineRemoval(SkillNode socket) {
        return socket == null ? List.of() : DoctrineRevertConflicts.hullModNamesLostOnRemoval(data(), shipVariant, socket.getId());
    }

    Snapshot snapshot() {
        refreshVariantHullModsOnce();
        ShipSkillData skillData = data();
        ShipOpBudget opBudget = ShipOpBudget.of(fleetMember, shipVariant);
        int opCostPerNode = SkillNodeOpCost.perNode(fleetMember.getHullSpec());
        int reservedOp = OpReserveParity.reservedOp(shipVariant);
        OpReserveParity.warnIfOutOfSync(fleetMember, shipVariant, ShipTrees.getSpentOp(skillData, opCostPerNode), reservedOp, "while allocating nodes");
        int totalOpBudget = OpReserveParity.availableOp(opBudget, reservedOp);
        AllocationCheck.Budget budget = new AllocationCheck.Budget(totalOpBudget, opCostPerNode, ShipLevelConfig.maxAllocatedNodes());
        AllocationCheck gate = AllocationCheck.forPlayerShip(skillData, PlayerShipFacts.of(fleetMember, shipVariant), satisfiedRootId(), budget,
                NodeAllocator::heldByPlayer, LogisticsDocking.canChangeNow())
                .guardingReservation(FluxReservationPreview.guard(fleetMember, shipVariant, skillData));
        Set<String> hiddenNodeIds = new HashSet<>();
        Set<String> concealedNodeIds = new HashSet<>();
        collectUnseenNodeIds(skillData, hiddenNodeIds, concealedNodeIds);
        return new Snapshot(skillData, opBudget, shipEdit.revision(), hiddenNodeIds, concealedNodeIds, gate, this::describe);
    }

    Snapshot planningSnapshot(ShipSkillData planData, Snapshot liveSnapshot) {
        ShipSkillData liveData = liveSnapshot.skillData();
        AllocationCheck.Budget budget = new AllocationCheck.Budget(Integer.MAX_VALUE, 0, ShipLevelConfig.maxAllocatedNodes());
        ShipFacts shipFacts = PlayerShipFacts.of(fleetMember, shipVariant);
        DoctrineOverrides.forget(planData);
        NodeEligibility.Context eligibility = NodeEligibility.Context.forShip(planData, shipFacts,
                SkillTypeUnlockStatus.lockedFor(liveData), itemId -> Double.MAX_VALUE);
        AllocationCheck gate = new AllocationCheck(planData, SkillTree.topology(), satisfiedRootId(), budget, eligibility);
        return new Snapshot(planData, liveSnapshot.opBudget(), liveSnapshot.statsRevision(), liveSnapshot.hiddenNodeIds,
                liveSnapshot.concealedNodeIds, gate, this::describe);
    }

    private static void collectUnseenNodeIds(ShipSkillData skillData, Set<String> hiddenNodeIds, Set<String> concealedNodeIds) {
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            if (NodeGates.isUnseen(node, skillData)) {
                hiddenNodeIds.add(node.getId());
                if (NodeGates.isConcealed(node, skillData)) {
                    concealedNodeIds.add(node.getId());
                }
            }
        }
    }

    boolean allocate(SkillNode node, SkillType option, Snapshot snapshot) {
        AllocationCheck gate = snapshot.gate();
        SkillItemCost itemCost = gate.itemCost(node, option);
        if (refusedForReservation(gate.allocation(node, option))
                || !gate.allocation(node, option).allowed() || itemCost != null && heldByPlayer(itemCost.itemId()) < itemCost.quantity()) {
            return false;
        }
        ShipSkillData skillData = snapshot.skillData();
        ShipTrees.allocate(skillData, node, option, gate.opCostFor(node));
        chargeItems(skillData, node.getId(), itemCost);
        return changed(true);
    }

    boolean switchOption(SkillNode node, SkillType option, Snapshot snapshot) {
        AllocationCheck gate = snapshot.gate();
        if (refusedForReservation(gate.optionSwitch(node, option)) || !gate.optionSwitch(node, option).allowed()) {
            return false;
        }
        ShipSkillData skillData = snapshot.skillData();
        SkillItemCost refund = ItemCostLedger.paidItemCost(skillData, node.getId());
        SkillItemCost itemCost = gate.itemCost(node, option);
        if (itemCost != null && heldByPlayer(itemCost.itemId()) + refundOf(refund, itemCost.itemId()) < itemCost.quantity()) {
            return false;
        }
        if (refund != null) {
            ItemCostLedger.takePaidItemCost(skillData, node.getId());
            refund.refundToPlayer();
        }
        ShipTrees.selectOption(skillData, node, option, gate.opCostFor(node));
        chargeItems(skillData, node.getId(), itemCost);
        return changed(true);
    }

    boolean deallocate(SkillNode node, Snapshot snapshot) {
        if (!snapshot.gate().deallocation(node).allowed()) {
            return false;
        }
        ShipTrees.release(snapshot.skillData(), SkillTree.topology(), satisfiedRootId(), List.of(node)).refundToPlayer();
        return changed(true);
    }

    boolean integrate(SkillNode node) {
        if (AiSubsystemNodes.isIntegrationNode(node)) {
            return changed(integrateAiSubsystem(node));
        }
        return changed(NodeIntegration.integrate(data(), node, fleetMember.getShipName()));
    }

    AiSubsystemAccess aiSubsystemAccess() {
        return AiSubsystemAccess.of(shipVariant, data());
    }

    private boolean integrateAiSubsystem(SkillNode integrationNode) {
        ShipSkillData skillData = data();
        if (!aiSubsystemAccess().allowsIntegration() || skillData.isIntegrated(integrationNode.getId())) {
            return false;
        }
        boolean grantedHere = !skillData.isAllocated(integrationNode.getId());
        if (grantedHere) {
            ShipTrees.allocateGranted(skillData, integrationNode);
        }
        if (NodeIntegration.integrate(skillData, integrationNode, fleetMember.getShipName())) {
            return true;
        }
        if (grantedHere) {
            ShipTrees.deallocate(skillData, integrationNode);
        }
        return false;
    }

    boolean selectSubsystem(SkillNode subsystem, Snapshot snapshot) {
        ShipSkillData skillData = snapshot.skillData();
        if (!AiSubsystemNodes.isSubsystem(subsystem) || skillData.isAllocated(subsystem.getId())
                || !AiSubsystemNodes.isActive(skillData, aiSubsystemAccess().isFree()) || !snapshot.gate().grant(subsystem).allowed()) {
            return false;
        }
        AiSubsystemNodes.select(skillData, subsystem);
        return changed(true);
    }

    boolean releaseSubsystem() {
        return changed(AiSubsystemNodes.release(data()));
    }

    boolean syncAiSubsystems() {
        ShipSkillData skillData = data();
        HullForms.bindHull(skillData, shipVariant);
        return changed(AiSubsystemNodes.sync(skillData, aiSubsystemAccess().isFree()));
    }

    void applyIntegrationReset() {
        changed(true);
    }

    boolean socketItem(SkillNode node, String itemId) {
        ShipSkillData skillData = data();
        Set<String> reachableBefore = reachable(skillData);
        if (!skillData.socketItem(node.getId(), itemId)) {
            return false;
        }
        releaseStranded(skillData, reachableBefore);
        ShipTrees.openAnchorWormholes(skillData, ShipLevelConfig.maxAllocatedNodes());
        ShipSkillDataManager.all().values().forEach(shipData -> shipData.forgetGhostsOf(itemId));
        return changed(true);
    }

    boolean clearGhost(SkillNode socket) {
        return changed(data().clearGhostedItem(socket.getId()) != null);
    }

    boolean unsocketItem(SkillNode node) {
        ShipSkillData skillData = data();
        if (skillData.getSocketedItem(node.getId()) == null) {
            return false;
        }
        ShipTrees.unsocket(skillData, SkillTree.topology(), satisfiedRootId(), List.of(node.getId())).refundToPlayer();
        return changed(true);
    }

    boolean openAnchorWormholes() {
        return changed(!ShipTrees.openAnchorWormholes(data(), ShipLevelConfig.maxAllocatedNodes()).isEmpty());
    }

    boolean grantSocketedNodes() {
        ShipSkillData skillData = data();
        ReleasedNodes ungranted = ShipTrees.releaseUngrantedFreeNodes(skillData, SkillTree.topology(), satisfiedRootId());
        ungranted.refundToPlayer();
        boolean changedAny = !ungranted.nodeIds().isEmpty();
        Map<String, List<String>> grantedNodesBySocket = ShipTreeLinks.grantedNodesBySocket(skillData);
        if (grantedNodesBySocket.isEmpty()) {
            NodeGrantStatus.rememberForShip(fleetMember.getId(), Map.of());
            return changed(changedAny);
        }
        Set<String> grantedNodeIds = new LinkedHashSet<>();
        grantedNodesBySocket.values().forEach(grantedNodeIds::addAll);
        Snapshot current = null;
        for (String grantedNodeId : grantedNodeIds) {
            SkillNode grantedNode = SkillTree.get(grantedNodeId);
            if (grantedNode == null || skillData.isAllocated(grantedNodeId)) {
                continue;
            }
            if (current == null) {
                current = snapshot();
            }
            if (current.gate().grant(grantedNode).allowed()) {
                ShipTrees.allocateGranted(skillData, grantedNode);
                changedAny = true;
                current = null;
            }
        }
        boolean changed = changed(changedAny);
        rememberGrantStatuses(skillData, changedAny || current == null ? snapshot() : current);
        return changed;
    }

    private void rememberGrantStatuses(ShipSkillData skillData, Snapshot snapshot) {
        Map<String, List<NodeGrantStatus>> statusesByItemId = new LinkedHashMap<>();
        for (String socketId : ShipTreeLinks.grantedNodesBySocket(skillData).keySet()) {
            String itemId = skillData.getSocketedItem(socketId);
            if (itemId != null) {
                statusesByItemId.put(itemId, snapshot.nodeGrantStatuses(socketId));
            }
        }
        NodeGrantStatus.rememberForShip(fleetMember.getId(), statusesByItemId);
    }

    String takePendingRefusal() {
        String refusal = pendingRefusal;
        pendingRefusal = null;
        return refusal;
    }

    String socketReservationRefusal(SkillNode socket, String itemId, FluxReservationPreview.Action action) {
        return reservationRefusal(action, planned -> {
            planned.socketItem(socket.getId(), itemId);
            for (String grantedId : ShipTreeLinks.grantedNodesBySocket(planned).getOrDefault(socket.getId(), List.of())) {
                SkillNode granted = SkillTree.get(grantedId);
                if (granted != null && !planned.isAllocated(grantedId)) {
                    ShipTrees.allocateGranted(planned, granted);
                }
            }
        });
    }


    String socketEditLogisticsRefusal(Consumer<ShipSkillData> socketChange) {
        if (LogisticsDocking.canChangeNow()) {
            return null;
        }
        ShipSkillData skillData = data();
        String rootId = satisfiedRootId();
        Set<String> released = previewRelease(socketChange.andThen(planned -> ShipTrees.releaseUngrantedFreeNodes(planned, SkillTree.topology(), rootId)));
        for (String releasedId : released) {
            if (LogisticsNodes.isLogistics(SkillTree.get(releasedId), skillData)) {
                return Translation.text("socketable.logisticsUndocked");
            }
        }
        return null;
    }

    void rememberRefusal(String refusal) {
        if (refusal != null) {
            pendingRefusal = refusal;
        }
    }

    private String reservationRefusal(FluxReservationPreview.Action action, Consumer<ShipSkillData> change) {
        return FluxReservationPreview.of(fleetMember, shipVariant, data(), change).refusal(action);
    }

    private boolean refusedForReservation(AllocationCheck.Verdict verdict) {
        if (verdict.refusal() != AllocationCheck.Refusal.OVER_RESERVED) {
            return false;
        }
        pendingRefusal = verdict.reservationRefusal();
        return true;
    }

    Set<String> previewRelease(Consumer<ShipSkillData> change) {
        ShipFacts shipFacts = PlayerShipFacts.of(fleetMember, shipVariant);
        String rootId = satisfiedRootId();
        return ShipTrees.previewRelease(data(), SkillTree.topology(), rootId,
                change.andThen(planned -> DoctrineRevertRelease.release(planned, shipFacts, SkillTree.topology(), rootId)));
    }

    private Set<String> reachable(ShipSkillData skillData) {
        return TreeReach.reachableAllocatedNodeIds(skillData, SkillTree.topology(), satisfiedRootId());
    }

    private void releaseStranded(ShipSkillData skillData, Set<String> reachableBefore) {
        ShipTrees.releaseNewlyStranded(skillData, SkillTree.topology(), satisfiedRootId(), reachableBefore).refundToPlayer();
    }

    boolean chooseStartingRoot(SkillNode root) {
        return changed(StartingRoots.choose(data(), root));
    }

    boolean canUnchooseStartingRoot(SkillNode node) {
        return isStartingRoot(node) && StartingRoots.canUnchoose(data());
    }

    boolean unchooseStartingRoot(SkillNode node) {
        return changed(canUnchooseStartingRoot(node) && StartingRoots.unchoose(data()));
    }

    List<SkillNode> respecPlan(SkillNode node) {
        return RespecPlan.of(data(), SkillTree.topology(), satisfiedRootId(), node);
    }

    boolean applyPendingPhantomConflicts() {
        return changed(PhantomConflictWatch.hasPendingReverts() && PhantomConflictWatch.applyPendingReverts(fleetMember.getId()));
    }

    private boolean changed(boolean applied) {
        if (!shipEdit.changed(applied)) {
            return false;
        }
        variantHullModsRefreshed = true;
        return true;
    }

    private static double heldByPlayer(String itemId) {
        return CostItems.heldAcross(DockedStorage.withPlayerFleetCargo(), itemId);
    }

    private static float refundOf(SkillItemCost refund, String itemId) {
        return refund != null && refund.itemId().equals(itemId) ? refund.quantity() : 0f;
    }

    private static void chargeItems(ShipSkillData skillData, String nodeId, SkillItemCost itemCost) {
        List<CargoAPI> cargoes = DockedStorage.withPlayerFleetCargo();
        if (itemCost == null || cargoes.isEmpty()) {
            return;
        }
        CostItems.removeAcross(cargoes, itemCost.itemId(), itemCost.quantity());
        ItemCostLedger.recordPaidItemCost(skillData, nodeId, itemCost);
    }

    private void refreshVariantHullModsOnce() {
        if (variantHullModsRefreshed) {
            return;
        }
        variantHullModsRefreshed = true;
        fleetMember.setStatUpdateNeeded(true);
        fleetMember.updateStats();
        ShipTreeSync.syncVariant(fleetMember, shipVariant);
    }

    private static String bestOfTheBestName() {
        SkillSpecAPI spec = Global.getSettings().getSkillSpec(BEST_OF_THE_BEST_SKILL_ID);
        return spec == null ? BEST_OF_THE_BEST_SKILL_ID : spec.getName();
    }

    interface RefusalDescriber {
        String describe(AllocationCheck.Verdict verdict, AllocationCheck gate, SkillItemCost refund);
    }

    private String describe(AllocationCheck.Verdict verdict, AllocationCheck gate, SkillItemCost refund) {
        return switch (verdict.refusal()) {
            case NODE_CAP -> Translation.msg("node.block.nodeCap").arg("maxNodes", gate.budget().maxAllocatedNodes()).text();
            case OUT_OF_OP -> Translation.msg("node.block.outOfOp").arg("cost", gate.budget().opCostPerNode()).arg("free", gate.freeOp()).text();
            case INELIGIBLE -> describe(verdict.block(), refund);
            case OVER_RESERVED -> verdict.reservationRefusal();
            default -> null;
        };
    }

    private String describe(NodeEligibility.Block block, SkillItemCost refund) {
        return switch (block.kind()) {
            case LOCKED -> Translation.text("node.block.locked");
            case INVALID_OPTION -> Translation.text("node.block.invalidOption");
            case WRONG_HULL_SIZE -> Translation.text("node.block.wrongHullSize");
            case UNMET_HULL_REQUIREMENT, UNMET_SHIP_REQUIREMENT -> Translation.text("node.requires." + block.detail());
            case HULL_MOD_CONFLICT -> shipVariant.hasHullMod(block.detail())
                    ? Translation.msg("node.block.hullModInstalled").arg("hullmod", HullModNames.displayName(block.detail())).text()
                    : Translation.msg("node.block.deactivatedSMod").arg("hullmod", HullModNames.displayName(block.detail()))
                            .arg("skill", bestOfTheBestName()).text();
            case LEARNED_CONFLICT -> block.detail() == null ? Translation.text("node.block.learnedHullConflict")
                    : Translation.msg("node.block.learnedConflict").arg("hullmod", HullModNames.displayName(block.detail())).text();
            case TYPE_CONFLICT -> Translation.msg("node.block.typeAllocated").arg("node", block.conflictingType().getDisplayName()).text();
            case EFFECT_BLOCK -> block.detail();
            case LOGISTICS_CAP -> Translation.text("node.block.logisticsCap");
            case LOGISTICS_UNDOCKED -> Translation.text("node.block.logisticsUndocked");
            case ITEM_COST -> Translation.msg("node.block.itemCost").arg("quantity", block.itemCost().formattedQuantity())
                    .arg("item", block.itemCost().itemName())
                    .arg("have", SkillItemCost.formatQuantity((float) heldByPlayer(block.itemCost().itemId())
                            + refundOf(refund, block.itemCost().itemId())))
                    .text();
        };
    }
}
