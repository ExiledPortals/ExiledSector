package exiledsector.skills.npc.build;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcRelevance;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcNodeScoring {

    static final float GOAL_SHARPNESS = 2f;
    static final float FACTION_BONUS = 1.5f;
    static final float FACTION_CAP_SHARE = 0.5f;
    static final float SYNERGY_THRESHOLD = 1.2f;
    static final float ON_THEME_STEP_COST = 0.7f;
    static final float OFF_THEME_STEP_COST = 1f;
    private static final float UNBIASED = 1f;

    private record ChoiceKey(String nodeId, String optionId) {
    }

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcFactionVolume factionVolume;
    private final NpcRelevance shipRelevance;
    private final Map<ChoiceKey, Float> tagScoreByChoice = new HashMap<>();
    private NpcRelevance relevance;
    private Set<String> roleFocusKeys = Set.of();

    NpcNodeScoring(NpcBuildContext context, NpcNodeBudget budget, NpcFactionVolume factionVolume, NpcBuildRequest request) {
        this.context = context;
        this.budget = budget;
        this.factionVolume = factionVolume;
        this.shipRelevance = NpcRelevance.of(context.profile(), context.weaponShare(), request.hullMods().permanent(), focusSourcesOf(request));
        this.relevance = shipRelevance;
    }

    private static List<Map<String, Float>> focusSourcesOf(NpcBuildRequest request) {
        Map<String, Float> personalityFocus = NpcFocus.ofPersonality(request.personality());
        if (personalityFocus.isEmpty()) {
            return request.focusSources();
        }
        List<Map<String, Float>> focusSources = new ArrayList<>(request.focusSources());
        focusSources.add(personalityFocus);
        return focusSources;
    }

    NpcRelevance shipRelevance() {
        return shipRelevance;
    }

    void focusOnRoles(NpcRelevance roleRelevance, Set<String> focusKeys) {
        relevance = roleRelevance;
        roleFocusKeys = Set.copyOf(focusKeys);
        tagScoreByChoice.clear();
    }

    double score(SkillNode node, SkillType option) {
        SkillType effectiveType = AllocatedNode.planned(node, option).effectiveType();
        if (effectiveType == null) {
            return NpcRelevance.UNTHEMED;
        }
        return tagScore(node, option, effectiveType) * context.momentum().multiplier(effectiveType) * factionBonus(node, effectiveType);
    }

    double value(NpcReach reach, String nodeId) {
        return reach.score(nodeId) / Math.max(ON_THEME_STEP_COST, reach.travel(nodeId));
    }

    SearchScores newSearchScores() {
        return new SearchScores();
    }

    static double sharpened(double weight) {
        return Math.pow(Math.max(0d, weight), GOAL_SHARPNESS);
    }

    static float stepCostFor(double score) {
        float onTheme = (float) Math.min(1d, score / NpcRelevance.FOCUS);
        return OFF_THEME_STEP_COST - (OFF_THEME_STEP_COST - ON_THEME_STEP_COST) * onTheme;
    }

    private float tagScore(SkillNode node, SkillType option, SkillType effectiveType) {
        ChoiceKey choiceKey = new ChoiceKey(node.getId(), option == null ? null : option.getId());
        return tagScoreByChoice.computeIfAbsent(choiceKey, key -> relevance.of(node.effectiveTags(option), NpcNodeTags.of(effectiveType)));
    }

    private float factionBonus(SkillNode node, SkillType effectiveType) {
        if (!factionVolume.contains(node) || node.getType().getTier().isWormhole()
                || NpcMomentum.doesNothingInBattle(effectiveType) || factionVolume.nodesTaken() >= factionNodeCap()) {
            return UNBIASED;
        }
        NpcMomentum momentum = context.momentum();
        boolean synergises = momentum.sharesKey(effectiveType, roleFocusKeys) || momentum.linksTo(effectiveType, SYNERGY_THRESHOLD);
        return synergises ? FACTION_BONUS : UNBIASED;
    }

    private int factionNodeCap() {
        return Math.max(1, Math.round(budget.directionNodes() * FACTION_CAP_SHARE));
    }

    final class SearchScores {

        private final Map<ChoiceKey, Double> scoreByChoice = new HashMap<>();

        private SearchScores() {
        }

        double score(SkillNode node, SkillType option) {
            ChoiceKey choiceKey = new ChoiceKey(node.getId(), option == null ? null : option.getId());
            Double cachedScore = scoreByChoice.get(choiceKey);
            if (cachedScore == null) {
                cachedScore = NpcNodeScoring.this.score(node, option);
                scoreByChoice.put(choiceKey, cachedScore);
            }
            return cachedScore;
        }

        float stepCost(SkillNode node, SkillType option) {
            return stepCostFor(score(node, option));
        }
    }
}
