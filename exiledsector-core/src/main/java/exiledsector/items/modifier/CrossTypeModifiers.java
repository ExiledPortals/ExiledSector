package exiledsector.items.modifier;

import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemEffects;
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

    public static List<PoolEntry> poolOf(HullItemType section) {
        Map<String, PoolEntry> entriesById = new LinkedHashMap<>();
        for (ItemDefinition definition : ItemDefinitions.all()) {
            if (section != null && definition.hullItemType() == section && !definition.unique()) {
                definition.pool().forEach(entry -> entriesById.putIfAbsent(entry.modifier().id(), entry));
            }
        }
        return List.copyOf(entriesById.values());
    }

    public static Set<String> effectsOf(HullItemType section) {
        Set<String> effects = new HashSet<>();
        poolOf(section).forEach(entry -> effects.addAll(entry.modifier().effectNames()));
        return effects;
    }

    public static List<PoolEntry> foreignPool(HullItemType sourceSection, ItemDefinition target) {
        HullItemType ownSection = target == null ? null : target.hullItemType();
        if (ownSection == null || sourceSection == null || sourceSection == ownSection || !sourceSection.isSection() || !ownSection.isSection()) {
            return List.of();
        }
        Set<String> ownEffects = effectsOf(ownSection);
        return poolOf(sourceSection).stream().filter(entry -> carriesOver(entry.modifier(), ownEffects)).toList();
    }

    public static boolean carriesOver(Modifier modifier, Set<String> ownEffects) {
        return !ModifierSources.isReserved(modifier.id()) && !partBound(modifier) && !modifier.sharesEffectWith(ownEffects);
    }

    public static boolean partBound(Modifier modifier) {
        ModifierEffects effects = ItemEffects.forType(ItemType.HULL_ITEM);
        return modifier.lines().stream()
                .anyMatch(line -> effects.byName(line.effectName()) instanceof SkillEffect skillEffect && skillEffect.socketedItemScaling() != null);
    }

    public static Modifier resolve(String modifierId, ItemDefinition target) {
        Modifier catalogued = ItemModifiers.get(modifierId);
        if (catalogued != null) {
            return ItemModifiers.rollsOn(modifierId, target) ? catalogued : null;
        }
        for (ItemDefinition definition : ItemDefinitions.ofType(target.type())) {
            PoolEntry entry = definition.isSectionItem() == target.isSectionItem() ? definition.poolEntryFor(modifierId) : null;
            if (entry != null) {
                return entry.modifier();
            }
        }
        return null;
    }
}
