package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemRarity;

import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public class UnlockedItemSupport extends BasicItemTypeSupport {

    public static final AffixLayout.Limits COMMON_LIMITS = new AffixLayout.Limits(2, 2, 1, List.of(0.5f));
    public static final AffixLayout.Limits RARE_LIMITS = new AffixLayout.Limits(4, 4, 2, List.of(0f, 0f, 0.5f));

    public record Shape(UnlockedCatalogue catalogue, Class<? extends UnlockedItem> itemClass, String saveAlias, Creator creator,
                        UnaryOperator<Item> converter, BooleanSupplier specsAvailable, String keyPrefix) {
    }

    private final Shape shape;

    public UnlockedItemSupport(Shape shape) {
        super(shape.catalogue().itemType(), shape.itemClass(), shape.saveAlias(), shape.creator(), shape.converter());
        this.shape = shape;
    }

    @Override
    public boolean available(SectorAPI sector) {
        return UnlockedItemsSettings.enabled() && shape.specsAvailable().getAsBoolean();
    }

    @Override
    public boolean inGenericPools(ItemDefinition definition) {
        return false;
    }

    @Override
    public boolean takesForgePrograms() {
        return true;
    }

    @Override
    public boolean takesInfusedCrafting(ItemDefinition definition) {
        return true;
    }

    @Override
    public ItemRarity fixedRarity(ItemDefinition definition) {
        return definition != null && shape.catalogue().rareId().equals(definition.id()) ? ItemRarity.RARE : ItemRarity.COMMON;
    }

    @Override
    public AffixLayout.Limits affixLimits(ItemDefinition definition) {
        return fixedRarity(definition) == ItemRarity.RARE ? RARE_LIMITS : COMMON_LIMITS;
    }

    @Override
    public String installedLineKey() {
        return shape.keyPrefix() + ".storage.mounted";
    }

    @Override
    public String storageChipKey() {
        return shape.keyPrefix() + ".storage.chip";
    }

    @Override
    public CorruptionOdds corruptionOdds(Item item) {
        return CorruptionOdds.shared(CorruptionOutcome.UNLOCKED_ITEM_OUTCOMES);
    }

    @Override
    public Item becomeRare(ItemStore store, Item item, Random random) {
        return shape.itemClass().isInstance(item) ? UnlockedItemReforging.becomeRare(store, (UnlockedItem) item, random) : null;
    }

    @Override
    public Item becomeUnique(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques) {
        return shape.itemClass().isInstance(item) ? UnlockedItemReforging.becomeUnique(store, (UnlockedItem) item, random, allowedUniques) : null;
    }

    @Override
    public boolean metamorphsInto(Item item, ItemDefinition unique) {
        return shape.itemClass().isInstance(item) && UnlockedItemReforging.sharesBase((UnlockedItem) item, unique);
    }
}
