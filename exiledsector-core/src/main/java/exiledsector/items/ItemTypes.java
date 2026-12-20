package exiledsector.items;

import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class ItemTypes {

    private static final Map<ItemType, ItemTypeSupport> SUPPORT_BY_TYPE = Collections.synchronizedMap(new EnumMap<>(ItemType.class));
    private static final Map<HullItemType, ItemTypeSupport> SUPPORT_BY_HULL_ITEM_TYPE = Collections.synchronizedMap(new EnumMap<>(HullItemType.class));
    private static final ItemTypeSupport UNTYPED = new UnregisteredItemType(null);
    private static final Map<ItemType, ItemTypeSupport> UNREGISTERED_BY_TYPE = unregisteredByType();

    private ItemTypes() {
    }

    private static Map<ItemType, ItemTypeSupport> unregisteredByType() {
        Map<ItemType, ItemTypeSupport> unregistered = new EnumMap<>(ItemType.class);
        for (ItemType type : ItemType.values()) {
            unregistered.put(type, new UnregisteredItemType(type));
        }
        return Collections.unmodifiableMap(unregistered);
    }

    public static void register(ItemTypeSupport support) {
        if (support.hullItemTypes().isEmpty()) {
            SUPPORT_BY_TYPE.put(support.type(), support);
            return;
        }
        support.hullItemTypes().forEach(hullItemType -> SUPPORT_BY_HULL_ITEM_TYPE.put(hullItemType, support));
    }

    public static ItemTypeSupport supportOf(ItemType type) {
        if (type == ItemType.HULL_ITEM) {
            throw new IllegalArgumentException("each hull item type has its own support; look it up by hull item type or definition");
        }
        if (type == null) {
            return UNTYPED;
        }
        ItemTypeSupport registered = SUPPORT_BY_TYPE.get(type);
        return registered == null ? UNREGISTERED_BY_TYPE.get(type) : registered;
    }

    public static ItemTypeSupport supportOf(HullItemType hullItemType) {
        if (hullItemType == null) {
            return UNTYPED;
        }
        ItemTypeSupport registered = SUPPORT_BY_HULL_ITEM_TYPE.get(hullItemType);
        return registered == null ? UNREGISTERED_BY_TYPE.get(ItemType.HULL_ITEM) : registered;
    }

    public static ItemTypeSupport supportOf(ItemDefinition definition) {
        if (definition == null) {
            return UNTYPED;
        }
        if (definition.hullItemType() != null) {
            return supportOf(definition.hullItemType());
        }
        return definition.type() == ItemType.HULL_ITEM ? UNREGISTERED_BY_TYPE.get(ItemType.HULL_ITEM) : supportOf(definition.type());
    }

    public static ItemTypeSupport supportOf(Item item) {
        return item == null ? UNTYPED : supportOf(item.definition());
    }

    public static boolean takesCraftingItem(ItemDefinition definition) {
        return supportOf(definition).takesCraftingItem();
    }

    public static boolean takesInfusedCrafting(ItemDefinition definition) {
        return supportOf(definition).takesInfusedCrafting(definition);
    }

    public static boolean acceptsCraftingItem(ItemDefinition definition, CraftingMaterialFamily craftingItem) {
        ItemTypeSupport support = supportOf(definition);
        return support.takesCraftingItem() && CraftingMaterialFamilies.appliesTo(craftingItem, definition.type())
                && support.acceptsCraftingItem(craftingItem);
    }

    public static boolean tiered(ItemDefinition definition) {
        return supportOf(definition).tiered();
    }

    public static boolean anySectionItem(List<Item> items) {
        return items.stream().anyMatch(item -> {
            HullItemType hullItemType = item.hullItemType();
            return hullItemType != null && hullItemType.isSection();
        });
    }

    public static boolean stacksInStorage(Item item) {
        return supportOf(item).stacksInStorage();
    }

    public static List<ItemTypeSupport> all() {
        Set<ItemTypeSupport> supports = new LinkedHashSet<>();
        synchronized (SUPPORT_BY_HULL_ITEM_TYPE) {
            supports.addAll(SUPPORT_BY_HULL_ITEM_TYPE.values());
        }
        synchronized (SUPPORT_BY_TYPE) {
            supports.addAll(SUPPORT_BY_TYPE.values());
        }
        return List.copyOf(supports);
    }

    static ItemTypeSupport ownerOfItemId(String itemId) {
        ItemTypeSupport hullItemOwner = ownerIn(SUPPORT_BY_HULL_ITEM_TYPE, itemId);
        return hullItemOwner != null ? hullItemOwner : ownerIn(SUPPORT_BY_TYPE, itemId);
    }

    private static ItemTypeSupport ownerIn(Map<?, ItemTypeSupport> supports, String itemId) {
        synchronized (supports) {
            for (ItemTypeSupport support : supports.values()) {
                if (support.ownsItemId(itemId)) {
                    return support;
                }
            }
        }
        return null;
    }

    static int lowestTier(ItemType type, String definitionId) {
        return supportOf(type).lowestTier(definitionId);
    }

    public static int rolledTier(ItemDefinition definition, int tier) {
        return supportOf(definition).rolledTier(definition.id(), tier);
    }

    public static boolean rollsAtTier(ItemDefinition definition, int tier) {
        return supportOf(definition).rollsAtTier(definition.id(), tier);
    }

    public static boolean inGenericPools(ItemDefinition definition) {
        return supportOf(definition).inGenericPools(definition);
    }

    public static List<ItemData> rollSalvage(Random random, float chance) {
        List<ItemData> rolled = new ArrayList<>();
        for (ItemTypeSupport support : all()) {
            rolled.addAll(support.rollSalvage(random, chance));
        }
        return rolled;
    }

    public static boolean keptFromSalvage(ItemDefinition definition, Random random) {
        float share = supportOf(definition).salvageShare();
        return share >= 1f || random.nextFloat() < share;
    }

    static boolean uniqueRarity(ItemDefinition definition) {
        return supportOf(definition).uniqueRarity(definition);
    }

    public static Item corrupt(CorruptionOutcome outcome, Item item, Random random) {
        return supportOf(item).corrupt(outcome, item, random);
    }

    public static boolean lockedFromCraftingItem(ItemDefinition definition) {
        return supportOf(definition).lockedFromCraftingItem(definition);
    }
}
