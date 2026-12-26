package exiledsector.ui.node;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.phantom.PhantomConflictWatch;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.items.subroutine.NodeGrantLinks;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.AllocationPath;
import exiledsector.skills.allocation.AnchorRoute;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.shiptree.WormholePartners;
import exiledsector.skills.layout.TreeTopology;
import exiledsector.skills.progression.ShipOpBudget;
import exiledsector.skills.template.AutoAllocateRun;
import exiledsector.skills.template.AutoAllocateSetting;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.StepVerdict;
import exiledsector.skills.template.TemplateAnchors;
import exiledsector.skills.template.TemplateBridge;
import exiledsector.skills.template.TemplateCapture;
import exiledsector.skills.template.TemplateStep;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.ui.SkillTreeSounds;
import lunalib.lunaRefit.BaseRefitButton;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

public final class TreeAllocationSession {

    private final BaseRefitButton refitButton;
    private final NodeSearch nodeSearch;
    private final NodeAllocator allocator;
    private final TemplateStepExecutor stepExecutor;
    private final Function<TemplateStep, StepVerdict> attemptStep;
    private final BooleanSupplier pointsLeftCheck;
    private final Predicate<SkillType> choicePickerOptionUsable = this::isChoicePickerOptionUsable;
    private final ReleaseConfirmation releaseConfirmation = new ReleaseConfirmation();
    private final PlanningMode planning;
    private final SocketActions sockets;
    private final IntegrationHolds integration;
    private final Random pathRandom = new Random();

    private TreeFeedback feedback = TreeFeedback.NONE;
    private StartingRootChoice rootChoice;
    private NodeAllocator.Snapshot allocationSnapshot;
    private SkillType lastChosenOption;
    private SkillNode choicePickerNode;
    private SkillTreeTemplate template;
    private Set<String> templateNodeIds = Set.of();
    private NodeAllocator.Snapshot slotCountSnapshot;
    private Set<String> slotCountTemplateNodeIds;
    private int plannedNodeSlotCount;
    private List<SkillType> templateSelections = List.of();
    private AutoAllocateRun.Summary lastRunSummary;

    public TreeAllocationSession(FleetMemberAPI member, ShipVariantAPI variant, BaseRefitButton refitButton, NodeSearch nodeSearch) {
        this.refitButton = refitButton;
        this.nodeSearch = nodeSearch;
        this.rootChoice = initialRootChoice(ShipSkillDataManager.get(member.getId()));
        this.allocator = new NodeAllocator(member, variant, () -> rootChoice.rootForAllocation());
        this.stepExecutor = new TemplateStepExecutor(allocator, this::snapshot, node -> settleAllocation(),
                AutoAllocateSetting::freeAllocationsOnly);
        this.attemptStep = stepExecutor::attempt;
        this.pointsLeftCheck = stepExecutor::hasPointsLeft;
        this.planning = new PlanningMode(this, allocator);
        this.sockets = new SocketActions(this, allocator, releaseConfirmation);
        this.integration = new IntegrationHolds(this, allocator, planning);
        WormholeAnchorLinks.refresh();
        NodeGrantLinks.refresh();
        allocator.settleSockets();
    }

    static SkillTreeSounds.NodeSize allocationSound(SkillTier tier) {
        return switch (tier) {
            case KEYSTONE, ROOT -> SkillTreeSounds.NodeSize.LARGE;
            case NOTABLE, WORMHOLE, WORMHOLE_EXIT, STABLE_LOCATION -> SkillTreeSounds.NodeSize.MEDIUM;
            case SMALL, SOCKET -> SkillTreeSounds.NodeSize.SMALL;
        };
    }

    private static StartingRootChoice initialRootChoice(ShipSkillData skillData) {
        String startingRootId = StartingRoots.resolveId(skillData);
        SkillNode startingRoot = startingRootId == null ? null : SkillTree.get(startingRootId);
        if (startingRoot != null) {
            return StartingRootChoice.alreadyChosen(startingRoot);
        }
        return StartingRootChoice.pending(SkillTree.topology().roots());
    }

    public PlanningMode planning() {
        return planning;
    }

