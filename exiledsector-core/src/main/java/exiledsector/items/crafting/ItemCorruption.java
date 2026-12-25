package exiledsector.items.crafting;

import exiledsector.data.WeightedPick;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.ItemTypes;
import exiledsector.items.drop.DroppableDefinitions;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ItemCorruption {

    public static final float CORRUPTION_RANGE_STRETCH = 0.35f;
    public static final float TWICE_CORRUPTION_RANGE_STRETCH = 0.5f;
    public static final int RARE_BASE_MIN_MODIFIERS = 3;
    public static final int RARE_BASE_MAX_MODIFIERS = 4;
    static final int TWO_IMPLICITS = 2;

    public record Result(CorruptionOutcome outcome, Item item) {

        public boolean destroyed() {
            return outcome == CorruptionOutcome.DESTROYED;
        }
    }

    private record Attempt(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques, float rangeStretch) {
    }

    private ItemCorruption() {
    }

    public static Item corrupt(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques) {
        if (item == null) {
            return null;
        }
        Attempt attempt = new Attempt(store, item, random, allowedUniques, CORRUPTION_RANGE_STRETCH);
        Result result = roll(corruptionOdds(item), random, outcome -> apply(outcome, attempt));
        if (result == null) {
            result = new Result(CorruptionOutcome.NOTHING, item);
        }
        result.item().corrupt(result.outcome());
        return result.item();
    }

    public static boolean canTwiceCorrupt(Item item) {
        return item != null && item.corrupted() && !item.twiceCorrupted() && !item.mirrored();
    }

    public static Result twiceCorrupt(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques) {
        if (!canTwiceCorrupt(item)) {
            return null;
        }
        Attempt attempt = new Attempt(store, item, random, allowedUniques, TWICE_CORRUPTION_RANGE_STRETCH);
        Result result = roll(twiceCorruptionOdds(item), random, outcome -> apply(outcome, attempt));
        if (result == null || result.destroyed() && !store.remove(item)) {
            return null;
        }
        Item corrupted = result.item();
        if (corrupted != item) {
            corrupted.corrupt(item.corruption());
        }
        corrupted.twiceCorrupt(result.outcome());
        return result;
    }

    static CorruptionOdds corruptionOdds(Item item) {
        return ItemTypes.supportOf(item).corruptionOdds(item);
    }

    static CorruptionOdds twiceCorruptionOdds(Item item) {
        return ItemTypes.supportOf(item).twiceCorruptionOdds(item);
    }

    static Result roll(CorruptionOdds odds, Random random, Function<CorruptionOutcome, Item> attempt) {
        if (!odds.fixedChances().isEmpty()) {
            float roll = random.nextFloat();
            for (CorruptionOdds.FixedChance fixed : odds.fixedChances()) {
                if (roll < fixed.chance()) {
                    Item changed = attempt.apply(fixed.outcome());
                    if (changed != null) {
                        return new Result(fixed.outcome(), changed);
                    }
                    break;
                }
                roll -= fixed.chance();
            }
        }
        List<CorruptionOutcome> left = new ArrayList<>(odds.sharedOutcomes());
        while (!left.isEmpty()) {
            CorruptionOutcome outcome = left.remove(random.nextInt(left.size()));
            Item changed = attempt.apply(outcome);
            if (changed != null) {
                return new Result(outcome, changed);
            }
        }
        return null;
    }

    private static Item apply(CorruptionOutcome outcome, Attempt attempt) {
        Item item = attempt.item();
        Random random = attempt.random();
        return switch (outcome) {
            case NOTHING, INNATE, DESTROYED -> item;
            case IMPLICIT_REPLACED -> replaceImplicit(item, random) ? item : null;
            case IMPLICIT_ADDED -> addImplicit(item, random) ? item : null;
            case TWO_IMPLICITS -> replaceImplicitsWithTwo(item, random) ? item : null;
            case VALUES_RANDOMISED -> randomiseValues(item, random, attempt.rangeStretch());
            case MODIFIERS_RANDOMISED -> ItemCrafting.randomiseModifiers(attempt.store(), item, random, attempt.allowedUniques());
            case BECAME_RARE -> ItemTypes.supportOf(item).becomeRare(attempt.store(), item, random);
            case BECAME_UNIQUE -> reforgeAsUnique(attempt.store(), item, random, attempt.allowedUniques());
            case TIER_RAISED, MODIFIERS_EXPANDED, NODE_ADDED -> ItemTypes.corrupt(outcome, item, random);
        };
    }

    static boolean replaceImplicit(Item item, Random random) {
        List<RolledModifier> implicits = new ArrayList<>(item.implicits());
        RolledModifier replacement = rollCorruptionImplicit(item, random, RolledModifier.effectNames(implicits));
        if (replacement == null) {
            return false;
        }
        if (implicits.isEmpty()) {
            implicits.add(replacement);
        } else {
            implicits.set(random.nextInt(implicits.size()), replacement);
        }
        item.replaceImplicits(implicits);
        return true;
    }

    static boolean addImplicit(Item item, Random random) {
        List<RolledModifier> implicits = new ArrayList<>(item.implicits());
        RolledModifier added = rollCorruptionImplicit(item, random, RolledModifier.effectNames(implicits));
        if (added == null) {
            return false;
        }
        implicits.add(added);
        item.replaceImplicits(implicits);
        return true;
    }

    static boolean replaceImplicitsWithTwo(Item item, Random random) {
        List<RolledModifier> implicits = new ArrayList<>(TWO_IMPLICITS);
        for (int index = 0; index < TWO_IMPLICITS; index++) {
            RolledModifier rolled = rollCorruptionImplicit(item, random, RolledModifier.effectNames(implicits));
            if (rolled == null) {
                return false;
            }
            implicits.add(rolled);
        }
        item.replaceImplicits(implicits);
        return true;
    }

    private static RolledModifier rollCorruptionImplicit(Item item, Random random, Set<String> takenEffects) {
        List<Modifier> candidates = item.implicitCorruptionPool().stream().filter(implicit -> !implicit.sharesEffectWith(takenEffects)).toList();
        Set<CorruptionTier> tiers = EnumSet.noneOf(CorruptionTier.class);
        candidates.forEach(candidate -> tiers.add(item.implicitCorruptionTier(candidate.id())));
        CorruptionTier tier = CorruptionTier.roll(tiers, random);
        if (tier == null) {
            return null;
        }
        List<Modifier> inTier = candidates.stream().filter(candidate -> item.implicitCorruptionTier(candidate.id()) == tier).toList();
        Modifier chosen = inTier.get(random.nextInt(inTier.size()));
        return new RolledModifier(chosen.id(), ModifierSlot.IMPLICIT, RolledModifier.roll(chosen, random).lines());
    }

    public static Item reforgeAsRareBase(ItemStore store, Item item, Random random) {
        ItemDefinition uniqueDefinition = item.definition();
        if (uniqueDefinition == null || !uniqueDefinition.unique()) {
            return null;
        }
        List<ItemDefinition> bases = ItemDefinitions.ofType(item.type()).stream()
                .filter(definition -> sameKind(definition, uniqueDefinition) && !definition.unique() && definition.rarity() > 0f).toList();
        return rerollAsRare(store, item, WeightedPick.pick(bases, ItemDefinition::rarity, random), random);
    }

    public static Item rerollAsRare(ItemStore store, Item item, ItemDefinition base, Random random) {
        List<Integer> modifierCounts = base == null ? List.of() : rareBaseModifierCounts(base);
        if (modifierCounts.isEmpty()) {
            return null;
        }
        long seed = random.nextLong();
        int modifierCount = modifierCounts.get(random.nextInt(modifierCounts.size()));
        Item replacement = Item.create(item.id(), base.id(), seed, ItemRoller.roll(base, seed, ItemRoll.withModifierCount(modifierCount)));
        return replaced(store, item, replacement);
    }

    public static List<Integer> rareBaseModifierCounts(ItemDefinition base) {
        List<Integer> counts = new ArrayList<>();
        for (int count = RARE_BASE_MIN_MODIFIERS; count <= RARE_BASE_MAX_MODIFIERS; count++) {
            if (ItemRoller.canRollModifierCount(base, count)) {
                counts.add(count);
            }
        }
        return counts;
    }

    public static Item reforgeAsUnique(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques) {
        ItemDefinition currentDefinition = item.definition();
        if (currentDefinition == null) {
            return null;
        }
        ItemTypeSupport support = ItemTypes.supportOf(item);
        Predicate<ItemDefinition> droppable = ItemDefinitions.isOwnType(item.type())
                ? DroppableDefinitions::isDroppableOfItsType : DroppableDefinitions::isDroppable;
        List<ItemDefinition> uniques = ItemDefinitions.ofType(item.type()).stream()
                .filter(definition -> definition.unique() && sameKind(definition, currentDefinition) && !definition.id().equals(currentDefinition.id())
                        && definition.rarity() > 0f && ItemTypes.rollsAtTier(definition, item.tier()) && droppable.test(definition)
                        && allowedUniques.test(definition) && support.metamorphsInto(item, definition))
                .toList();
        ItemDefinition unique = WeightedPick.pick(uniques, ItemDefinition::rarity, random);
        if (unique == null) {
            return null;
        }
        long seed = random.nextLong();
        Item replacement = Item.create(item.id(), unique.id(), seed, ItemRoller.roll(unique, seed, ItemRoll.atTier(item.tier())));
        return replaced(store, item, replacement);
    }

    private static boolean sameKind(ItemDefinition definition, ItemDefinition other) {
        return definition.hullItemType() == other.hullItemType() && Objects.equals(definition.subtype(), other.subtype());
    }

    public static Item replaced(ItemStore store, Item item, Item replacement) {
        replacement.replaceImplicits(item.implicits());
        replacement.copyTraitsFrom(item);
        replacement.freezeName();
        return store.replace(item, replacement) ? replacement : null;
    }

    static Item randomiseValues(Item item, Random random, float rangeStretch) {
        if (!hasStretchableLine(item, rangeStretch)) {
            return null;
        }
        List<RolledModifier> explicits = new ArrayList<>(item.explicits().size());
        for (RolledModifier rolled : item.explicits()) {
            explicits.add(stretchedReroll(rolled, rolled.immutable() ? null : item.explicitModifier(rolled.modifierId()), rangeStretch, random));
        }
        List<RolledModifier> implicits = new ArrayList<>(item.implicits().size());
        for (RolledModifier rolled : item.implicits()) {
            implicits.add(stretchedReroll(rolled, item.implicitModifier(rolled.modifierId()), rangeStretch, random));
        }
        item.replaceExplicits(explicits);
        item.replaceImplicits(implicits);
        return item;
    }

    private static boolean hasStretchableLine(Item item, float rangeStretch) {
        for (RolledModifier rolled : item.explicits()) {
            if (!rolled.immutable() && hasStretchableLine(rolled, item.explicitModifier(rolled.modifierId()), rangeStretch)) {
                return true;
            }
        }
        for (RolledModifier rolled : item.implicits()) {
            if (hasStretchableLine(rolled, item.implicitModifier(rolled.modifierId()), rangeStretch)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasStretchableLine(RolledModifier rolled, Modifier modifier, float rangeStretch) {
        return modifier != null && rolled.effectNames().stream().anyMatch(effectName -> stretchedForCorruption(modifier.line(effectName), rangeStretch) != null);
    }

    private static RolledModifier stretchedReroll(RolledModifier rolled, Modifier modifier, float rangeStretch, Random random) {
        return modifier == null ? rolled : rolled.rerolled(effectName -> stretchedForCorruption(modifier.line(effectName), rangeStretch), random);
    }

    static ModifierLine stretchedForCorruption(ModifierLine lineDefinition, float rangeStretch) {
        if (lineDefinition == null || !lineDefinition.canVary()) {
            return null;
        }
        if (!lineDefinition.isScaled()) {
            return lineDefinition.widened(rangeStretch);
        }
        return lineDefinition.scalesWithTier() ? lineDefinition.stretchedRollPositions(rangeStretch) : null;
    }
}
