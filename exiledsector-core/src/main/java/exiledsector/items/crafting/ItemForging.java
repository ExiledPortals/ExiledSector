package exiledsector.items.crafting;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemKind;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.CrossTypeModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.ScaleContext;
import exiledsector.skills.tags.TagWeights;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class ItemForging {

    private ItemForging() {
    }

    public static boolean lowerIsBetter(Item item, String effectName) {
        ModifierEffect effect = item.modifierEffects().byName(effectName);
        return effect != null && effect.invertsDescriptionColours();
    }

    private static float bestRoll(Item item, ModifierLine lineDefinition, RolledLine line, ScaleContext context) {
        return lineDefinition.bestRoll(context, lowerIsBetter(item, line.effectName()));
    }

    private static boolean improves(Item item, ModifierLine lineDefinition, RolledLine line, ScaleContext context) {
        return lineDefinition != null && lineDefinition.canVary()
                && lineDefinition.isBetter(bestRoll(item, lineDefinition, line, context), line.magnitude(), context,
                        lowerIsBetter(item, line.effectName()));
    }

    public static List<ItemKind> graftTypes(Item item) {
        return ItemKind.sectionItemTypes().stream().filter(sourceType -> !graftSides(item, sourceType).isEmpty()).toList();
    }

    public static RolledModifier graft(Item item, ItemKind sourceType, Random random) {
        List<List<PoolEntry>> sides = graftSides(item, sourceType);
        if (sides.isEmpty()) {
            return null;
        }
        RolledModifier added = AffixLayout.rollFrom(sides, random, TagWeights.NONE).asGrafted();
        item.addExplicit(added);
        return added;
    }

    private static List<List<PoolEntry>> graftSides(Item item, ItemKind sourceType) {
        ItemDefinition definition = item.definition();
        if (definition == null) {
            return List.of();
        }
        Set<String> presentEffects = RolledModifier.effectNames(item.explicits());
        List<PoolEntry> foreign = CrossTypeModifiers.foreignPool(sourceType, definition).stream()
                .filter(entry -> !entry.modifier().sharesEffectWith(presentEffects)).toList();
        return AffixLayout.openSides(definition, item.explicits(), item.tier(), sideOf(foreign, ModifierSlot.PREFIX), sideOf(foreign, ModifierSlot.SUFFIX));
    }

    private static List<PoolEntry> sideOf(List<PoolEntry> pool, ModifierSlot slot) {
        return pool.stream().filter(entry -> entry.slot() == slot).toList();
    }

    public static List<RolledModifier> excisable(Item item) {
        ItemDefinition definition = item.definition();
        if (definition == null || definition.unique()) {
            return List.of();
        }
        return item.explicits().stream().filter(rolled -> !rolled.immutable()).toList();
    }

    public static boolean excise(Item item, RolledModifier removed) {
        if (!excisable(item).contains(removed)) {
            return false;
        }
        item.removeExplicit(removed);
        return true;
    }

    public static List<RolledModifier> perfectible(Item item) {
        return item.explicits().stream().filter(rolled -> !perfected(item, rolled).equals(rolled)).toList();
    }

    public static boolean perfect(Item item, RolledModifier chosen) {
        int index = item.explicits().indexOf(chosen);
        if (index < 0) {
            return false;
        }
        RolledModifier perfected = perfected(item, chosen);
        if (perfected.equals(chosen)) {
            return false;
        }
        List<RolledModifier> modifiers = new ArrayList<>(item.explicits());
        modifiers.set(index, perfected);
        item.replaceExplicits(modifiers);
        return true;
    }

    /*
     * @sps item-forging.perfected
     * @what Preview a modifier with each improvable variable line moved to its best roll for the item's tier.
     * @params item - Source of the modifier definition, scaling context and effect preferences.
     * @params rolled - Explicit modifier whose lines are candidates for improvement.
     * @returns The original roll if its definition is missing, otherwise a mapped roll retaining fixed, unknown and unimproved lines.
     * @sideEffects none
     * @post The item's installed modifiers remain unchanged.
     */
    private static RolledModifier perfected(Item item, RolledModifier rolled) {
        Modifier modifier = item.explicitModifier(rolled.modifierId());
        ScaleContext context = item.scaleContext(null);
        if (modifier == null) {
            return rolled;
        }
        return rolled.mapLines(line -> {
            ModifierLine lineDefinition = modifier.line(line.effectName());
            return improves(item, lineDefinition, line, context) ? new RolledLine(line.effectName(), bestRoll(item, lineDefinition, line, context)) : line;
        });
    }
}
