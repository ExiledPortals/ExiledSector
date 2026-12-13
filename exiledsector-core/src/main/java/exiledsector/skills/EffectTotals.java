package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class EffectTotals {

    public record Group(Float temporarySeconds, Map<SkillEffect, Float> totals) {
    }

    private record Duration(Float temporarySeconds) {
    }

    private static final Duration PERMANENT = new Duration(null);

    private final List<EffectContribution> contributions;
    private final Map<SkillEffect, Float> pooledMultipliers;
    private final DamageTakenCaps.Reached reachedCaps;
    private final Set<DiminishedStat> diminishedStats;
    private final List<Group> groups;

    private EffectTotals(List<EffectContribution> contributions, Map<SkillEffect, Float> pooledMultipliers, DamageTakenCaps.Reached reachedCaps,
                         Set<DiminishedStat> diminishedStats, List<Group> groups) {
        this.contributions = contributions;
        this.pooledMultipliers = pooledMultipliers;
        this.reachedCaps = reachedCaps;
        this.diminishedStats = diminishedStats;
        this.groups = groups;
    }

    public static EffectTotals of(List<EffectContribution> contributions, float bonusScale) {
        return of(contributions, bonusScale, StatBaseline.NONE, DiminishingReturns.OFF);
    }

    public static EffectTotals of(List<EffectContribution> treeContributions, float bonusScale, StatBaseline baseline,
                                  DiminishingReturns.Config diminishing) {
        List<EffectContribution> contributions = BallisticEnergyMirror.withMirroredBonuses(
                AffinitySteps.withSteppedBonuses(SocketedItemScaling.withScaledItems(NotableEffectScaling.withScaledNotables(treeContributions))));
        NpcBonusScaling scaling = NpcBonusScaling.of(bonusScale, contributions);
        List<EffectContribution> scaledContributions = new ArrayList<>();
        for (EffectContribution contribution : contributions) {
            List<SkillTypeEffect> scaledEffects = new ArrayList<>();
            for (SkillTypeEffect effect : contribution.effects()) {
                scaledEffects.add(new SkillTypeEffect(effect.effect(), scaling.scaled(contribution, effect.effect(), effect.magnitude())));
            }
            scaledContributions.add(contribution.withEffects(Collections.unmodifiableList(scaledEffects)));
        }
        Map<SkillEffect, Float> diminishingRatios = DiminishingReturns.ratios(diminishing, baseline, permanentSums(scaledContributions));
        List<EffectContribution> resolvedContributions = new ArrayList<>();
        Map<Duration, Map<SkillEffect, Float>> totalsByDuration = new LinkedHashMap<>();
        for (EffectContribution scaled : scaledContributions) {
            Duration duration = new Duration(scaled.temporarySeconds());
            Map<SkillEffect, Float> durationTotals = totalsByDuration.computeIfAbsent(duration, key -> new LinkedHashMap<>());
            List<SkillTypeEffect> effects = PERMANENT.equals(duration) ? diminished(scaled.effects(), diminishingRatios) : scaled.effects();
            resolvedContributions.add(scaled.withEffects(effects));
            for (SkillTypeEffect effect : effects) {
                durationTotals.merge(effect.effect(), effect.magnitude(), (total, magnitude) -> combined(effect.effect(), total, magnitude));
            }
        }
        Map<SkillEffect, Float> permanentTotals = permanentTotals(totalsByDuration.getOrDefault(PERMANENT, Map.of()));
        Map<SkillEffect, Float> pooledMultipliers = new LinkedHashMap<>();
        permanentTotals.forEach((effect, total) -> {
            if (effect.isPooled()) {
                pooledMultipliers.put(effect, total);
            }
        });
        DamageTakenCaps.Reached reachedCaps = DamageTakenCaps.reachedBy(permanentTotals);
        List<Group> groups = new ArrayList<>();
        totalsByDuration.forEach((duration, durationTotals) -> groups.add(PERMANENT.equals(duration)
                ? new Group(null, Collections.unmodifiableMap(DamageTakenCaps.capped(permanentTotals, reachedCaps)))
                : new Group(duration.temporarySeconds(), Collections.unmodifiableMap(durationTotals))));
        return new EffectTotals(List.copyOf(resolvedContributions), Collections.unmodifiableMap(pooledMultipliers), reachedCaps,
                diminishedStatsOf(diminishingRatios), List.copyOf(groups));
    }

    private static DiminishingReturns.Sums permanentSums(List<EffectContribution> contributions) {
        DiminishingReturns.Sums sums = new DiminishingReturns.Sums(new HashMap<>(), new HashMap<>());
        for (EffectContribution contribution : contributions) {
            if (contribution.permanent()) {
                addSigned(sums, contribution.effects());
            }
        }
        return sums;
    }

    private static void addSigned(DiminishingReturns.Sums sums, List<SkillTypeEffect> effects) {
        for (SkillTypeEffect effect : effects) {
            DiminishedStat stat = DiminishedStat.of(effect.effect());
            if (stat != null) {
                (stat.isBonus(effect.magnitude()) ? sums.bonuses() : sums.drawbacks()).merge(effect.effect(), effect.magnitude(), Float::sum);
            }
        }
    }

    private static Set<DiminishedStat> diminishedStatsOf(Map<SkillEffect, Float> diminishingRatios) {
        Set<DiminishedStat> stats = EnumSet.noneOf(DiminishedStat.class);
        diminishingRatios.keySet().forEach(effect -> stats.add(DiminishedStat.of(effect)));
        return Collections.unmodifiableSet(stats);
    }

    private static List<SkillTypeEffect> diminished(List<SkillTypeEffect> effects, Map<SkillEffect, Float> diminishingRatios) {
        if (diminishingRatios.isEmpty()) {
            return effects;
        }
        List<SkillTypeEffect> diminishedEffects = new ArrayList<>(effects.size());
        for (SkillTypeEffect effect : effects) {
            DiminishedStat stat = DiminishedStat.of(effect.effect());
            Float ratio = stat != null && stat.isBonus(effect.magnitude()) ? diminishingRatios.get(effect.effect()) : null;
            diminishedEffects.add(ratio == null ? effect : new SkillTypeEffect(effect.effect(), effect.magnitude() * ratio));
        }
        return Collections.unmodifiableList(diminishedEffects);
    }

    public static Map<SkillEffect, Float> permanentTotals(Map<SkillEffect, Float> sums) {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        sums.forEach((effect, sum) -> totals.put(effect, permanentTotal(effect, sum)));
        return totals;
    }

    private static float permanentTotal(SkillEffect effect, float sum) {
        if (effect.isMultiplicative()) {
            return SkillEffect.addedMultiplier(sum);
        }
        return effect.combinesAsReduction() ? SkillEffect.combinedReduction(sum) : sum;
    }

    public static float combined(SkillEffect effect, float firstMagnitude, float secondMagnitude) {
        if (effect.isMultiplicative()) {
            return compounded(firstMagnitude, secondMagnitude);
        }
        return effect.combinesAsReduction() ? reduced(firstMagnitude, secondMagnitude) : firstMagnitude + secondMagnitude;
    }

    public static float shownTotal(float total) {
        return Math.round(total * 100f) / 100f;
    }

    public static float repeated(SkillEffect effect, float magnitude, int copies) {
        if (copies <= 0) {
            return 0f;
        }
        float total = magnitude;
        for (int copy = 1; copy < copies; copy++) {
            total = combined(effect, total, magnitude);
        }
        return total;
    }

    static float compounded(float firstMultiplier, float secondMultiplier) {
        return SkillEffectSupport.magnitudeFrom(SkillEffectSupport.multFrom(firstMultiplier) * SkillEffectSupport.multFrom(secondMultiplier));
    }

    static float reduced(float firstReduction, float secondReduction) {
        float firstKept = SkillEffectSupport.reductionMult(SkillEffect.combinedReduction(firstReduction));
        float secondKept = SkillEffectSupport.reductionMult(SkillEffect.combinedReduction(secondReduction));
        return (1f - firstKept * secondKept) * 100f;
    }

    public List<EffectContribution> contributions() {
        return contributions;
    }

    public Map<SkillEffect, Float> pooledMultipliers() {
        return pooledMultipliers;
    }

    public List<DamageTakenCaps.Cap> reachedCaps() {
        return reachedCaps.caps();
    }

    public Map<SkillEffect, Float> capAdjustments() {
        return reachedCaps.adjustments();
    }

    public Set<DiminishedStat> diminishedStats() {
        return diminishedStats;
    }

    public List<Group> groups() {
        return groups;
    }
}
