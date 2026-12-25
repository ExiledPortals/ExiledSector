package exiledsector.ui.node;

import exiledsector.skills.allocation.AllocationPath;
import exiledsector.skills.integration.IntegratedNodes;
import exiledsector.skills.shiptree.ResearchStationNodes;
import exiledsector.skills.allocation.RespecPlan;
import exiledsector.skills.shiptree.ShipDataCache;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.TreeReach;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.TemplateBridge;
import exiledsector.skills.template.TemplateCapture;
import exiledsector.skills.template.TemplateStep;
import exiledsector.skills.template.TemplateStepRules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

final class TemplatePlanner {

    private final NodeAllocator allocator;
    private final Supplier<NodeAllocator.Snapshot> liveSnapshotSupplier;
    private final Random bridgeRandom = new Random();

    private ShipSkillData planData;
    private String editedTemplateId;
    private List<TemplateStep> templateSteps = List.of();
    private List<TemplateStep> carriedSteps = List.of();
    private final Set<String> integrationMarks = new LinkedHashSet<>();
    private final Set<String> integrationMarksView = Collections.unmodifiableSet(integrationMarks);
    private NodeAllocator.Snapshot planSnapshot;
    private NodeAllocator.Snapshot planSnapshotLive;
    private final ShipDataCache<PlanNodeIds> planNodeIds = new ShipDataCache<>();

    private record PlanNodeIds(Set<String> planned, Set<String> plannedOnly, Set<String> grantOnly) {
    }

    TemplatePlanner(NodeAllocator allocator, Supplier<NodeAllocator.Snapshot> liveSnapshotSupplier) {
        this.allocator = allocator;
        this.liveSnapshotSupplier = liveSnapshotSupplier;
    }

    boolean isActive() {
        return planData != null;
    }

    void start(SkillTreeTemplate template) {
        planData = ShipTrees.planningCopy(liveSnapshotSupplier.get().skillData());
        editedTemplateId = template == null ? null : template.id();
        templateSteps = template == null ? List.of() : template.steps();
        integrationMarks.clear();
        if (template != null) {
            integrationMarks.addAll(template.integrationMarks());
        }
        planSnapshot = null;
        planSteps(templateSteps, TemplateBridge.crossesRoots(template, allocator.satisfiedRootId()));
        List<TemplateStep> unplacedSteps = new ArrayList<>();
        for (TemplateStep step : templateSteps) {
            if (!planData.isAllocated(step.nodeId())) {
                unplacedSteps.add(step);
            }
        }
        carriedSteps = List.copyOf(unplacedSteps);
    }

    void clearIntegrations() {
        if (planData != null) {
            planData.clearIntegrations();
        }
    }

    void stop() {
        planData = null;
        editedTemplateId = null;
        templateSteps = List.of();
        carriedSteps = List.of();
        integrationMarks.clear();
        planSnapshot = null;
        planSnapshotLive = null;
        planNodeIds.clear();
    }

    String editedTemplateId() {
        return editedTemplateId;
    }

    void templateSaved(SkillTreeTemplate template) {
        editedTemplateId = template == null ? null : template.id();
        templateSteps = template == null ? List.of() : template.steps();
    }

    NodeAllocator.Snapshot snapshot() {
        NodeAllocator.Snapshot liveSnapshot = liveSnapshotSupplier.get();
        if (planSnapshot == null || planSnapshotLive != liveSnapshot || !planSnapshot.isCurrent(planData)) {
            if (planSnapshotLive != liveSnapshot) {
                planData.mirrorSocketedItems(liveSnapshot.skillData());
            }
            planSnapshot = allocator.planningSnapshot(planData, liveSnapshot);
            planSnapshotLive = liveSnapshot;
        }
        return planSnapshot;
    }

    Set<String> nodeIds() {
        return planNodeIds().planned();
    }

    boolean isPlannedOnly(SkillNode node) {
        return planData != null && planNodeIds().plannedOnly().contains(node.getId());
    }

    Set<String> plannedOnlyNodeIds() {
        return planData == null ? Set.of() : planNodeIds().plannedOnly();
    }

    private PlanNodeIds planNodeIds() {
        NodeAllocator.Snapshot liveSnapshot = liveSnapshotSupplier.get();
        if (!planNodeIds.isCurrent(planData, liveSnapshot)) {
            planNodeIds.store(planData, liveSnapshot, collectPlanNodeIds(liveSnapshot));
        }
        return planNodeIds.value();
    }

    private PlanNodeIds collectPlanNodeIds(NodeAllocator.Snapshot liveSnapshot) {
        Set<String> planned = Set.copyOf(planData.getAllocatedNodeIds());
        Set<String> plannedOnly = new HashSet<>(planned);
        plannedOnly.removeAll(liveSnapshot.skillData().getAllocatedNodeIds());
        Set<String> grantOnly = TreeReach.grantOnlyNodeIds(planData, SkillTree.topology(), allocator.satisfiedRootId());
        return new PlanNodeIds(planned, Set.copyOf(plannedOnly), grantOnly);
    }

