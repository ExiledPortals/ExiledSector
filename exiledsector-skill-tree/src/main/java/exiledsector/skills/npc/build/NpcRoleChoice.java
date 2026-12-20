package exiledsector.skills.npc.build;

import exiledsector.data.WeightedPick;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.scoring.NpcRelevance;
import exiledsector.skills.tags.ThemeTags;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class NpcRoleChoice {

    static final int SECONDARY_ROLE_NODE_COUNT = 40;
    static final float SECONDARY_ROLE_SHARE = 0.5f;
    private static final float UNBIASED = 1f;

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcNodeScoring scoring;
    private final Map<String, Float> roleBias;
    private final String fitRoleId;
    private NpcRole chosenPrimary;
    private NpcRole chosenSecondary;
    private Map<NpcRole, Float> weightByRole = Map.of();

    NpcRoleChoice(NpcBuildContext context, NpcNodeBudget budget, NpcNodeScoring scoring, Map<String, Float> roleBias,
                  String fitRoleId) {
        this.context = context;
        this.budget = budget;
        this.scoring = scoring;
        this.roleBias = roleBias;
        this.fitRoleId = fitRoleId;
    }

    NpcRole choosePrimary(boolean safetyOverridesShip) {
        if (budget.remaining() <= 0) {
            return null;
        }
        weightByRole = new LinkedHashMap<>();
        NpcBuildIdentity identity = context.identity();
        for (NpcRole role : NpcRoles.all()) {
            boolean admitted = identity.admitsRole(role, context.weaponShare()) && (!safetyOverridesShip || NpcSafetyOverrides.roleAllows(role));
            weightByRole.put(role, admitted ? roleWeight(role) : 0f);
        }
        NpcRole fitRole = fitRoleId == null ? null : NpcRoles.byId(fitRoleId);
        boolean fitRoleAllowed = fitRole != null && weightByRole.getOrDefault(fitRole, 0f) > 0f;
        if (!fitRoleAllowed && weightByRole.values().stream().noneMatch(weight -> weight > 0f)) {
            for (NpcRole role : NpcRoles.all()) {
                weightByRole.put(role, roleWeight(role));
            }
        }
        chosenPrimary = fitRoleAllowed ? fitRole : WeightedPick.pick(weightByRole, context.random());
        if (chosenPrimary != null) {
            context.log(context.rootId(), NpcBuildStep.ROLE_CHOSEN + chosenPrimary.id());
        }
        return chosenPrimary;
    }

    void chooseSecondary(boolean safetyOverridesBuild) {
        if (chosenPrimary == null || budget.total() < SECONDARY_ROLE_NODE_COUNT) {
            return;
        }
        Map<NpcRole, Float> secondaryWeightByRole = new LinkedHashMap<>(weightByRole);
        secondaryWeightByRole.remove(chosenPrimary);
        if (safetyOverridesBuild) {
            secondaryWeightByRole.keySet().removeIf(role -> !NpcSafetyOverrides.roleAllows(role));
        }
        chosenSecondary = WeightedPick.pick(secondaryWeightByRole, context.random());
        if (chosenSecondary != null) {
            context.log(context.rootId(), NpcBuildStep.SECONDARY_ROLE_CHOSEN + chosenSecondary.id());
        }
    }

    void focusScoring(NpcRangeBand band) {
        if (chosenPrimary == null) {
            return;
        }
        NpcRelevance relevance = scoring.shipRelevance().withRoleFocus(scoredFocus(chosenPrimary, band), 1f);
        if (chosenSecondary != null) {
            relevance = relevance.withRoleFocus(scoredFocus(chosenSecondary, band), SECONDARY_ROLE_SHARE);
        }
        scoring.focusOnRoles(relevance);
    }

    private Map<String, Float> scoredFocus(NpcRole role, NpcRangeBand band) {
        Map<String, Float> focus = withinBand(role.focus(), band);
        return context.fastHull() ? NpcMobility.dampedFocus(focus) : focus;
    }

    private static Map<String, Float> withinBand(Map<String, Float> roleFocus, NpcRangeBand band) {
        if (band == NpcRangeBand.NONE) {
            return roleFocus;
        }
        Map<String, Float> focusWithoutRange = new LinkedHashMap<>(roleFocus);
        focusWithoutRange.remove(NpcRangeBand.LONG.npcTag());
        focusWithoutRange.remove(NpcRangeBand.CLOSE.npcTag());
        return focusWithoutRange;
    }

    private float roleWeight(NpcRole role) {
        float fit = role.fitFor(context.profile(), context.weaponShare(), context.fastHull());
        if (fit <= 0f) {
            return 0f;
        }
        Set<String> expandedFocus = new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
        float focusMultiplier = scoring.shipRelevance().focusWeights().multiplier(expandedFocus);
        return fit * focusMultiplier * context.momentum().strongestKeyMultiplier(role.focusKeys()) * roleBias.getOrDefault(role.id(), UNBIASED);
    }
}
