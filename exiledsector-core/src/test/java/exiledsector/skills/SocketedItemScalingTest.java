package exiledsector.skills;

import exiledsector.items.HullItemType;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.special.HullItemTypeEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class SocketedItemScalingTest {

    private record Socketed(HullItemType hullItemType) implements SocketedItem {
    }

    private static SkillTypeEffect effect(SkillEffect effect, float magnitude) {
        return new SkillTypeEffect(effect, magnitude);
    }

    private static SkillTypeEffect hull(float magnitude) {
        return effect(DefenseSkillEffect.HULL_PERCENT, magnitude);
    }

    private static EffectContribution item(HullItemType hullItemType, SkillTypeEffect... effects) {
        return EffectContribution.scaledPermanent(new Socketed(hullItemType), hullItemType.id() + "_", List.of(effects));
    }

    private static EffectContribution node(SkillTypeEffect... effects) {
        return EffectContribution.scaledPermanent("node", "node_", List.of(effects));
    }

    private static float total(List<EffectContribution> contributions, SkillEffect effect) {
        return contributions.stream().flatMap(contribution -> contribution.effects().stream())
                .filter(applied -> applied.effect() == effect).map(SkillTypeEffect::magnitude).reduce(0f, Float::sum);
    }

    @Test
    void withoutScalingEffectsTheContributionsAreReturnedUnchanged() {
        List<EffectContribution> contributions = List.of(item(HullItemType.BRIDGE, hull(5f)), node(hull(3f)));

        assertSame(contributions, SocketedItemScaling.withScaledItems(contributions));
    }

    @Test
    void theHullItemEffectScalesSectionItemsSubroutinesAndDoctrineArchivesButNotNodes() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.SHIELD_GENERATOR, hull(10f)),
                item(HullItemType.SUBROUTINE, hull(20f)),
                item(HullItemType.DOCTRINE_ARCHIVE, hull(30f)),
                node(hull(5f), effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 50f))));

        assertEquals((10f + 20f + 30f) * 1.5f + 5f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
    }

    @Test
    void percentsFromEverySourceAddUp() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.BRIDGE, effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 100f)),
                item(HullItemType.REACTOR, hull(10f)),
                node(effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 50f), effect(HullItemTypeEffect.of(HullItemType.REACTOR), 100f))));

        assertEquals(10f * 3.5f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
    }

    @Test
    void scalingEffectsAreNeverScaledThemselves() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.BRIDGE, hull(1f), effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 100f)),
                item(HullItemType.SHIELD_GENERATOR, effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 100f)),
                node(effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 50f))));

        assertEquals(250f, total(scaled, SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT), 1e-4f);
        assertEquals(3.5f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
    }

    @Test
    void theDrawbackEffectScalesOnlyLinesThatWorkAgainstTheShip() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.SHIELD_GENERATOR, hull(10f), hull(-4f), effect(LogisticsSkillEffect.SUPPLIES_PER_MONTH_MULT, 10f)),
                node(effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_DRAWBACK_EFFECT_PERCENT, -50f))));

        assertEquals(8f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
        assertEquals(5f, total(scaled, LogisticsSkillEffect.SUPPLIES_PER_MONTH_MULT), 1e-4f);
    }

    @Test
    void scalingNeverFlipsALineAndIgnoresTemporarySources() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.SHIELD_GENERATOR, hull(10f)),
                node(effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, -150f)),
                new EffectContribution("buff", "buff_", List.of(effect(SpecialSkillEffect.SOCKETED_HULL_ITEM_EFFECT_PERCENT, 500f)),
                        5f, null, true, true)));

        assertEquals(0f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
    }

    @Test
    void aTypeEffectScalesOnlyItemsOfItsType() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.REACTOR, hull(10f)),
                item(HullItemType.BRIDGE, hull(10f)),
                item(HullItemType.SUBROUTINE, hull(20f)),
                item(HullItemType.DOCTRINE_ARCHIVE, hull(40f)),
                node(effect(HullItemTypeEffect.of(HullItemType.REACTOR), 50f), effect(HullItemTypeEffect.of(HullItemType.SUBROUTINE), 100f),
                        effect(HullItemTypeEffect.of(HullItemType.DOCTRINE_ARCHIVE), -50f))));

        assertEquals(10f * 1.5f + 10f + 20f * 2f + 40f * 0.5f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
    }

    @Test
    void everyHullItemTypeHasATypeEffectFoundByName() {
        assertEquals(HullItemType.values().length, HullItemTypeEffect.all().size());
        assertSame(HullItemTypeEffect.of(HullItemType.BRIDGE), SkillEffect.byName("BRIDGE_ITEM_EFFECT_PERCENT"));
        assertSame(HullItemTypeEffect.of(HullItemType.FLIGHT_DECK), SkillEffect.byName("FLIGHT_DECK_ITEM_EFFECT_PERCENT"));
        assertSame(HullItemTypeEffect.of(HullItemType.SUBROUTINE), SkillEffect.byName("SUBROUTINE_EFFECT_PERCENT"));
        assertSame(HullItemTypeEffect.of(HullItemType.DOCTRINE_ARCHIVE), SkillEffect.byName("DOCTRINE_ARCHIVE_EFFECT_PERCENT"));
    }

    @Test
    void theSubroutineDrawbackEffectScalesOnlySubroutineDrawbacks() {
        List<EffectContribution> scaled = SocketedItemScaling.withScaledItems(List.of(
                item(HullItemType.SHIELD_GENERATOR, hull(-2f)),
                item(HullItemType.SUBROUTINE, hull(4f), hull(-2f)),
                node(effect(SpecialSkillEffect.SUBROUTINE_DRAWBACK_EFFECT_PERCENT, -50f))));

        assertEquals(-2f + 4f - 1f, total(scaled, DefenseSkillEffect.HULL_PERCENT), 1e-4f);
    }
}
