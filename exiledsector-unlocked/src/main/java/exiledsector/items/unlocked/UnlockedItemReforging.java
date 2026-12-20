package exiledsector.items.unlocked;

import exiledsector.data.WeightedPick;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.ItemCorruption;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.drop.DroppableDefinitions;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.tags.TagWeights;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

public final class UnlockedItemReforging {

    static final int MODIFIERS_ADDED_BECOMING_RARE = 2;
    static final int MODIFIERS_KEPT_BECOMING_COMMON = 2;

    private UnlockedItemReforging() {
    }

    public static Item becomeRare(ItemStore store, UnlockedItem item, Random random) {
        return switch (item.rarity()) {
            case COMMON -> commonBecameRare(store, item, random);
            case RARE -> rareBecameCommon(store, item, random);
            case UNIQUE -> uniqueBecameRare(store, item, random);
        };
    }

    private static Item commonBecameRare(ItemStore store, UnlockedItem item, Random random) {
        Item replacement = Item.create(item.id(), item.catalogue().rareId(), item.seed(), item.explicits());
        replacement.copyTraitsFrom(item);
        for (int added = 0; added < MODIFIERS_ADDED_BECOMING_RARE; added++) {
            if (ItemCrafting.augment(replacement, random, TagWeights.NONE) == null) {
                return null;
            }
        }
        return ItemCorruption.replaced(store, item, replacement);
    }

    private static Item rareBecameCommon(ItemStore store, UnlockedItem item, Random random) {
        List<RolledModifier> prefixes = onSide(item.explicits(), ModifierSlot.PREFIX);
        List<RolledModifier> suffixes = onSide(item.explicits(), ModifierSlot.SUFFIX);
        int keptPrefixes = suffixes.isEmpty() ? MODIFIERS_KEPT_BECOMING_COMMON : 1;
        int keptSuffixes = prefixes.isEmpty() ? MODIFIERS_KEPT_BECOMING_COMMON : 1;
        List<RolledModifier> kept = new ArrayList<>(pick(prefixes, keptPrefixes, random));
        kept.addAll(pick(suffixes, keptSuffixes, random));
        Item replacement = Item.create(item.id(), item.catalogue().commonId(), item.seed(), kept);
        return ItemCorruption.replaced(store, item, replacement);
    }

    private static List<RolledModifier> onSide(List<RolledModifier> modifiers, ModifierSlot side) {
        return modifiers.stream().filter(rolled -> rolled.slot() == side).toList();
    }

    private static List<RolledModifier> pick(List<RolledModifier> side, int count, Random random) {
        List<Integer> indices = new ArrayList<>();
        for (int index = 0; index < side.size(); index++) {
            indices.add(index);
        }
        Collections.shuffle(indices, random);
        List<Integer> keptIndices = new ArrayList<>(indices.subList(0, Math.min(count, indices.size())));
        Collections.sort(keptIndices);
        return keptIndices.stream().map(side::get).toList();
    }

    private static Item uniqueBecameRare(ItemStore store, UnlockedItem item, Random random) {
        UnlockedCatalogue catalogue = item.catalogue();
        ItemDefinition rare = catalogue.forBase(ItemDefinitions.get(catalogue.rareId()), item.baseId());
        List<Integer> modifierCounts = rare == null ? List.of() : ItemCorruption.rareBaseModifierCounts(rare);
        if (modifierCounts.isEmpty()) {
            return null;
        }
        long seed = random.nextLong();
        int modifierCount = modifierCounts.get(random.nextInt(modifierCounts.size()));
        Item replacement = Item.create(item.id(), rare.id(), seed, ItemRoller.roll(rare, seed, ItemRoll.withModifierCount(modifierCount)));
        return ItemCorruption.replaced(store, item, replacement);
    }

    public static Item becomeUnique(ItemStore store, UnlockedItem item, Random random, Predicate<ItemDefinition> allowedUniques) {
        ItemDefinition unique = WeightedPick.pick(uniquesFor(item, allowedUniques), ItemDefinition::rarity, random);
        if (unique == null) {
            return null;
        }
        long seed = random.nextLong();
        Item replacement = Item.create(item.id(), unique.id(), seed, ItemRoller.roll(unique, seed, ItemRoll.atTier(item.tier())));
        return ItemCorruption.replaced(store, item, replacement);
    }

    static List<ItemDefinition> uniquesFor(UnlockedItem item, Predicate<ItemDefinition> allowedUniques) {
        return ItemDefinitions.ofType(item.catalogue().itemType()).stream()
                .filter(definition -> sharesBase(item, definition) && !definition.id().equals(item.definitionId())
                        && DroppableDefinitions.isDroppableOfItsType(definition) && allowedUniques.test(definition))
                .toList();
    }

    public static boolean sharesBase(UnlockedItem item, ItemDefinition unique) {
        return unique.unique() && item.baseId() != null && Objects.equals(item.catalogue().uniqueBaseId(unique.id()), item.baseId());
    }
}