    public SocketActions sockets() {
        return sockets;
    }

    public IntegrationHolds integration() {
        return integration;
    }

    void listen(TreeFeedback treeFeedback) {
        this.feedback = treeFeedback;
    }

    TreeFeedback feedback() {
        return feedback;
    }

    StartingRootChoice rootChoice() {
        return rootChoice;
    }

    NodeAllocator.Snapshot snapshot() {
        if (allocationSnapshot == null || !allocationSnapshot.isCurrent(allocator.data())) {
            allocationSnapshot = allocator.snapshot();
        }
        return allocationSnapshot;
    }

    NodeAllocator.Snapshot viewSnapshot() {
        return planning.isActive() ? planning.snapshot() : snapshot();
    }

    Set<String> templateNodeIds() {
        return planning.isActive() ? planning.nodeIds() : templateNodeIds;
    }

    SkillNode choicePickerNode() {
        return choicePickerNode;
    }

    Predicate<SkillType> choicePickerOptionUsable() {
        return choicePickerOptionUsable;
    }

    public void advance(float amount) {
        if (allocator.changedOutsideSession()) {
            allocator.settleOutsideChange();
            allocationSnapshot = null;
            if (refitButton != null) {
                refitButton.refreshVariant();
            }
        }
        if (PhantomConflictWatch.hasPendingReverts()) {
            Set<String> allocatedBefore = allocatedNodeIds();
            if (allocator.applyPendingPhantomConflicts()) {
                afterAllocationChange(allocatedBefore, null);
                SkillTreeSounds.refused();
            }
        }
        rootChoice.advance(amount);
        releaseConfirmation.advance(amount);
        integration.advance(amount);
    }

    public SkillNode getStartingRoot() {
        return rootChoice.phase() == StartingRootChoice.Phase.CHOSEN ? rootChoice.chosen() : null;
    }

    public boolean isChoosingStartingRoot() {
        return rootChoice.phase() == StartingRootChoice.Phase.CHOOSING;
    }

    public boolean isStartingRootMoving() {
        return rootChoice.isMoving();
    }

    public boolean isStartingRootInputLocked() {
        return rootChoice.isInputLocked();
    }

    public float treeAlpha() {
        return rootChoice.treeAlpha();
    }

    public boolean isStartingRootFlyingOut() {
        return rootChoice.phase() == StartingRootChoice.Phase.FLYING;
    }

    public void hurryStartingRootFlight() {
        rootChoice.hurryFlight();
    }

    public float startingRootCameraProgress() {
        return rootChoice.cameraProgress();
    }

    public float startingRootCameraTargetX() {
        return rootChoice.cameraTargetX();
    }

    public float startingRootCameraTargetY() {
        return rootChoice.cameraTargetY();
    }

    public void chooseStartingRoot(SkillNode root) {
        Set<String> allocatedBefore = allocatedNodeIds();
        if (!isChoosingStartingRoot() || !allocator.chooseStartingRoot(root)) {
            return;
        }
        rootChoice.choose(root);
        feedback.rootChanged(root);
        afterAllocationChange(allocatedBefore, root);
    }

    private boolean unchooseStartingRoot(SkillNode root) {
        if (!allocator.unchooseStartingRoot(root)) {
            return false;
        }
        choicePickerNode = null;
        planning.stop();
        setTemplate(null);
        nodeSearch.setQuery("");
        rootChoice = StartingRootChoice.returning(SkillTree.topology().roots(), root);
        feedback.rootChanged(null);
        return true;
    }

    public boolean isAllocated(SkillNode node) {
        return allocator.data().isAllocated(node.getId());
    }

    public boolean isAllocatedOrPlanned(SkillNode node) {
        return planning.isActive() ? planning.snapshot().skillData().isAllocated(node.getId()) : isAllocated(node);
    }

    public boolean isHidden(SkillNode node) {
        return node != null && viewSnapshot().isHidden(node);
    }

    public boolean isConcealed(SkillNode node) {
        return node != null && viewSnapshot().isConcealed(node);
    }

