package exiledsector.skills.npc.build;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcLayerBalance;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.weapon.NpcFittedSupplements;

import java.util.List;
import java.util.Random;

final class NpcTreeGeneration {

    private enum Stage { GRANTS, HULL_MODS, BUILDAROUND, ROLES, TARGETING_CORE, FLUX_RESERVATION, SHIELD_LAYER, PAYOFF, FIRST_GOALS, GOALS, DONE }

    private final NpcBuildContext context;
    private final List<String> grantedNodeIds;
    private final NpcNodeBudget budget;
    private final NpcFit fit;
    private final NpcRoleChoice roleChoice;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final NpcGoalPursuit goals;
    private final NpcTargetingCore targetingCore;
    private final NpcShieldLayerFirst shieldLayerFirst;
    private final NpcBuildaroundNodes buildaroundNodes;
    private final boolean balancedLayer;
    private final NpcDefenceLayer buildaroundLayer;
    private final NpcReservationFirst reservationFirst;
    private final NpcSupplements.Source supplementSource;
    private NpcHullModConversion hullModConversion;
    private NpcRole primaryRole;
    private Stage stage = Stage.GRANTS;

    NpcTreeGeneration(NpcBuildRequest request, ShipSkillData shipData, int targetNodeCount, Random random) {
        this.context = new NpcBuildContext(request, shipData, random);
        this.grantedNodeIds = request.grantedNodeIds();
        this.budget = new NpcNodeBudget(context, targetNodeCount, request.freedOp());
        this.fit = new NpcFit(context, request, budget.maxNodes());
        NpcNodeScoring scoring = new NpcNodeScoring(context, request);
        this.roleChoice = new NpcRoleChoice(context, budget, scoring, request.roleBias(), request.fitRoleId());
        this.pathfinder = new NpcPathfinder(context, fit, scoring);
        this.allocator = new NpcPathAllocator(context, pathfinder, fit, budget);
        this.goals = new NpcGoalPursuit(context, budget, scoring, pathfinder, allocator);
        this.targetingCore = new NpcTargetingCore(context, budget, scoring, pathfinder, allocator, request);
        this.shieldLayerFirst = new NpcShieldLayerFirst(context, budget, scoring, pathfinder, allocator);
        this.buildaroundNodes = new NpcBuildaroundNodes(context, budget, pathfinder, allocator, request.buildaroundNeeds());
        this.reservationFirst = new NpcReservationFirst(context, budget, pathfinder, allocator, request.buildQuality());
        this.balancedLayer = NpcLayerBalance.balanced(request.hullId());
        this.buildaroundLayer = request.buildaroundNeeds().followedLayer();
        this.supplementSource = new NpcFittedSupplements(request.fittedWeaponIds(), request.buildQuality(), request.jobId());
    }

    boolean step() {
        switch (stage) {
            case GRANTS -> {
                NpcFleetGrants.place(context, fit, grantedNodeIds);
                hullModConversion = new NpcHullModConversion(context, fit, budget, pathfinder, allocator);
                stage = Stage.HULL_MODS;
            }
            case HULL_MODS -> {
                if (!hullModConversion.step()) {
                    hullModConversion.settleBudget();
                    stage = Stage.BUILDAROUND;
                }
            }
            case BUILDAROUND -> {
                if (!buildaroundNodes.takeNext()) {
                    hullModConversion.settleClearedHullMods();
                    hullModConversion = null;
                    goals.countFirstGoals(buildaroundNodes.taken());
                    stage = Stage.ROLES;
                }
            }
            case ROLES -> {
                primaryRole = roleChoice.choosePrimary(targetingCore.shipRunsSafetyOverrides());
                boolean safetyOverrides = targetingCore.decideSafetyOverrides(primaryRole);
                roleChoice.chooseSecondary(safetyOverrides);
                NpcBuildIdentity identity = context.identity().withRole(primaryRole, context.profile(), safetyOverrides, context.random(),
                        supplementSource, balancedLayer).withMainLayer(buildaroundLayer);
                context.installIdentity(identity);
                context.log(context.rootId(), NpcBuildStep.IDENTITY_CHOSEN + identity.describe());
                roleChoice.focusScoring(identity.band());
                stage = Stage.TARGETING_CORE;
            }
            case TARGETING_CORE -> {
                targetingCore.pursue();
                stage = Stage.FLUX_RESERVATION;
            }
            case FLUX_RESERVATION -> {
                if (!reservationFirst.takeNext()) {
                    stage = Stage.SHIELD_LAYER;
                }
            }
            case SHIELD_LAYER -> {
                if (!shieldLayerFirst.takeNext()) {
                    stage = Stage.PAYOFF;
                }
            }
            case PAYOFF -> {
                goals.pursuePayoff(primaryRole);
                stage = Stage.FIRST_GOALS;
            }
            case FIRST_GOALS -> {
                if (!goals.pursueNextFirstGoal()) {
                    stage = Stage.GOALS;
                }
            }
            case GOALS -> {
                if (!goals.pursueNextGoal()) {
                    stage = Stage.DONE;
                }
            }
            case DONE -> {
                return true;
            }
        }
        return stage == Stage.DONE;
    }

    NpcTreeBuild treeBuild() {
        String roleId = primaryRole == null ? null : primaryRole.id();
        return new NpcTreeBuild(context.shipData(), context.steps(), roleId, goals.integrationPriority(), context.identity());
    }
}
