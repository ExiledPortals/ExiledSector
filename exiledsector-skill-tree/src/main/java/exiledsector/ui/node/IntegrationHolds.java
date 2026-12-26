package exiledsector.ui.node;

import exiledsector.i18n.Translation;
import exiledsector.skills.integration.IntegratedNodes;
import exiledsector.skills.integration.NodeIntegration;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.ui.SkillTreeSounds;

public final class IntegrationHolds {

    private final TreeAllocationSession session;
    private final NodeAllocator allocator;
    private final PlanningMode planning;
    private final IntegrationHold integrationHold = new IntegrationHold();
    private final IntegrationHold markHold = new IntegrationHold(IntegrationHold.MARK_HOLD_SECONDS);
    private Runnable aiSubsystemIntegratedListener = () -> {
    };

    IntegrationHolds(TreeAllocationSession session, NodeAllocator allocator, PlanningMode planning) {
        this.session = session;
        this.allocator = allocator;
        this.planning = planning;
    }

    public void onAiSubsystemIntegrated(Runnable listener) {
        aiSubsystemIntegratedListener = listener;
    }

    public void begin(SkillNode node) {
        if (canIntegrate(node)) {
            integrationHold.begin(node.getId(), NodeIntegration.availableStoryPoints() >= IntegratedNodes.nextCost(allocator.data()));
        } else if (planning.canToggleIntegrationMark(node)) {
            markHold.begin(node.getId(), true);
        }
    }

    public boolean release() {
        boolean integrationClaimed = integrationHold.release();
        boolean markClaimed = markHold.release();
        return integrationClaimed || markClaimed;
    }

    public void cancel() {
        integrationHold.cancel();
        markHold.cancel();
    }

    public float progressFor(SkillNode node) {
        return integrationHold.progressFor(node.getId());
    }

    float markProgressFor(SkillNode node) {
        return markHold.progressFor(node.getId());
    }

    String warningFor(String nodeId) {
        return integrationHold.warningFor(nodeId);
    }

    public void refreshAfterReset() {
        cancel();
        planning.clearIntegrations();
        allocator.applyIntegrationReset();
        session.refreshAfterAllocation();
    }

    void advance(float amount) {
        advanceIntegration(amount);
        advanceMark(amount);
    }

    private void advanceMark(float amount) {
        SkillNode heldNode = SkillTree.get(markHold.heldNodeId());
        if (markHold.advance(amount) != IntegrationHold.Step.COMPLETED || heldNode == null) {
            return;
        }
        if (!planning.toggleIntegrationMark(heldNode)) {
            SkillTreeSounds.refused();
        }
    }

    private boolean canIntegrate(SkillNode node) {
        return !planning.isActive() && !session.isBusy() && IntegratedNodes.canIntegrate(allocator.data(), node)
                && !(AiSubsystemNodes.isIntegrationNode(node) && !allocator.aiSubsystemAccess().allowsIntegration());
    }

    private void advanceIntegration(float amount) {
        SkillNode heldNode = SkillTree.get(integrationHold.heldNodeId());
        IntegrationHold.Step step = integrationHold.advance(amount);
        if (heldNode == null) {
            return;
        }
        if (step == IntegrationHold.Step.CLAIMED) {
            warn(heldNode);
        } else if (step == IntegrationHold.Step.COMPLETED) {
            integrate(heldNode);
        }
    }

    private void warn(SkillNode node) {
        int cost = IntegratedNodes.nextCost(allocator.data());
        if (integrationHold.isAffordable()) {
            integrationHold.warn(Translation.msg("node.integration.confirm").count(cost).text());
        } else {
            integrationHold.warn(Translation.msg("node.integration.notEnough").count(cost).text());
            SkillTreeSounds.refused();
        }
        session.feedback().pulse(node);
    }

    private void integrate(SkillNode node) {
        if (!canIntegrate(node) || !allocator.integrate(node)) {
            SkillTreeSounds.refused();
            return;
        }
        session.refreshAfterAllocation();
        SkillTreeSounds.integrated();
        session.feedback().integrated(node);
        if (AiSubsystemNodes.isIntegrationNode(node)) {
            aiSubsystemIntegratedListener.run();
        }
    }
}
