package exiledsector.items.modifier;

import exiledsector.data.WeightedPick;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.HullItemType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class WarpedModifiers {

    private WarpedModifiers() {
    }

    public static ItemData warp(ItemData item, Random random) {
        ItemDefinition definition = item == null ? null : item.definition();
        if (definition == null || !definition.isSectionItem() || definition.unique() || definition.hullItemType() == null) {
            return item;
        }
        Item preview = item.preview();
        if (preview == null || preview.isWarped()) {
            return item;
        }
        List<RolledModifier> present = preview.explicits();
        Set<String> presentEffects = RolledModifier.effectNames(present);
        List<PoolEntry> pool = poolFor(definition).stream()
                .filter(entry -> !entry.modifier().sharesEffectWith(presentEffects))
                .filter(entry -> !ModifierExclusivity.clashesWithRolled(entry.modifier().id(), present))
                .toList();
        PoolEntry picked = WeightedPick.pick(pool, PoolEntry::weight, random);
        return picked == null ? item : GrantedModifiers.addWarped(item, picked.modifier().id(), AffixLayout.dropLimits(definition), random);
    }

    public static List<PoolEntry> poolFor(ItemDefinition definition) {
        Map<String, PoolEntry> warpable = new LinkedHashMap<>();
        for (HullItemType sourceType : HullItemType.sections()) {
            for (PoolEntry entry : CrossTypeModifiers.foreignPool(sourceType, definition)) {
                if (!warpable.containsKey(entry.modifier().id()) && GrantedModifiers.canGrant(definition, entry.modifier().id())) {
                    warpable.put(entry.modifier().id(), entry);
                }
            }
        }
        return List.copyOf(warpable.values());
    }
}
