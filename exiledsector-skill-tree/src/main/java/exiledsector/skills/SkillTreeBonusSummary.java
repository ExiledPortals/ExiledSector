package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.effects.SkillTreeEffectSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class SkillTreeBonusSummary {

    public record Summary(SkillType root, int level, int nodeCount, List<SkillType> notables, List<DescriptionLine> bonuses,
                          Set<DiminishedStat> diminishedStats, float fluxReservedPercent,
                          Map<SkillEffect, Float> permanentTotals) {
    }

    public record EffectLine(SkillEffect effect, float magnitude, Float temporarySeconds, DescriptionLine line) {
    }

    private SkillTreeBonusSummary() {
    }

    public static Summary of(ShipSkillData data, HullSize hullSize) {
        return of(data, hullSize, 1f);
    }

    public static Summary of(ShipSkillData data, HullSize hullSize, float bonusScale) {
        return of(data, hullSize, bonusScale, List.of());
    }

    public static Summary of(ShipSkillData data, HullSize hullSize, float bonusScale, List<EffectContribution> otherContributions) {
        return of(data, hullSize, bonusScale, otherContributions, StatBaseline.NONE, DiminishingReturns.OFF);
    }

    public static Summary of(ShipSkillData data, HullSize hullSize, float bonusScale, List<EffectContribution> otherContributions,
                             StatBaseline statBaseline, DiminishingReturns.Config diminishing) {
        SkillType root = null;
        int nodeCount = 0;
        List<SkillType> notables = new ArrayList<>();
        List<AllocatedNode> allocatedNodes = AllocatedNode.of(data);
        for (AllocatedNode allocated : allocatedNodes) {
            SkillType type = allocated.effectiveType();
            SkillTier tier = allocated.node().getType().getTier();
            if (tier == SkillTier.ROOT && root == null) {
                root = type;
            } else {
                nodeCount++;
            }
            if (tier == SkillTier.NOTABLE || tier == SkillTier.KEYSTONE) {
                notables.add(type);
            }
        }
        List<EffectContribution> contributions = new ArrayList<>(SkillTreeEffectSource.contributions(data, hullSize));
        contributions.addAll(otherContributions);
        EffectTotals effectTotals = EffectTotals.of(contributions, bonusScale, statBaseline, diminishing);
        Map<SkillEffect, Float> permanentTotals = permanentTotals(effectTotals.groups());
        return new Summary(root, data.getLevel(), nodeCount, notables, describe(effectTotals.groups()), effectTotals.diminishedStats(),
                FluxReservation.reservedPercent(permanentTotals), permanentTotals);
    }

    private static Map<SkillEffect, Float> permanentTotals(List<EffectTotals.Group> groups) {
        for (EffectTotals.Group group : groups) {
            if (group.temporarySeconds() == null) {
                return group.totals();
            }
        }
        return Map.of();
    }

    private static List<DescriptionLine> describe(List<EffectTotals.Group> groups) {
        return lines(groups, effect -> true).stream().map(EffectLine::line).toList();
    }

    public static List<EffectLine> lines(List<EffectTotals.Group> groups, Predicate<SkillEffect> permanentShown) {
        List<EffectLine> lines = new ArrayList<>();
        for (EffectTotals.Group group : groups) {
            boolean permanent = group.temporarySeconds() == null;
            List<SkillTypeEffect> effects = new ArrayList<>();
            group.totals().forEach((effect, total) -> {
                float shownTotal = rounded(total);
                if ((!effect.isMultiplicative() || shownTotal != 0f) && (!permanent || permanentShown.test(effect))) {
                    effects.add(new SkillTypeEffect(effect, shownTotal));
                }
            });
            for (DescribedEffects.Line described : DescribedEffects.of(effects, null)) {
                SkillTypeEffect effect = described.effect();
                lines.add(new EffectLine(effect.effect(), effect.magnitude(), group.temporarySeconds(),
                        new DescriptionLine(withDuration(described.text(), group.temporarySeconds()),
                                effect.effect().invertsDescriptionColours())));
            }
        }
        return lines;
    }

    static float rounded(float total) {
        return Math.round(total * 100f) / 100f;
    }

    private static StyledText withDuration(StyledText text, Float seconds) {
        if (seconds == null) {
            return text;
        }
        return Translation.msg("summary.forFirst").arg("seconds", seconds).arg("text", text).styled();
    }
}
