package exiledsector.items;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemCorruption;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledModifier;
import org.json.JSONObject;

import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

public interface ItemTypeSupport {

    ItemType type();

    default List<HullItemType> hullItemTypes() {
        return List.of();
    }

    Class<? extends Item> itemClass();

    String saveAlias();

    Item create(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers);

    Item convert(Item source);

    default String definitionsPath() {
        return null;
    }

    default ItemDefinition parseDefinition(JSONObject row) {
        throw new IllegalArgumentException(type().id() + " definitions are not read from rows");
    }

    default boolean available(SectorAPI sector) {
        return true;
    }

    default int uniqueMinPlayerLevel() {
        return 0;
    }

    default boolean ownsItemId(String itemId) {
        return false;
    }

    default Item resolveItem(String itemId) {
        return null;
    }

    default Integer cargoPrice(Item item, boolean forSale) {
        return null;
    }

    default boolean inGenericPools(ItemDefinition definition) {
        return true;
    }

    default List<ItemData> rollSalvage(Random random, float chance) {
        return List.of();
    }

    default float salvageShare() {
        return 1f;
    }

    default boolean uniqueRarity(ItemDefinition definition) {
        return false;
    }

    default boolean lockedFromCraftingItem(ItemDefinition definition) {
        return false;
    }

    default boolean takesCraftingItem() {
        return true;
    }

    default boolean takesInfusedCrafting(ItemDefinition definition) {
        return definition.isSectionItem();
    }

    default boolean takesForgePrograms() {
        return false;
    }

    default boolean acceptsCraftingItem(CraftingMaterialFamily craftingItem) {
        return true;
    }

    default CorruptionOdds corruptionOdds(Item item) {
        return CorruptionOdds.shared(CorruptionOutcome.NANOSWARM_OUTCOMES);
    }

    default CorruptionOdds twiceCorruptionOdds(Item item) {
        return CorruptionOdds.shared(CorruptionOutcome.TWICE_CORRUPTION_OUTCOMES);
    }

    default boolean tiered() {
        return false;
    }

    default AffixLayout.Limits affixLimits(ItemDefinition definition) {
        return AffixLayout.DEFAULT_LIMITS;
    }

    default AffixLayout.Limits dropLimits(ItemDefinition definition) {
        return affixLimits(definition);
    }

    default ItemRarity fixedRarity(ItemDefinition definition) {
        return null;
    }

    default String installedLineKey() {
        return "ui.socketStorage.cell.installed";
    }

    default boolean stacksInStorage() {
        return false;
    }

    default int lowestTier(String definitionId) {
        return ItemTraits.LOWEST_TIER;
    }

    default int rolledTier(String definitionId, int tier) {
        return tier;
    }

    default boolean rollsAtTier(String definitionId, int tier) {
        return true;
    }

    default ItemTraits traitsAtTier(ItemDefinition definition, long seed, int tier) {
        return null;
    }

    default Item corrupt(CorruptionOutcome outcome, Item item, Random random) {
        return null;
    }

    default Item becomeRare(ItemStore store, Item item, Random random) {
        return ItemCorruption.reforgeAsRareBase(store, item, random);
    }

    default Item becomeUnique(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques) {
        return ItemCorruption.reforgeAsUnique(store, item, random, allowedUniques);
    }

    default boolean metamorphsInto(Item item, ItemDefinition unique) {
        return true;
    }

    default String storageChipKey() {
        return null;
    }
}
