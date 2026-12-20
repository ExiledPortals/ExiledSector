package exiledsector.items.weapon;

import exiledsector.data.WeightedPick;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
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

final class UnlockedWeaponReforging {

    static final int MODIFIERS_ADDED_BECOMING_RARE = 2;
    static final int MODIFIERS_KEPT_BECOMING_COMMON = 2;

    private UnlockedWeaponReforging() {
    }

    static Item becomeRare(ItemStore store, UnlockedWeapon weapon, Random random) {
        return switch (weapon.rarity()) {
            case COMMON -> commonBecameRare(store, weapon, random);
            case RARE -> rareBecameCommon(store, weapon, random);
            case UNIQUE -> uniqueBecameRare(store, weapon, random);
        };
    }

    private static Item commonBecameRare(ItemStore store, UnlockedWeapon weapon, Random random) {
        Item replacement = Item.create(weapon.id(), UnlockedWeaponDefinitions.RARE_ID, weapon.seed(), weapon.explicits());
        replacement.copyTraitsFrom(weapon);
        for (int added = 0; added < MODIFIERS_ADDED_BECOMING_RARE; added++) {
            if (ItemCrafting.augment(replacement, random, TagWeights.NONE) == null) {
                return null;
            }
        }
        return ItemCorruption.replaced(store, weapon, replacement);
    }

    private static Item rareBecameCommon(ItemStore store, UnlockedWeapon weapon, Random random) {
        List<RolledModifier> prefixes = onSide(weapon.explicits(), ModifierSlot.PREFIX);
        List<RolledModifier> suffixes = onSide(weapon.explicits(), ModifierSlot.SUFFIX);
        int keptPrefixes = suffixes.isEmpty() ? MODIFIERS_KEPT_BECOMING_COMMON : 1;
        int keptSuffixes = prefixes.isEmpty() ? MODIFIERS_KEPT_BECOMING_COMMON : 1;
        List<RolledModifier> kept = new ArrayList<>(pick(prefixes, keptPrefixes, random));
        kept.addAll(pick(suffixes, keptSuffixes, random));
        Item replacement = Item.create(weapon.id(), UnlockedWeaponDefinitions.COMMON_ID, weapon.seed(), kept);
        return ItemCorruption.replaced(store, weapon, replacement);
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

    private static Item uniqueBecameRare(ItemStore store, UnlockedWeapon weapon, Random random) {
        ItemDefinition rare = WeaponModifierPool.forBaseWeapon(ItemDefinitions.get(UnlockedWeaponDefinitions.RARE_ID), weapon.baseWeaponId());
        List<Integer> modifierCounts = rare == null ? List.of() : ItemCorruption.rareBaseModifierCounts(rare);
        if (modifierCounts.isEmpty()) {
            return null;
        }
        long seed = random.nextLong();
        int modifierCount = modifierCounts.get(random.nextInt(modifierCounts.size()));
        Item replacement = Item.create(weapon.id(), rare.id(), seed, ItemRoller.roll(rare, seed, ItemRoll.withModifierCount(modifierCount)));
        return ItemCorruption.replaced(store, weapon, replacement);
    }

    static Item becomeUnique(ItemStore store, UnlockedWeapon weapon, Random random, Predicate<ItemDefinition> allowedUniques) {
        ItemDefinition unique = WeightedPick.pick(uniquesFor(weapon, allowedUniques), ItemDefinition::rarity, random);
        if (unique == null) {
            return null;
        }
        long seed = random.nextLong();
        Item replacement = Item.create(weapon.id(), unique.id(), seed, ItemRoller.roll(unique, seed, ItemRoll.atTier(weapon.tier())));
        return ItemCorruption.replaced(store, weapon, replacement);
    }

    static List<ItemDefinition> uniquesFor(UnlockedWeapon weapon, Predicate<ItemDefinition> allowedUniques) {
        return ItemDefinitions.ofType(ItemType.WEAPON).stream()
                .filter(definition -> sharesBaseWeapon(weapon, definition) && !definition.id().equals(weapon.definitionId())
                        && DroppableDefinitions.isDroppableOfItsType(definition) && allowedUniques.test(definition))
                .toList();
    }

    static boolean sharesBaseWeapon(UnlockedWeapon weapon, ItemDefinition unique) {
        return unique.unique() && weapon.baseWeaponId() != null
                && Objects.equals(UnlockedWeaponDefinitions.uniqueBaseWeaponId(unique.id()), weapon.baseWeaponId());
    }
}
