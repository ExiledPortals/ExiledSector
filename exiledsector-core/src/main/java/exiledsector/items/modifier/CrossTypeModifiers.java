package exiledsector.items.modifier;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemKind;
import exiledsector.items.ItemType;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CrossTypeModifiers {

    private CrossTypeModifiers() {
    }

    public static List<PoolEntry> poolOf(ItemKind itemType) {
        Map<String, PoolEntry> entriesById = new LinkedHashMap<>();
        for (ItemDefinition definition : ItemDefinitions.all()) {
            if (itemType != null && definition.kind() == itemType && !definition.unique()) {
                definition.pool().forEach(entry -> entriesById.putIfAbsent(entry.modifier().id(), entry));
            }
        }
        return List.copyOf(entriesById.values());
    }

    public static Set<String> effectsOf(ItemKind itemType) {
        Set<String> effects = new HashSet<>();
        poolOf(itemType).forEach(entry -> effects.addAll(entry.modifier().effectNames()));
        return effects;
    }

    public static List<PoolEntry> foreignPool(ItemKind sourceType, ItemDefinition target) {
        ItemKind ownType = target == null ? null : target.kind();
        if (ownType == null || sourceType == null || sourceType == ownType || !sourceType.fitsSection() || sourceType.type() != target.type()) {
            return List.of();
        }
        Set<String> ownEffects = effectsOf(ownType);
        return poolOf(sourceType).stream().filter(entry -> carriesOver(entry.modifier(), ownEffects)).toList();
    }

    public static boolean carriesOver(Modifier modifier, Set<String> ownEffects) {
        return !ModifierSources.isReserved(modifier.id()) && !partBound(modifier) && !modifier.sharesEffectWith(ownEffects);
    }

    public static boolean partBound(Modifier modifier) {
        ModifierEffects effects = ItemEffects.forType(ItemType.HULL_ITEM);
        return modifier.lines().stream()
                .anyMatch(line -> effects.byName(line.effectName()) instanceof SkillEffect skillEffect && skillEffect.socketedItemScaling() != null);
    }

    public static Modifier resolve(String modifierId, ItemType itemType) {
        Modifier catalogued = ItemModifiers.get(modifierId);
        if (catalogued != null) {
            return ItemModifiers.itemTypes(modifierId).contains(itemType) ? catalogued : null;
        }
        for (ItemDefinition definition : ItemDefinitions.ofType(itemType)) {
            PoolEntry entry = definition.poolEntryFor(modifierId);
            if (entry != null) {
                return entry.modifier();
            }
        }
        return null;
    }
}
