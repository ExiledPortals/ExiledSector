package exiledsector.ui.node;

import exiledsector.ExiledSector;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.template.StepVerdict;
import exiledsector.skills.template.TemplateBudget;
import exiledsector.skills.template.TemplateStep;
import exiledsector.skills.template.TemplateStepRules;
import org.apache.log4j.Logger;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class TemplateStepExecutor {

    private final NodeAllocator allocator;
    private final Supplier<NodeAllocator.Snapshot> snapshotSupplier;
    private final Consumer<SkillNode> onAllocated;
    private final BooleanSupplier freeAllocationsOnlySetting;
    private NodeAllocator.Snapshot pointsLeftSnapshot;
    private boolean pointsLeftFreeAllocationsOnly;
    private boolean cachedPointsLeft;

    TemplateStepExecutor(NodeAllocator allocator, Supplier<NodeAllocator.Snapshot> snapshotSupplier, Consumer<SkillNode> onAllocated,
                         BooleanSupplier freeAllocationsOnlySetting) {
        this.allocator = allocator;
        this.snapshotSupplier = snapshotSupplier;
        this.onAllocated = onAllocated;
        this.freeAllocationsOnlySetting = freeAllocationsOnlySetting;
    }

    StepVerdict attempt(TemplateStep step) {
        NodeAllocator.Snapshot currentSnapshot = snapshotSupplier.get();
        AllocationCheck gate = currentSnapshot.gate();
        StepVerdict verdict = TemplateStepRules.verdict(step, currentSnapshot.skillData(), currentSnapshot.satisfiedRootId(), gate::allocation);
        if (verdict != StepVerdict.ALLOCATE) {
            logSkip(step, verdict);
            return verdict;
        }
        SkillNode node = SkillTree.get(step.nodeId());
        if (!allocator.allocate(node, TemplateStepRules.optionFor(step, node, currentSnapshot.skillData()), currentSnapshot)) {
            logSkip(step, StepVerdict.NOT_ALLOCATABLE);
            return StepVerdict.NOT_ALLOCATABLE;
        }
        onAllocated.accept(node);
        return StepVerdict.ALLOCATE;
    }

    boolean hasPointsLeft() {
        NodeAllocator.Snapshot currentSnapshot = snapshotSupplier.get();
        boolean freeAllocationsOnly = freeAllocationsOnlySetting.getAsBoolean();
        if (currentSnapshot != pointsLeftSnapshot || freeAllocationsOnly != pointsLeftFreeAllocationsOnly) {
            pointsLeftSnapshot = currentSnapshot;
            pointsLeftFreeAllocationsOnly = freeAllocationsOnly;
            ShipSkillData skillData = currentSnapshot.skillData();
            cachedPointsLeft = TemplateBudget.hasPointsLeft(ShipTrees.usedNodeSlots(skillData), currentSnapshot.maxAllocatedNodes(),
                    skillData.getBankedFreeAllocations(), currentSnapshot.gate().spentOp(), currentSnapshot.opCostPerNode(),
                    currentSnapshot.totalOpBudget(), freeAllocationsOnly);
        }
        return cachedPointsLeft;
    }

    private static void logSkip(TemplateStep step, StepVerdict verdict) {
        Logger logger = Logger.getLogger(TemplateStepExecutor.class);
        if (verdict != StepVerdict.ALREADY_ALLOCATED && verdict != StepVerdict.NOT_ALLOCATABLE && logger.isDebugEnabled()) {
            logger.debug(ExiledSector.LOG_PREFIX + "Auto-allocate skipped " + step.nodeId() + ": " + verdict);
        }
    }
}