    boolean add(SkillNode node, SkillType option) {
        NodeAllocator.Snapshot currentPlan = snapshot();
        if (currentPlan.isHidden(node) || !currentPlan.gate().allocation(node, option).allowed()) {
            return false;
        }
        ShipTrees.allocate(planData, node, option, 0);
        return true;
    }

    boolean remove(SkillNode node) {
        if (!isPlannedOnly(node) || !snapshot().gate().deallocation(node).allowed()) {
            return false;
        }
        ShipTrees.deallocate(planData, node);
        integrationMarks.remove(node.getId());
        return true;
    }

    boolean removeWithDependents(SkillNode node) {
        if (!isPlannedOnly(node)) {
            return false;
        }
        boolean removedAny = false;
        for (SkillNode step : RespecPlan.of(planData, SkillTree.topology(), allocator.satisfiedRootId(), node)) {
            if (!planData.isAllocated(step.getId())) {
                continue;
            }
            if (!remove(step)) {
                break;
            }
            removedAny = true;
        }
        return removedAny;
    }

    boolean canToggleIntegrationMark(SkillNode node) {
        if (planData == null) {
            return false;
        }
        if (integrationMarks.contains(node.getId())) {
            return !planData.isIntegrated(node.getId());
        }
        return !planNodeIds().grantOnly().contains(node.getId()) && !ResearchStationNodes.isStationNode(node) && IntegratedNodes.canIntegrate(planData, node);
    }

    boolean toggleIntegrationMark(SkillNode node) {
        if (!canToggleIntegrationMark(node)) {
            return false;
        }
        if (!integrationMarks.remove(node.getId())) {
            integrationMarks.add(node.getId());
        }
        return true;
    }

    Set<String> integrationMarks() {
        return integrationMarksView;
    }

    Set<String> captureIntegrationMarks() {
        Set<String> captured = new LinkedHashSet<>(integrationMarks);
        captured.addAll(liveSnapshotSupplier.get().skillData().getIntegratedNodeIds());
        return captured;
    }

    boolean switchOption(SkillNode node, SkillType option) {
        if (!isPlannedOnly(node) || !snapshot().gate().optionSwitch(node, option).allowed()) {
            return false;
        }
        ShipTrees.selectOption(planData, node, option, 0);
        return true;
    }

    List<TemplateStep> captureSteps(String startingRootId) {
        Map<String, String> templateOptionsByNodeId = new HashMap<>();
        Set<String> orderedNodeIds = new LinkedHashSet<>();
        for (TemplateStep step : templateSteps) {
            templateOptionsByNodeId.putIfAbsent(step.nodeId(), step.optionTypeId());
            if (planData.isAllocated(step.nodeId())) {
                orderedNodeIds.add(step.nodeId());
            }
        }
        orderedNodeIds.addAll(TemplateCapture.pathAllocatedNodeIds(planData, planData.getAllocatedNodeIds(), startingRootId));
        ShipSkillData liveData = liveSnapshotSupplier.get().skillData();
        List<TemplateStep> steps = new ArrayList<>(TemplateCapture.capture(orderedNodeIds, nodeId -> {
            String templateOption = templateOptionsByNodeId.get(nodeId);
            return templateOption != null && liveData.isAllocated(nodeId) ? templateOption : planData.getChoiceSelection(nodeId);
        }, ShipTreeLinks.wormholePartners(planData), startingRootId, SkillTree.getAllNodes()));
        for (TemplateStep carriedStep : carriedSteps) {
            if (!planData.isAllocated(carriedStep.nodeId())) {
                steps.add(carriedStep);
            }
        }
        return steps;
    }

    private void planSteps(List<TemplateStep> steps, boolean bridgeRoots) {
        List<TemplateStep> pendingSteps = new ArrayList<>(steps);
        TemplateBridge templateBridge = new TemplateBridge(steps);
        boolean progressed = true;
        while (progressed) {
            progressed = planReachableSteps(pendingSteps) || bridgeRoots && planBridgeNode(pendingSteps, templateBridge);
        }
    }

    private boolean planReachableSteps(List<TemplateStep> pendingSteps) {
        boolean progressed = false;
        for (Iterator<TemplateStep> stepIterator = pendingSteps.iterator(); stepIterator.hasNext(); ) {
            TemplateStep step = stepIterator.next();
            SkillNode node = SkillTree.get(step.nodeId());
            boolean offersOptions = node != null && node.offersOptions(planData);
            SkillType option = offersOptions ? TemplateStepRules.optionFor(step, node.getType()) : null;
            if (node == null || planData.isAllocated(node.getId()) || offersOptions && option == null) {
                stepIterator.remove();
            } else if (add(node, option)) {
                stepIterator.remove();
                progressed = true;
            }
        }
        return progressed;
    }

    private boolean planBridgeNode(List<TemplateStep> pendingSteps, TemplateBridge templateBridge) {
        if (pendingSteps.isEmpty()) {
            return false;
        }
        NodeAllocator.Snapshot plan = snapshot();
        AllocationPath.Step step = templateBridge.nextStep(pendingSteps, plan.gate(), SkillTree.topology(), plan::isHidden, bridgeRandom);
        return step != null && add(step.node(), step.option());
    }
}
