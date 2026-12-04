package exiledsector.skills.npc.build;

import exiledsector.data.WeightedPick;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcRelevance;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.tags.ThemeTags;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class NpcRoleChoice {

    static final int SECONDARY_ROLE_NODE_COUNT = 40;
    static final float SECONDARY_ROLE_SHARE = 0.5f;
    static final float FACTION_ROLE_LEAN = 1.25f;
    static final int FACTION_NODES_FOR_FULL_LEAN = 3;
    private static final float UNBIASED = 1f;

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcNodeScoring scoring;
    private final NpcFactionVolume factionVolume;
    private final Map<String, Float> roleBias;

    NpcRoleChoice(NpcBuildContext context, NpcNodeBudget budget, NpcNodeScoring scoring, NpcFactionVolume factionVolume,
                  Map<String, Float> roleBias) {
        this.context = context;
        this.budget = budget;
        this.scoring = scoring;
        this.factionVolume = factionVolume;
        this.roleBias = roleBias;
    }

    NpcRole choose() {
        if (budget.remaining() <= 0) {
            return null;
        }
        Map<NpcRole, Float> weightByRole = new LinkedHashMap<>();
        for (NpcRole role : NpcRoles.all()) {
            weightByRole.put(role, roleWeight(role));
        }
        NpcRole primaryRole = WeightedPick.pick(weightByRole, context.random());
        if (primaryRole == null) {
            return null;
        }
        String rootId = context.rootId();
        NpcRelevance relevance = scoring.shipRelevance().withRoleFocus(primaryRole.focus(), 1f);
        Set<String> focusKeys = new LinkedHashSet<>(primaryRole.focusKeys());
        context.log(rootId, NpcBuildStep.ROLE_CHOSEN + primaryRole.id());
        if (budget.total() >= SECONDARY_ROLE_NODE_COUNT) {
            weightByRole.remove(primaryRole);
            NpcRole secondaryRole = WeightedPick.pick(weightByRole, context.random());
            if (secondaryRole != null) {
                relevance = relevance.withRoleFocus(secondaryRole.focus(), SECONDARY_ROLE_SHARE);
                focusKeys.addAll(secondaryRole.focusKeys());
                context.log(rootId, NpcBuildStep.SECONDARY_ROLE_CHOSEN + secondaryRole.id());
            }
        }
        scoring.focusOnRoles(relevance, focusKeys);
        return primaryRole;
    }

    private float roleWeight(NpcRole role) {
        float fit = role.fitFor(context.profile(), context.weaponShare());
        if (fit <= 0f) {
            return 0f;
        }
        Set<String> expandedFocus = new HashSet<>(ThemeTags.allWithAncestors(role.focusKeys()));
        float focusMultiplier = scoring.shipRelevance().focusWeights().multiplier(expandedFocus);
        return fit * focusMultiplier * context.momentum().strongestKeyMultiplier(role.focusKeys()) * factionLean(role)
                * roleBias.getOrDefault(role.id(), UNBIASED);
    }

    private float factionLean(NpcRole role) {
        if (!factionVolume.isOpen()) {
            return UNBIASED;
        }
        NpcMomentum momentum = context.momentum();
        int servingNodes = 0;
        for (SkillNode node : context.topology().sortedById()) {
            SkillType type = node.getType();
            if (factionVolume.contains(node) && NpcGoalTier.isGoal(type.getTier()) && !context.neverTaken(type)
                    && !NpcMomentum.doesNothingInBattle(type) && momentum.sharesKey(type, role.focusKeys())) {
                servingNodes++;
            }
        }
        return Fade.lerp(UNBIASED, FACTION_ROLE_LEAN, Math.min(1f, servingNodes / (float) FACTION_NODES_FOR_FULL_LEAN));
    }
}