    public boolean isLocked(SkillNode node) {
        ShipSkillData skillData = allocator.data();
        return node != null && (SkillTypeUnlockStatus.isLocked(node.getType(), skillData) || NodeGates.isLocked(node, skillData));
    }

    public SkillNode nextSearchMatch() {
        return nodeSearch.nextMatch(SkillTree.getAllNodes().values(), viewSnapshot());
    }

    String wormholePartner(SkillNode node) {
        return ShipTreeLinks.wormholePartner(allocator.data(), node);
    }

    public List<TreeTopology.WormholePair<SkillNode>> wormholePairs() {
        return ShipTreeLinks.wormholePairs(viewSnapshot().skillData(), SkillTree.topology());
    }

    public List<SkillNode> activeWormholeExits() {
        ShipSkillData liveData = allocator.data();
        List<SkillNode> exits = new ArrayList<>();
        ShipTreeLinks.anchorExitsBySocket(liveData).forEach((socketId, exitId) -> {
            SkillNode exit = SkillTree.get(exitId);
            if (exit != null && liveData.isAllocated(socketId)) {
                exits.add(exit);
            }
        });
        return exits;
    }

    public ShipOpBudget budget() {
        return snapshot().opBudget();
    }

    public int statsRevision() {
        return snapshot().statsRevision();
    }

    public int allocatedNodeCount() {
        return ShipTrees.usedNodeSlots(snapshot().skillData());
    }

    public int plannedNodeSlots() {
        NodeAllocator.Snapshot liveSnapshot = snapshot();
        Set<String> plannedTemplateNodeIds = templateNodeIds();
        if (liveSnapshot != slotCountSnapshot || plannedTemplateNodeIds != slotCountTemplateNodeIds) {
            slotCountSnapshot = liveSnapshot;
            slotCountTemplateNodeIds = plannedTemplateNodeIds;
            plannedNodeSlotCount = countPlannedNodeSlots(liveSnapshot.skillData(), plannedTemplateNodeIds);
        }
        return plannedNodeSlotCount;
    }

