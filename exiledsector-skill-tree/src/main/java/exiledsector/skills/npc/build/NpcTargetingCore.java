package exiledsector.skills.npc.build;

import exiledsector.data.WeightedPick;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.ship.NpcRoleFact;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class NpcTargetingCore {

    static final Set<String> TARGETING_CORE_TYPE_IDS = Set.of("integrated_targeting_unit", "dedicated_targeting_core", "unified_targeting_core");
    static final String UNIFIED_TARGETING_CORE = "unified_targeting_core";
    static final float MAX_BUDGET_SHARE = 0.5f;
    static final int PHASE_REACH = 3;

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcNodeScoring scoring;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final boolean variantCarriesSafetyOverrides;
    private final boolean stockVariantsCarrySafetyOverrides;
    private final String personality;

    NpcTargetingCore(NpcBuildContext context, NpcNodeBudget budget, NpcNodeScoring scoring, NpcPathfinder pathfinder, NpcPathAllocator allocator,
                     NpcBuildRequest request) {
        this.context = context;
        this.budget = budget;
        this.scoring = scoring;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
        this.variantCarriesSafetyOverrides = request.hullMods().installed().stream().anyMatch(NpcSafetyOverrides::isSafetyOverridesHullMod);
        this.stockVariantsCarrySafetyOverrides = !request.slotDecidesSafetyOverrides() && request.hullFrame().stockSafetyOverrides();
        this.personality = request.slotDecidesSafetyOverrides() ? null : request.personality();
    }

    static boolean isTargetingCore(SkillType type) {
        return type != null && TARGETING_CORE_TYPE_IDS.contains(type.getId());
    }

    boolean shipRunsSafetyOverrides() {
        return safetyOverridesTaken() || context.safetyOverridesPossible()
                && NpcSafetyOverrides.wanted(variantCarriesSafetyOverrides, stockVariantsCarrySafetyOverrides, taken(), null, null);
    }

    boolean decideSafetyOverrides(NpcRole primaryRole) {
        boolean safetyOverrides = safetyOverridesTaken() || context.safetyOverridesPossible() && NpcSafetyOverrides.roleAllows(primaryRole)
                && NpcSafetyOverrides.wanted(variantCarriesSafetyOverrides, stockVariantsCarrySafetyOverrides, taken(), primaryRole, personality)
                && takeFirst(NpcSafetyOverrides::isSafetyOverrides, NpcBuildStep.SAFETY_OVERRIDES, false);
        context.decideSafetyOverrides(safetyOverrides);
        return safetyOverrides;
    }

    void pursue() {
        NpcBuildIdentity identity = context.identity();
        if (identity.safetyOverrides() || taken()) {
            return;
        }
        if (identity.frame() == NpcBuildIdentity.Frame.PURE_CARRIER) {
            if (NpcRoleFact.NON_BOMBER_WINGS.valueFor(context.profile(), context.weaponShare()) > 0f) {
                takeFirst(type -> UNIFIED_TARGETING_CORE.equals(type.getId()), NpcBuildStep.TARGETING_CORE, true);
            }
            return;
        }
        takeFirst(NpcTargetingCore::isTargetingCore, NpcBuildStep.TARGETING_CORE, true);
    }

    private boolean takeFirst(Predicate<SkillType> wanted, String outcome, boolean phaseReachLimited) {
        if (!budget.canGrow()) {
            return false;
        }
        int allowance = Math.min(budget.remaining(), (int) Math.floor(budget.total() * MAX_BUDGET_SHARE));
        if (phaseReachLimited && NpcRoleFact.PHASE.valueFor(context.profile(), context.weaponShare()) > 0f) {
            allowance = Math.min(allowance, PHASE_REACH);
        }
        if (allowance <= 0) {
            return false;
        }
        NpcReach reach = pathfinder.searchCurrentFit(allowance);
        List<String> candidates = new ArrayList<>();
        for (String nodeId : reach.reached()) {
            SkillNode node = context.node(nodeId);
            if (NpcGoalTier.isGoal(node.getType().getTier()) && !context.isRejected(nodeId) && budget.affordable(reach, nodeId, allowance)
                    && wanted.test(AllocatedNode.planned(node, reach.option(nodeId)).effectiveType())) {
                candidates.add(nodeId);
            }
        }
        if (context.identity().frame() == NpcBuildIdentity.Frame.BATTLECARRIER
                && candidates.stream().anyMatch(nodeId -> UNIFIED_TARGETING_CORE.equals(context.node(nodeId).getType().getId()))) {
            candidates.removeIf(nodeId -> !UNIFIED_TARGETING_CORE.equals(context.node(nodeId).getType().getId()));
        }
        String pickedNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> scoring.sharpened(scoring.value(reach, nodeId)),
                context.random());
        return pickedNodeId != null && allocator.allocateOrReject(reach, pickedNodeId, outcome, NpcBuildStep.PATH_TO_GOAL);
    }

    boolean taken() {
        return allocatesAny(NpcTargetingCore::isTargetingCore);
    }

    private boolean safetyOverridesTaken() {
        return allocatesAny(NpcSafetyOverrides::isSafetyOverrides);
    }

    private boolean allocatesAny(Predicate<SkillType> wanted) {
        for (AllocatedNode allocated : AllocatedNode.of(context.shipData())) {
            if (wanted.test(allocated.effectiveType())) {
                return true;
            }
        }
        return false;
    }
}
