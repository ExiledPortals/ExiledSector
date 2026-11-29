package exiledsector.items;

import exiledsector.items.crafting.CorruptionOutcome;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ItemTypes {

    private static final Map<ItemType, ItemTypeSupport> SUPPORT_BY_TYPE = Collections.synchronizedMap(new EnumMap<>(ItemType.class));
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
        SUPPORT_BY_TYPE.put(support.type(), support);
    }

    public static void unregister(ItemType type) {
        SUPPORT_BY_TYPE.remove(type);
    }

    public static ItemTypeSupport of(ItemType type) {
        return type == null ? null : SUPPORT_BY_TYPE.get(type);
    }

    public static ItemTypeSupport supportOf(ItemType type) {
        if (type == null) {
            return UNTYPED;
        }
        ItemTypeSupport registered = SUPPORT_BY_TYPE.get(type);
        return registered == null ? UNREGISTERED_BY_TYPE.get(type) : registered;
    }

    public static boolean takesCraftingItem(ItemType type) {
        return supportOf(type).takesCraftingItem();
    }

    public static boolean tiered(ItemType type) {
        return supportOf(type).tiered();
    }

    public static ItemKind listedKind(Item item) {
        return supportOf(item.type()).listedKind(item);
    }

    public static boolean anyHullItem(List<Item> items) {
        return items.stream().anyMatch(item -> {
            ItemKind kind = listedKind(item);
            return kind != null && kind.fitsSection();
        });
    }

    public static boolean stacksInStorage(Item item) {
        return supportOf(item.type()).stacksInStorage();
    }

    public static List<ItemTypeSupport> all() {
        synchronized (SUPPORT_BY_TYPE) {
            return List.copyOf(SUPPORT_BY_TYPE.values());
        }
    }

    static ItemTypeSupport ownerOfItemId(String itemId) {
        for (ItemTypeSupport support : all()) {
            if (support.ownsItemId(itemId)) {
                return support;
            }
        }
        return null;
    }

    static int lowestTier(ItemType type, String definitionId) {
        return supportOf(type).lowestTier(definitionId);
    }

    public static int rolledTier(ItemDefinition definition, int tier) {
        return supportOf(definition.type()).rolledTier(definition.id(), tier);
    }

    public static boolean rollsAtTier(ItemDefinition definition, int tier) {
        return supportOf(definition.type()).rollsAtTier(definition.id(), tier);
    }

    public static boolean inGenericPools(ItemDefinition definition) {
        return supportOf(definition.type()).inGenericPools(definition);
    }

    public static List<ItemData> rollSalvage(Random random, float chance) {
        List<ItemData> rolled = new ArrayList<>();
        for (ItemTypeSupport support : all()) {
            rolled.addAll(support.rollSalvage(random, chance));
        }
        return rolled;
    }

    public static boolean keptFromSalvage(ItemDefinition definition, Random random) {
        float share = supportOf(definition.type()).salvageShare();
        return share >= 1f || random.nextFloat() < share;
    }

    static boolean uniqueRarity(ItemDefinition definition) {
        return supportOf(definition.type()).uniqueRarity(definition);
    }

    public static Item corrupt(CorruptionOutcome outcome, Item item, Random random) {
        return supportOf(item.type()).corrupt(outcome, item, random);
    }

    public static boolean lockedFromCraftingItem(ItemDefinition definition) {
        return supportOf(definition.type()).lockedFromCraftingItem(definition);
    }
}
