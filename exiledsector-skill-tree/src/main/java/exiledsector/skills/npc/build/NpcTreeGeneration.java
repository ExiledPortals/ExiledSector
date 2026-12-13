package exiledsector.skills.npc.build;

import exiledsector.skills.ShipSkillData;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.weapon.NpcFittedSupplements;

import java.util.List;
import java.util.Random;

final class NpcTreeGeneration {

    private enum Stage { GRANTS, HULL_MODS, ROLES, TARGETING_CORE, PAYOFF, FIRST_GOALS, FACTION_TASTE, GOALS, DONE }

    private final NpcBuildContext context;
    private final List<String> grantedNodeIds;
    private final NpcNodeBudget budget;
    private final NpcFit fit;
    private final NpcFactionVolume factionVolume;
    private final NpcRoleChoice roleChoice;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final NpcGoalPursuit goals;
    private final NpcTargetingCore targetingCore;
    private final NpcSupplements.Source supplementSource;
    private NpcHullModConversion hullModConversion;
    private NpcRole primaryRole;
    private Stage stage = Stage.GRANTS;

    NpcTreeGeneration(NpcBuildRequest request, ShipSkillData shipData, int targetNodeCount, Random random) {
        this.context = new NpcBuildContext(request, shipData, random);
        this.grantedNodeIds = request.grantedNodeIds();
        this.budget = new NpcNodeBudget(context, targetNodeCount, request.freedOp());
        this.fit = new NpcFit(context, request, budget.maxNodes());
        this.factionVolume = new NpcFactionVolume(context, budget, request);
        NpcNodeScoring scoring = new NpcNodeScoring(context, budget, factionVolume, request);
        this.roleChoice = new NpcRoleChoice(context, budget, scoring, factionVolume, request.roleBias(), request.fitRoleId());
        this.pathfinder = new NpcPathfinder(context, fit, factionVolume, scoring);
        this.allocator = new NpcPathAllocator(context, pathfinder, fit, budget, factionVolume);
        this.goals = new NpcGoalPursuit(context, budget, scoring, pathfinder, allocator, factionVolume);
        this.targetingCore = new NpcTargetingCore(context, budget, scoring, pathfinder, allocator, request);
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
                    hullModConversion = null;
                    stage = Stage.ROLES;
                }
            }
            case ROLES -> {
                primaryRole = roleChoice.choosePrimary(targetingCore.shipRunsSafetyOverrides());
                boolean safetyOverrides = targetingCore.decideSafetyOverrides(primaryRole);
                roleChoice.chooseSecondary(safetyOverrides);
                NpcBuildIdentity identity = context.identity().withRole(primaryRole, context.profile(), safetyOverrides, context.random(),
                        supplementSource);
                context.installIdentity(identity);
                context.log(context.rootId(), NpcBuildStep.IDENTITY_CHOSEN + identity.describe());
                roleChoice.focusScoring(identity.band());
                factionVolume.anchorAllocatedSocket();
                stage = Stage.TARGETING_CORE;
            }
            case TARGETING_CORE -> {
                targetingCore.pursue();
                stage = Stage.PAYOFF;
            }
            case PAYOFF -> {
                goals.pursuePayoff(primaryRole);
                stage = Stage.FIRST_GOALS;
            }
            case FIRST_GOALS -> {
                if (!goals.pursueNextFirstGoal()) {
                    stage = Stage.FACTION_TASTE;
                }
            }
            case FACTION_TASTE -> {
                goals.tasteFactionVolume();
                stage = Stage.GOALS;
            }
            case GOALS -> {
                if (!goals.pursueNextGoal()) {
                    stage = factionVolume.closeIfUnused() ? Stage.GOALS : Stage.DONE;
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
