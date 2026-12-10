package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.effects.SkillTreeEffectSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class SkillTreeBonusSummary {

    public record Summary(SkillType root, int level, int nodeCount, List<NotableCount> notables, List<DescriptionLine> bonuses,
                          Set<DiminishedStat> diminishedStats, float fluxReservedPercent,
                          Map<SkillEffect, Float> permanentTotals) {
    }

    public record NotableCount(SkillType type, int count, boolean integrated) {
    }

    private record NotableKey(String typeId, boolean integrated) {
    }

    public record EffectLine(SkillEffect effect, Float temporarySeconds, DescriptionLine line) {
    }

    private SkillTreeBonusSummary() {
    }

    public static Summary of(ShipSkillData data, HullSize hullSize, float bonusScale, List<EffectContribution> otherContributions,
                             StatBaseline statBaseline, DiminishingReturns.Config diminishing) {
        SkillType root = null;
        int nodeCount = 0;
        Map<NotableKey, NotableCount> notables = new LinkedHashMap<>();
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
                boolean integrated = IntegratedNodes.isIntegrated(data, allocated.node().getId(), type);
                notables.merge(new NotableKey(type.getId(), integrated), new NotableCount(type, 1, integrated),
                        (counted, added) -> new NotableCount(counted.type(), counted.count() + 1, integrated));
            }
        }
        List<EffectContribution> contributions = new ArrayList<>(SkillTreeEffectSource.contributions(data, hullSize));
        contributions.addAll(otherContributions);
        EffectTotals effectTotals = EffectTotals.of(contributions, bonusScale, statBaseline, diminishing);
        Map<SkillEffect, Float> permanentTotals = permanentTotals(effectTotals.groups());
        return new Summary(root, data.getLevel(), nodeCount, List.copyOf(notables.values()), describe(effectTotals.groups()), effectTotals.diminishedStats(),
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
                lines.add(new EffectLine(effect.effect(), group.temporarySeconds(),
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
