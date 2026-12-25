package exiledsector.ui.node;

import exiledsector.skills.allocation.AllocationPath;
import exiledsector.skills.integration.IntegrationLines;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.skills.template.TemplateStep;
import exiledsector.ui.SkillTreeSounds;

import java.util.List;
import java.util.Set;

public final class PlanningMode {

    private final TreeAllocationSession session;
    private final NodeAllocator allocator;
    private final TemplatePlanner planner;
    private Runnable changeListener = () -> {
    };

    PlanningMode(TreeAllocationSession session, NodeAllocator allocator) {
        this.session = session;
        this.allocator = allocator;
        this.planner = new TemplatePlanner(allocator, session::snapshot);
    }

    public boolean isActive() {
        return planner.isActive();
    }

    public boolean start() {
        if (planner.isActive() || session.isBusy() || session.getStartingRoot() == null) {
            return false;
        }
        session.closeChoicePicker();
        planner.start(session.template());
        return true;
    }

    public void stop() {
        if (planner.isActive()) {
            session.closeChoicePicker();
            planner.stop();
        }
    }

    public void onChange(Runnable listener) {
        changeListener = listener;
    }

    public String editedTemplateId() {
        return planner.editedTemplateId();
    }

    public List<TemplateStep> captureSteps() {
        SkillNode root = session.getStartingRoot();
        return planner.captureSteps(root == null ? null : root.getId());
    }

    public Set<String> captureIntegrationMarks() {
        return planner.captureIntegrationMarks();
    }

    NodeAllocator.Snapshot snapshot() {
        return planner.snapshot();
    }

    Set<String> nodeIds() {
        return planner.nodeIds();
    }

    Set<String> plannedOnlyNodeIds() {
        return planner.plannedOnlyNodeIds();
    }

    boolean isPlannedOnly(SkillNode node) {
        return planner.isPlannedOnly(node);
    }

    void restartWith(SkillTreeTemplate template) {
        if (planner.isActive()) {
            session.closeChoicePicker();
            planner.start(template);
        }
    }

    void templateSaved(SkillTreeTemplate savedTemplate) {
        planner.templateSaved(savedTemplate);
    }

    void clickNode(SkillNode node, boolean ctrlDown) {
        if (allocator.data().isAllocated(node.getId())) {
            SkillTreeSounds.refused();
            return;
        }
        NodeAllocator.Snapshot plan = planner.snapshot();
        if (plan.skillData().isAllocated(node.getId())) {
            if (planner.remove(node)) {
                changed(node, false);
            } else if (plan.gate().offersOptions(node)) {
                session.openChoicePicker(node);
            } else {
                SkillTreeSounds.refused();
            }
        } else if (!plan.canAllocate(node)) {
            if (!plan.isHidden(node)) {
                SkillTreeSounds.refused();
            }
        } else if (plan.gate().offersOptions(node)) {
            session.chooseOption(node, ctrlDown);
        } else if (planner.add(node, null)) {
            changed(node, true);
        }
    }

    void chooseOption(SkillNode node, SkillType chosenOption) {
        boolean wasPlanned = planner.isPlannedOnly(node);
        if (wasPlanned && chosenOption.getId().equals(planner.snapshot().skillData().getChoiceSelection(node.getId()))) {
            return;
        }
        if (!(wasPlanned ? planner.switchOption(node, chosenOption) : planner.add(node, chosenOption))) {
            SkillTreeSounds.refused();
            return;
        }
        session.rememberChosenOption(chosenOption);
        changed(node, true);
    }

    void addPath(SkillNode target, List<AllocationPath.Step> path) {
        boolean plannedAny = false;
        for (AllocationPath.Step step : path) {
            if (!planner.add(step.node(), step.option())) {
                break;
            }
            plannedAny = true;
        }
        if (plannedAny) {
            changed(target, true);
        } else {
            SkillTreeSounds.refused();
        }
    }

    void respec(SkillNode node) {
        session.closeChoicePicker();
        if (planner.removeWithDependents(node)) {
            changed(node, false);
        } else {
            SkillTreeSounds.refused();
        }
    }

    Set<String> integrationMarks() {
        if (planner.isActive()) {
            return planner.integrationMarks();
        }
        SkillTreeTemplate template = session.template();
        return template == null ? Set.of() : template.integrationMarks();
    }

    IntegrationLines.TemplateMark templateMark(SkillNode node) {
        boolean marked = integrationMarks().contains(node.getId());
        if (!planner.isActive()) {
            return marked ? IntegrationLines.TemplateMark.MARKED : IntegrationLines.TemplateMark.NONE;
        }
        if (!planner.canToggleIntegrationMark(node)) {
            return IntegrationLines.TemplateMark.NONE;
        }
        return marked ? IntegrationLines.TemplateMark.UNMARKABLE : IntegrationLines.TemplateMark.MARKABLE;
    }

    boolean canToggleIntegrationMark(SkillNode node) {
        return planner.isActive() && !session.isBusy() && planner.canToggleIntegrationMark(node);
    }

    boolean toggleIntegrationMark(SkillNode node) {
        if (!canToggleIntegrationMark(node) || !planner.toggleIntegrationMark(node)) {
            return false;
        }
        changed(node, planner.integrationMarks().contains(node.getId()));
        return true;
    }

    void clearIntegrations() {
        planner.clearIntegrations();
    }

    private void changed(SkillNode node, boolean plannedNow) {
        if (plannedNow) {
            SkillTreeSounds.allocated(TreeAllocationSession.allocationSound(node.getType().getTier()));
            session.feedback().pulse(node);
        } else {
            SkillTreeSounds.deallocated();
        }
        changeListener.run();
    }
}
