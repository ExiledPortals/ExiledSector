package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcRelevance;
import exiledsector.skills.npc.ship.NpcRoleFact;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class NpcNodeScoring {

    static final float ON_THEME_STEP_COST = 0.7f;
    static final float OFF_THEME_STEP_COST = 1f;
    static final float OFF_FOCUS_FRACTION = 0.2f;
    static final float OFF_LAYER_FRACTION = 0.3f;
    static final float OFF_BAND_FRACTION = 0.3f;
    private static final float UNBIASED = 1f;

    private record ChoiceKey(String nodeId, String optionId) {
    }

    private final NpcBuildContext context;
    private final NpcBuildQuality quality;
    private final NpcRelevance shipRelevance;
    private final Map<ChoiceKey, Float> tagScoreByChoice = new HashMap<>();
    private final Map<SkillType, Boolean> mobilityByType = new IdentityHashMap<>();
    private NpcRelevance relevance;
    private NpcReach scoredReach;
    private NpcRouteScores routeScores;

    NpcNodeScoring(NpcBuildContext context, NpcBuildRequest request) {
        this.context = context;
        this.quality = request.buildQuality();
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

    void focusOnRoles(NpcRelevance roleRelevance) {
        relevance = roleRelevance;
        tagScoreByChoice.clear();
    }

    double score(SkillNode node, SkillType option) {
        SkillType effectiveType = AllocatedNode.planned(node, option).effectiveType();
        if (effectiveType == null) {
            return NpcRelevance.UNTHEMED;
        }
        if (phaseNodeOnShipThatCannotPhase(effectiveType)) {
            return 0d;
        }
        NpcAffinityValue affinityValue = context.affinityValue();
        if (affinityValue.isAffinityTravel(effectiveType)) {
            return affinityValue.score(effectiveType, this::scaledNodeWorth);
        }
        return onEliteIdentity(effectiveType, tagScore(node, option, effectiveType)) * context.momentum().multiplier(effectiveType)
                * identityMultiplier(effectiveType) * powerMultiplier(effectiveType) * mobilityMultiplier(effectiveType);
    }

    boolean shuns(SkillNode node, SkillType option) {
        SkillType effectiveType = AllocatedNode.planned(node, option).effectiveType();
        if (effectiveType != null && phaseNodeOnShipThatCannotPhase(effectiveType)) {
            return true;
        }
        if (quality.takesOffFocusNodes() || !context.hasFullIdentity()) {
            return false;
        }
        return effectiveType != null && offFocus(effectiveType);
    }

    boolean suppliesGoal(SkillNode node, SkillType option) {
        SkillType effectiveType = AllocatedNode.planned(node, option).effectiveType();
        return effectiveType == null || !offFocus(effectiveType) && !phaseNodeOnShipThatCannotPhase(effectiveType);
    }

    private boolean phaseNodeOnShipThatCannotPhase(SkillType effectiveType) {
        return NpcRoleFact.PHASE.valueFor(context.profile(), context.weaponShare()) <= 0f
                && context.identity().serves(effectiveType, NpcDefenceLayer.PHASE);
    }

    private boolean offFocus(SkillType effectiveType) {
        if (context.eliteLeansOn(effectiveType)) {
            return false;
        }
        NpcBuildIdentity.FamilyFit familyFit = context.identity().familyFit(effectiveType);
        return familyFit == NpcBuildIdentity.FamilyFit.OFF_FOCUS
                || familyFit == NpcBuildIdentity.FamilyFit.SUPPLEMENT && !context.supplementRoomLeft();
    }

    private float identityMultiplier(SkillType effectiveType) {
        if (context.eliteLeansOn(effectiveType)) {
            return context.identityPressure(effectiveType);
        }
        NpcBuildIdentity identity = context.identity();
        float multiplier = offFocus(effectiveType) ? quality.cutToFraction(OFF_FOCUS_FRACTION) : UNBIASED;
        if (identity.layerFit(effectiveType) == NpcBuildIdentity.Fit.OFF) {
            multiplier *= quality.cutToFraction(OFF_LAYER_FRACTION);
        }
        if (identity.bandFit(effectiveType) == NpcBuildIdentity.Fit.OFF) {
            multiplier *= quality.cutToFraction(OFF_BAND_FRACTION);
        }
        return multiplier * context.identityPressure(effectiveType);
    }

    private float powerMultiplier(SkillType effectiveType) {
        return quality.powerMultiplier(NpcNodeTags.powerOf(effectiveType));
    }

    private float onEliteIdentity(SkillType effectiveType, float tagScore) {
        return context.eliteLeansOn(effectiveType) ? Math.max(tagScore, NpcRelevance.FOCUS) : tagScore;
    }

    private double scaledNodeWorth(SkillType scaledType) {
        return onEliteIdentity(scaledType, relevance.of(scaledType.getTags(), NpcNodeTags.of(scaledType))) * context.momentum().multiplier(scaledType)
                * identityMultiplier(scaledType) * powerMultiplier(scaledType) * mobilityMultiplier(scaledType);
    }

    float mobilityMultiplier(SkillType effectiveType) {
        if (!context.fastHull()) {
            return UNBIASED;
        }
        return mobilityByType.computeIfAbsent(effectiveType, NpcMobility::serves) ? NpcMobility.FAST_HULL_FRACTION : UNBIASED;
    }

    double value(NpcReach reach, String nodeId) {
        return routeScoresFor(reach).routeScore(nodeId) / Math.max(ON_THEME_STEP_COST, reach.travel(nodeId));
    }

    private NpcRouteScores routeScoresFor(NpcReach reach) {
        if (reach != scoredReach) {
            scoredReach = reach;
            routeScores = new NpcRouteScores(reach, context.affinityValue(), this::scaledNodeWorth);
        }
        return routeScores;
    }

    SearchScores newSearchScores() {
        return new SearchScores();
    }

    double sharpened(double weight) {
        return quality.sharpened(weight);
    }

    static float stepCostFor(double score) {
        float onTheme = (float) Math.min(1d, score / NpcRelevance.FOCUS);
        return OFF_THEME_STEP_COST - (OFF_THEME_STEP_COST - ON_THEME_STEP_COST) * onTheme;
    }

    private float tagScore(SkillNode node, SkillType option, SkillType effectiveType) {
        ChoiceKey choiceKey = new ChoiceKey(node.getId(), option == null ? null : option.getId());
        return tagScoreByChoice.computeIfAbsent(choiceKey, key -> relevance.of(node.effectiveTags(option), NpcNodeTags.of(effectiveType)));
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
