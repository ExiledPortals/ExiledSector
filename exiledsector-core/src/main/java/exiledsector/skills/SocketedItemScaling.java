package exiledsector.skills;

import exiledsector.i18n.StyledText;
import exiledsector.items.HullItemType;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class SocketedItemScaling implements EffectBacking {

    public enum Scope {
        EFFECT, DRAWBACKS
    }

    private static final List<HullItemType> EVERY_HULL_ITEM_TYPE = List.of(HullItemType.values());

    private final Scope scope;
    private final List<HullItemType> scaledTypes;

    private SocketedItemScaling(Scope scope, List<HullItemType> scaledTypes) {
        this.scope = scope;
        this.scaledTypes = scaledTypes;
    }

    public static SocketedItemScaling ofAllHullItems(Scope scope) {
        return new SocketedItemScaling(scope, EVERY_HULL_ITEM_TYPE);
    }

    public static SocketedItemScaling ofType(Scope scope, HullItemType hullItemType) {
        return new SocketedItemScaling(scope, List.of(hullItemType));
    }

    public Scope scope() {
        return scope;
    }

    public List<HullItemType> scaledTypes() {
        return scaledTypes;
    }

    private record Percents(Map<HullItemType, Float> effectByType, Map<HullItemType, Float> drawbacksByType) {

        boolean none() {
            return effectByType.isEmpty() && drawbacksByType.isEmpty();
        }

        float effectFor(SocketedItem item) {
            return effectByType.getOrDefault(item.hullItemType(), 0f);
        }

        float drawbacksFor(SocketedItem item) {
            return drawbacksByType.getOrDefault(item.hullItemType(), 0f);
        }
    }

    @Override
    public boolean supportsTemporaryGating() {
        return false;
    }

    @Override
    public boolean lowerIsBetter() {
        return scope == Scope.DRAWBACKS;
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return EffectText.signed(effect, magnitude).styled();
    }

    public static List<EffectContribution> withScaledItems(List<EffectContribution> contributions) {
        Percents percents = percents(contributions);
        if (percents.none()) {
            return contributions;
        }
        List<EffectContribution> scaled = new ArrayList<>(contributions.size());
        for (EffectContribution contribution : contributions) {
            scaled.add(contribution.origin() instanceof SocketedItem item ? scaled(contribution, item, percents) : contribution);
        }
        return scaled;
    }

    private static Percents percents(List<EffectContribution> contributions) {
        Map<HullItemType, Float> effectByType = new EnumMap<>(HullItemType.class);
        Map<HullItemType, Float> drawbacksByType = new EnumMap<>(HullItemType.class);
        for (EffectContribution contribution : contributions) {
            if (!contribution.permanent()) {
                continue;
            }
            for (SkillTypeEffect effect : contribution.effects()) {
                SocketedItemScaling scaling = effect.effect().socketedItemScaling();
                if (scaling == null) {
                    continue;
                }
                Map<HullItemType, Float> percentByType = scaling.scope() == Scope.DRAWBACKS ? drawbacksByType : effectByType;
                for (HullItemType scaledType : scaling.scaledTypes()) {
                    percentByType.merge(scaledType, effect.magnitude(), Float::sum);
                }
            }
        }
        return new Percents(effectByType, drawbacksByType);
    }

    private static EffectContribution scaled(EffectContribution contribution, SocketedItem item, Percents percents) {
        float itemPercent = percents.effectFor(item);
        float drawbackPercent = percents.drawbacksFor(item);
        if (itemPercent == 0f && drawbackPercent == 0f) {
            return contribution;
        }
        List<SkillTypeEffect> effects = new ArrayList<>(contribution.effects().size());
        for (SkillTypeEffect effect : contribution.effects()) {
            if (effect.effect().socketedItemScaling() != null) {
                effects.add(effect);
                continue;
            }
            float percent = itemPercent + (effect.isDrawback() ? drawbackPercent : 0f);
            effects.add(new SkillTypeEffect(effect.effect(), effect.magnitude() * Math.max(0f, 1f + percent / 100f)));
        }
        return contribution.withEffects(Collections.unmodifiableList(effects));
    }

}
