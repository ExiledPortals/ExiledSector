package exiledsector.items.crafting;

import exiledsector.data.WeightedPick;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierExclusivity;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierSlot;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public final class ForgeInfusions {

    public enum Block {
        UNIQUE,
        NONE,
        PRESENT,
        CLASH,
        LIMIT,
        FULL
    }

    @FunctionalInterface
    public interface Source {

        Source NONE = definition -> List.of();

        List<String> modifiersFor(ItemDefinition definition);

        default float weightOf(String modifierId) {
            return 1f;
        }

        default boolean hasRoomFor(List<RolledModifier> present, String modifierId) {
            return true;
        }
    }

    private ForgeInfusions() {
    }

    static List<String> modifiersFor(Item item, Source source) {
        ItemDefinition definition = item == null ? null : item.definition();
        return definition == null || source == null ? List.of() : source.modifiersFor(definition);
    }

    static Block block(Item item, Source source) {
        ItemDefinition definition = item.definition();
        if (definition == null || definition.unique() || definition.keepsOneModifier()) {
            return Block.UNIQUE;
        }
        List<String> candidates = modifiersFor(item, source);
        if (candidates.isEmpty()) {
            return Block.NONE;
        }
        Block firstBlock = null;
        for (String modifierId : candidates) {
            Block candidateBlock = block(item, definition, source, modifierId);
            if (candidateBlock == null) {
                return null;
            }
            if (firstBlock == null) {
                firstBlock = candidateBlock;
            }
        }
        return firstBlock;
    }

    private static Block block(Item item, ItemDefinition definition, Source source, String modifierId) {
        Modifier modifier = modifierId == null ? null : ItemModifiers.get(modifierId);
        if (modifier == null || modifier.slot() == ModifierSlot.IMPLICIT || !ItemModifiers.itemTypes(modifierId).contains(definition.type())) {
            return Block.NONE;
        }
        List<RolledModifier> present = item.explicits();
        if (present.stream().anyMatch(rolled -> rolled.modifierId().equals(modifierId))) {
            return Block.PRESENT;
        }
        Set<String> effects = modifier.effectNames();
        boolean sharesEffect = present.stream().anyMatch(rolled -> rolled.sharesEffectWith(effects));
        if (sharesEffect || ModifierExclusivity.clashesWithRolled(modifierId, present)) {
            return Block.CLASH;
        }
        if (!source.hasRoomFor(present, modifierId)) {
            return Block.LIMIT;
        }
        AffixLayout.Limits limits = AffixLayout.limits(definition.type());
        long sameSide = present.stream().filter(rolled -> rolled.slot() == modifier.slot()).count();
        return present.size() >= limits.maxModifiers() || sameSide >= limits.maxPerSide() ? Block.FULL : null;
    }

    static List<ForgeChoice> choices(Item item, Source source) {
        return block(item, source) == null ? List.of(ForgeChoice.WHOLE_ITEM) : List.of();
    }

    static String refusalReason(ForgeOperation operation, Item item, Source source) {
        Block block = block(item, source);
        return block == null ? null : operation.id() + "." + block.name().toLowerCase(Locale.ROOT);
    }

    static boolean infuse(Item item, Source source, Random random) {
        if (block(item, source) != null) {
            return false;
        }
        List<String> open = modifiersFor(item, source).stream()
                .filter(modifierId -> block(item, item.definition(), source, modifierId) == null)
                .toList();
        item.addExplicit(RolledModifier.roll(ItemModifiers.get(WeightedPick.pickOrUniform(open, source::weightOf, random)), random));
        return true;
    }
}