    private static int countPlannedNodeSlots(ShipSkillData data, Set<String> plannedTemplateNodeIds) {
        Set<String> plannedNodeIds = new HashSet<>();
        for (String nodeId : plannedTemplateNodeIds) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && !data.isAllocated(nodeId) && !AiSubsystemNodes.isAiSubsystemNode(node)
                    && !plannedNodeIds.contains(WormholePartners.pairedWith(node))) {
                plannedNodeIds.add(nodeId);
            }
        }
        return ShipTrees.usedNodeSlots(data) + plannedNodeIds.size();
    }

    public List<TemplateStep> captureTemplateSteps() {
        SkillNode root = getStartingRoot();
        return TemplateCapture.capture(snapshot().skillData(), root == null ? null : root.getId(), SkillTree.getAllNodes());
    }

    public Map<String, String> captureTemplateAnchors() {
        return TemplateAnchors.socketedOn(snapshot().skillData());
    }

    public Set<String> captureTemplateIntegrationMarks() {
        return snapshot().skillData().getIntegratedNodeIds();
    }

    public boolean isBusy() {
        return isStartingRootInputLocked();
    }

    public void clickNode(SkillNode node, boolean ctrlDown) {
        if (planning.isActive() && !isStartingRootInputLocked()) {
            planning.clickNode(node, ctrlDown);
            return;
        }
        if (isBusy()) {
            return;
        }
        Set<String> allocatedBefore = allocatedNodeIds();
        if (allocator.canUnchooseStartingRoot(node)) {
            if (unchooseStartingRoot(node)) {
                afterAllocationChange(allocatedBefore, node);
            }
            return;
        }
        NodeAllocator.Snapshot allocation = snapshot();
        if (allocation.skillData().isAllocated(node.getId())) {
            removeOrSwitchOption(node, allocation);
        } else if (!allocation.canAllocate(node)) {
            if (!allocation.isHidden(node)) {
                SkillTreeSounds.refused();
                rememberReservationRefusal(allocation.gate().allocation(node));
            }
        } else if (allocation.gate().offersOptions(node)) {
            chooseOption(node, ctrlDown);
        } else {
            Item ghost = allocation.ghostItem(node);
            if (allocator.allocate(node, null, allocation)) {
                afterAllocationChange(allocatedBefore, node);
                sockets.reinstallGhost(node, ghost);
            }
        }
    }

    public boolean clickAiSubsystem(SkillNode subsystem) {
        if (planning.isActive() || isBusy() || !AiSubsystemNodes.isSubsystem(subsystem)) {
            SkillTreeSounds.refused();
            return false;
        }
        Set<String> allocatedBefore = allocatedNodeIds();
        boolean changed = allocator.data().isAllocated(subsystem.getId()) ? allocator.releaseSubsystem()
                : allocator.selectSubsystem(subsystem, snapshot());
        if (!changed) {
            SkillTreeSounds.refused();
            return false;
        }
        afterAllocationChange(allocatedBefore, subsystem);
        return true;
    }

    public SkillNode selectedAiSubsystem() {
        return AiSubsystemNodes.selectedSubsystem(viewSnapshot().skillData());
    }

    private void removeOrSwitchOption(SkillNode node, NodeAllocator.Snapshot allocation) {
        if (emptiedAnchorExit(node, allocation)) {
            return;
        }
        boolean anchorLinked = ShipTreeLinks.anchorPartner(allocation.skillData(), node.getId()) != null;
        boolean holdsGrant = ShipTreeLinks.grantedNodesBySocket(allocation.skillData()).containsKey(node.getId());
        boolean holdsRadiusSubroutine = ReleaseConfirmation.holdsRadiusSubroutine(allocation.skillData(), node);
        if ((anchorLinked || holdsGrant || holdsRadiusSubroutine) && allocation.gate().deallocation(node).allowed()
                && !confirmRelease(ReleaseConfirmation.DEALLOCATE_ACTION, node, planned -> ShipTrees.releaseNode(planned, node))) {
            return;
        }
        Set<String> allocatedBefore = allocatedNodeIds();
        if (allocator.deallocate(node, allocation)) {
            afterAllocationChange(allocatedBefore, node);
        } else if (allocation.gate().offersOptions(node)) {
            choicePickerNode = node;
        } else {
            SkillTreeSounds.refused();
        }
    }

    public SkillNode wormholeJumpTarget(SkillNode node) {
        if (node == null) {
            return null;
        }
        ShipSkillData liveData = allocator.data();
        String pairedId = wormholePartner(node);
        SkillNode paired = pairedId == null ? null : SkillTree.get(pairedId);
        boolean closedAnchorWormhole = ShipTreeLinks.anchorPartner(liveData, node.getId()) != null
                && !(liveData.isAllocated(node.getId()) && liveData.isAllocated(pairedId));
        if (paired == null || closedAnchorWormhole) {
            return null;
        }
        NodeAllocator.Snapshot allocation = snapshot();
        return allocation.isHidden(node) || allocation.isHidden(paired) ? null : paired;
    }

    public boolean isChoicePickerOpen() {
        return choicePickerNode != null;
    }

    public void closeChoicePicker() {
        choicePickerNode = null;
    }

    void openChoicePicker(SkillNode node) {
        choicePickerNode = node;
    }

    void rememberChosenOption(SkillType chosenOption) {
        lastChosenOption = chosenOption;
    }

    public void commitChoicePickerSelection(SkillType chosenOption) {
        SkillNode node = choicePickerNode;
        choicePickerNode = null;
        if (node != null) {
            allocateChoiceNode(node, chosenOption);
        }
    }

    void chooseOption(SkillNode node, boolean ctrlDown) {
        SkillType repeatedOption = ctrlDown ? repeatableOptionFor(node) : null;
        if (repeatedOption != null) {
            allocateChoiceNode(node, repeatedOption);
        } else {
            choicePickerNode = node;
        }
    }

    private SkillType repeatableOptionFor(SkillNode node) {
        if (lastChosenOption == null || !node.getType().getChoiceOptionIds().contains(lastChosenOption.getId())) {
            return null;
        }
        return viewSnapshot().gate().allocation(node, lastChosenOption).allowed() ? lastChosenOption : null;
    }

    private boolean isChoicePickerOptionUsable(SkillType option) {
        if (choicePickerNode == null) {
            return false;
        }
        AllocationCheck.Verdict verdict = optionVerdict(choicePickerNode, option, viewSnapshot());
        return verdict.allowed() || verdict.refusal() == AllocationCheck.Refusal.SAME_OPTION;
    }

    String choicePickerOptionRefusalReason(SkillType option) {
        return choicePickerNode == null ? null : viewSnapshot().optionRefusalReason(choicePickerNode, option);
    }

    static AllocationCheck.Verdict optionVerdict(SkillNode node, SkillType option, NodeAllocator.Snapshot allocation) {
        return allocation.skillData().isAllocated(node.getId())
                ? allocation.gate().optionSwitch(node, option) : allocation.gate().allocation(node, option);
    }

    private void allocateChoiceNode(SkillNode node, SkillType chosenOption) {
        if (planning.isActive()) {
            planning.chooseOption(node, chosenOption);
            return;
        }
        NodeAllocator.Snapshot allocation = snapshot();
        Set<String> allocatedBefore = allocatedNodeIds();
        boolean wasAllocated = allocation.skillData().isAllocated(node.getId());
        if (optionVerdict(node, chosenOption, allocation).refusal() == AllocationCheck.Refusal.SAME_OPTION) {
            return;
        }
        boolean changed = wasAllocated ? allocator.switchOption(node, chosenOption, allocation) : allocator.allocate(node, chosenOption, allocation);
        if (!changed) {
            SkillTreeSounds.refused();
            return;
        }
        lastChosenOption = chosenOption;
        if (wasAllocated) {
            refreshAfterAllocation();
            SkillTreeSounds.allocated(allocationSound(node.getType().getTier()));
            feedback.pulse(node);
        } else {
            afterAllocationChange(allocatedBefore, node);
        }
    }

    public boolean allocatePath(SkillNode target) {
        if (isBusy() || getStartingRoot() == null) {
            return false;
        }
        NodeAllocator.Snapshot view = viewSnapshot();
        List<AllocationPath.Step> path = AllocationPath.to(target, view.gate(), SkillTree.topology(), view::isHidden, pathChoices(), pathRandom);
        if (path.isEmpty()) {
            if (!planning.isActive()) {
                rememberReservationRefusal(view.gate().allocation(target));
            }
            return false;
        }
        choicePickerNode = null;
        if (planning.isActive()) {
            planning.addPath(target, path);
        } else {
            allocateLivePath(target, path);
        }
        return true;
    }

    private void allocateLivePath(SkillNode target, List<AllocationPath.Step> path) {
        Set<String> allocatedBefore = allocatedNodeIds();
        if (allocateSteps(path) == 0) {
            SkillTreeSounds.refused();
            return;
        }
        afterAllocationChange(allocatedBefore, target);
    }

    private int allocateSteps(List<AllocationPath.Step> path) {
        int allocatedCount = 0;
        for (AllocationPath.Step step : path) {
            if (!allocator.allocate(step.node(), step.option(), snapshot())) {
                break;
            }
            settleAllocation();
            allocatedCount++;
        }
        return allocatedCount;
    }

    private List<AllocationPath.Step> livePathTo(SkillNode target) {
        NodeAllocator.Snapshot live = snapshot();
        return AllocationPath.to(target, live.gate(), SkillTree.topology(), live::isHidden, pathChoices(), pathRandom);
    }

    private AllocationPath.Choices pathChoices() {
        return new AllocationPath.Choices(lastChosenOption, templateSelections);
    }

    public boolean allocateAnchoredPath(SkillNode target) {
        if (isBusy() || planning.isActive() || getStartingRoot() == null) {
            return false;
        }
        NodeAllocator.Snapshot live = snapshot();
        AnchorRoute.Route route = AnchorRoute.cheapest(target, openableAnchors(), this::acceptsAnchor, live.gate(), SkillTree.topology(), live::isHidden);
        if (route == null) {
            return false;
        }
        choicePickerNode = null;
        Set<String> allocatedBefore = allocatedNodeIds();
        SkillNode socket = route.socket();
        allocateSteps(livePathTo(socket));
        if (isAllocated(socket) && allocator.socketItem(socket, route.anchor().itemId())) {
            settleAllocation();
            SkillTreeSounds.socketed();
            feedback.pulse(socket);
            allocateSteps(livePathTo(target));
        } else if (allocatedBefore.equals(allocatedNodeIds())) {
            SkillTreeSounds.refused();
            return true;
        }
        afterAllocationChange(allocatedBefore, target);
        return true;
    }

    private static List<AnchorRoute.Anchor> openableAnchors() {
        List<AnchorRoute.Anchor> anchors = new ArrayList<>();
        for (WormholeAnchor anchor : WormholeAnchor.unusedInStorage()) {
            String exitNodeId = anchor.linkedExitNodeId();
            if (exitNodeId != null && anchor.volumeOffRefusal().allowed() && anchor.canOpen(Global.getSector())) {
                anchors.add(new AnchorRoute.Anchor(anchor.id(), exitNodeId));
            }
        }
        return anchors;
    }

    private boolean acceptsAnchor(SkillNode socket, AnchorRoute.Anchor anchor) {
        Item item = ItemStore.lookup(anchor.itemId());
        return SocketActions.socketAccepts(allocator, socket, item);
    }

    private boolean emptiedAnchorExit(SkillNode exit, NodeAllocator.Snapshot allocation) {
        String anchorSocketId = ShipTreeLinks.anchorSocket(allocation.skillData(), exit.getId());
        if (anchorSocketId == null || !allocation.gate().deallocation(exit).allowed()) {
            return false;
        }
        sockets.emptySocket(SkillTree.get(anchorSocketId), exit);
        return true;
    }

    public boolean respec(SkillNode node) {
        if (isBusy()) {
            return false;
        }
        if (planning.isActive()) {
            planning.respec(node);
            return true;
        }
        if (emptiedAnchorExit(node, snapshot())) {
            choicePickerNode = null;
            return true;
        }
        List<SkillNode> respecPlan = allocator.respecPlan(node);
        if (respecPlan.isEmpty()) {
            return false;
        }

        choicePickerNode = null;
        Set<String> allocatedBefore = allocatedNodeIds();
        for (SkillNode step : respecPlan) {
            if (!removeForRespec(step)) {
                break;
            }
        }
        afterAllocationChange(allocatedBefore, node);
        return true;
    }

    private boolean removeForRespec(SkillNode node) {
        if (allocator.canUnchooseStartingRoot(node)) {
            return unchooseStartingRoot(node);
        }
        if (!allocator.data().isAllocated(node.getId())) {
            return true;
        }
        if (!allocator.deallocate(node, snapshot())) {
            return false;
        }
        settleAllocation();
        return true;
    }

    public void setTemplate(SkillTreeTemplate newTemplate) {
        useTemplate(newTemplate);
        planning.restartWith(newTemplate);
    }

    public void planSaved(SkillTreeTemplate savedTemplate) {
        useTemplate(savedTemplate);
        planning.templateSaved(savedTemplate);
    }

    private void useTemplate(SkillTreeTemplate newTemplate) {
        this.template = newTemplate;
        this.templateNodeIds = newTemplate == null ? Set.of() : newTemplate.nodeIds(allocator.satisfiedRootId());
        this.templateSelections = newTemplate == null ? List.of() : TemplateBridge.selections(newTemplate.steps());
    }

    public SkillTreeTemplate template() {
        return template;
    }

    public boolean autoAllocate() {
        if (template == null || isBusy() || planning.isActive()) {
            return false;
        }
        choicePickerNode = null;
        Set<String> allocatedBefore = allocatedNodeIds();
        TemplateAnchors anchors = TemplateAnchors.fromStorage(template, (socket, anchor) -> {
            if (!allocator.socketItem(socket, anchor.id())) {
                return false;
            }
            settleAllocation();
            return true;
        });
        anchors.fill(allocator.data());
        lastRunSummary = AutoAllocateRun.run(template.steps(), anchors.fillingAfter(attemptStep, allocator.data()), rootBridge(), pointsLeftCheck);
        afterAllocationChange(allocatedBefore, null);
        return true;
    }

    private AutoAllocateRun.Bridge rootBridge() {
        if (!TemplateBridge.crossesRoots(template, allocator.satisfiedRootId())) {
            return AutoAllocateRun.Bridge.NONE;
        }
        TemplateBridge templateBridge = new TemplateBridge(template.steps());
        return unreachedSteps -> {
            NodeAllocator.Snapshot live = snapshot();
            AllocationPath.Step step = templateBridge.nextStep(unreachedSteps, live.gate(), SkillTree.topology(), live::isHidden, pathRandom);
            if (step == null || !allocator.allocate(step.node(), step.option(), live)) {
                return false;
            }
            settleAllocation();
            return true;
        };
    }

    public boolean isAutoAllocateOn() {
        return snapshot().skillData().isAutoAllocatingTemplate();
    }

    public void setAutoAllocate(boolean autoAllocate) {
        allocator.data().setAutoAllocateTemplate(autoAllocate);
    }

    public AutoAllocateRun.Summary takeLastRunSummary() {
        AutoAllocateRun.Summary summary = lastRunSummary;
        lastRunSummary = null;
        return summary;
    }

    public boolean hasPointsLeft() {
        return stepExecutor.hasPointsLeft();
    }

    public String shipId() {
        return allocator.shipId();
    }

    public String takeReservationRefusal() {
        return allocator.takePendingRefusal();
    }

    private void rememberReservationRefusal(AllocationCheck.Verdict verdict) {
        if (verdict.refusal() == AllocationCheck.Refusal.OVER_RESERVED) {
            allocator.rememberRefusal(verdict.reservationRefusal());
        }
    }

    boolean refusedForReservation(String refusal) {
        allocator.rememberRefusal(refusal);
        return refusal != null;
    }

    public String releaseWarning(SkillNode node) {
        if (node == null) {
            return null;
        }
        String integrationWarning = integration.warningFor(node.getId());
        return integrationWarning != null ? integrationWarning : releaseConfirmation.warningFor(node.getId());
    }

    boolean confirmRelease(String action, SkillNode node, Consumer<ShipSkillData> change) {
        String actionKey = action + node.getId();
        if (releaseConfirmation.confirm(actionKey)) {
            return true;
        }
        String warning = ReleaseConfirmation.releaseWarning(allocator, node, change, () -> snapshot().opCostPerNode());
        if (warning == null) {
            return true;
        }
        releaseConfirmation.arm(actionKey, node.getId(), warning);
        if (!ReleaseConfirmation.INSTALL_ACTION.equals(action)) {
            SkillTreeSounds.refused();
        }
        feedback.pulse(node);
        return false;
    }

    boolean apply(SkillNode node, BooleanSupplier change) {
        if (isBusy()) {
            return false;
        }
        Set<String> allocatedBefore = allocatedNodeIds();
        if (!change.getAsBoolean()) {
            return false;
        }
        afterAllocationChange(allocatedBefore, node);
        return true;
    }

    private Set<String> allocatedNodeIds() {
        return Set.copyOf(allocator.data().getAllocatedNodeIds());
    }

    private void settleAllocation() {
        allocator.settleSockets();
        allocationSnapshot = null;
    }

    void refreshAfterAllocation() {
        settleAllocation();
        if (refitButton != null) {
            refitButton.refreshVariant();
        }
    }

    private void afterAllocationChange(Set<String> allocatedBefore, SkillNode origin) {
        refreshAfterAllocation();
        Set<String> allocatedNow = allocator.data().getAllocatedNodeIds();
        Set<String> released = new LinkedHashSet<>(allocatedBefore);
        released.removeAll(allocatedNow);
        Set<String> added = new LinkedHashSet<>(allocatedNow);
        added.removeAll(allocatedBefore);
        String originId = origin == null ? null : origin.getId();
        if (!released.isEmpty()) {
            feedback.deallocated(originId, released);
        }
        if (!added.isEmpty()) {
            feedback.allocated(originId, added);
        }
    }
}
