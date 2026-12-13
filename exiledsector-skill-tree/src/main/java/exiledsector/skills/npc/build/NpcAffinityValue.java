package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.scoring.NpcRelevance;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

final class NpcAffinityValue {

    static final float PLAIN_TRAVEL_SCORE = NpcRelevance.UNTHEMED;
    static final float SCALED_NODE_SHARE_PER_STEP = 0.5f;
    private static final Object NPC_BUILD_ORIGIN = new Object();

    record ScaledNode(SkillType type, List<AffinityScaling> scalings) {

        int stepsGained(Map<SkillEffect, Float> before, Map<SkillEffect, Float> after) {
            int mostSteps = 0;
            for (AffinityScaling scaling : scalings) {
                mostSteps = Math.max(mostSteps, scaling.stepsReached(after) - scaling.stepsReached(before));
            }
            return mostSteps;
        }
    }

    record RouteAffinity(List<SkillTypeEffect> routeEffects, Map<SkillEffect, Float> totals) {
    }

    private final HullSize hullSize;
    private final List<SkillTypeEffect> heldAffinityEffects = new ArrayList<>();
    private final List<ScaledNode> heldScaledNodes = new ArrayList<>();
    private final Map<SkillType, Boolean> affinityTravelByType = new IdentityHashMap<>();
    private RouteAffinity held = new RouteAffinity(List.of(), Map.of());

    NpcAffinityValue(HullSize hullSize) {
        this.hullSize = hullSize;
    }

    void clear() {
        heldAffinityEffects.clear();
        heldScaledNodes.clear();
        held = new RouteAffinity(List.of(), Map.of());
    }

    void record(SkillType allocatedType) {
        if (allocatedType == null) {
            return;
        }
        List<SkillTypeEffect> affinityEffects = affinityEffectsOf(allocatedType);
        List<AffinityScaling> scalings = new ArrayList<>();
        for (SkillTypeEffect effect : allocatedType.effectsFor(hullSize)) {
            AffinityScaling scaling = effect.effect().affinityScaling();
            if (scaling != null) {
                scalings.add(scaling);
            }
        }
        if (!scalings.isEmpty()) {
            heldScaledNodes.add(new ScaledNode(allocatedType, List.copyOf(scalings)));
        }
        if (!affinityEffects.isEmpty()) {
            heldAffinityEffects.addAll(affinityEffects);
            held = new RouteAffinity(List.of(), totalsOf(List.of()));
        }
    }

    boolean isAffinityTravel(SkillType type) {
        return type != null && affinityTravelByType.computeIfAbsent(type, this::onlyRaisesAffinity);
    }

    private boolean onlyRaisesAffinity(SkillType type) {
        if (type.getTier() != SkillTier.SMALL) {
            return false;
        }
        List<SkillTypeEffect> effects = type.effectsFor(hullSize);
        return !effects.isEmpty() && effects.stream().allMatch(effect -> AffinitySteps.isAffinity(effect.effect()));
    }

    boolean readsSteps() {
        return !heldScaledNodes.isEmpty();
    }

    RouteAffinity held() {
        return held;
    }

    RouteAffinity extend(RouteAffinity before, SkillType affinityType) {
        List<SkillTypeEffect> routeEffects = new ArrayList<>(before.routeEffects());
        routeEffects.addAll(affinityEffectsOf(affinityType));
        return new RouteAffinity(List.copyOf(routeEffects), totalsOf(routeEffects));
    }

    double score(SkillType affinityType, ToDoubleFunction<SkillType> worthOf) {
        if (!readsSteps()) {
            return PLAIN_TRAVEL_SCORE;
        }
        return score(held, extend(held, affinityType), worthOf);
    }

    double score(RouteAffinity before, RouteAffinity after, ToDoubleFunction<SkillType> worthOf) {
        double gained = 0d;
        for (ScaledNode scaledNode : heldScaledNodes) {
            int wholeSteps = scaledNode.stepsGained(before.totals(), after.totals());
            if (wholeSteps > 0) {
                gained += wholeSteps * worthOf.applyAsDouble(scaledNode.type()) * SCALED_NODE_SHARE_PER_STEP;
            }
        }
        return PLAIN_TRAVEL_SCORE + gained;
    }

    private List<SkillTypeEffect> affinityEffectsOf(SkillType type) {
        List<SkillTypeEffect> affinityEffects = new ArrayList<>();
        for (SkillTypeEffect effect : type.effectsFor(hullSize)) {
            if (AffinitySteps.feedsAffinityTotals(effect.effect())) {
                affinityEffects.add(effect);
            }
        }
        return affinityEffects;
    }

    private Map<SkillEffect, Float> totalsOf(List<SkillTypeEffect> routeEffects) {
        List<SkillTypeEffect> effects = new ArrayList<>(heldAffinityEffects);
        effects.addAll(routeEffects);
        if (effects.isEmpty()) {
            return Map.of();
        }
        return AffinitySteps.totals(List.of(new EffectContribution(NPC_BUILD_ORIGIN, "", effects, null, null, false, false)));
    }
}
