package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;

import java.util.List;
import java.util.Random;
import java.util.function.UnaryOperator;

public final class UnlockedItemSupport extends BasicItemTypeSupport {

    public static final List<CorruptionOutcome> CORRUPTION_OUTCOMES = List.of(CorruptionOutcome.NOTHING, CorruptionOutcome.IMPLICIT_ADDED,
            CorruptionOutcome.VALUES_RANDOMISED, CorruptionOutcome.MODIFIERS_RANDOMISED, CorruptionOutcome.BECAME_RARE);
    public static final List<CorruptionOutcome> TWICE_CORRUPTION_OUTCOMES = List.of(CorruptionOutcome.DESTROYED, CorruptionOutcome.TWO_IMPLICITS,
            CorruptionOutcome.VALUES_RANDOMISED, CorruptionOutcome.BECAME_RARE);

    public record Shape(ItemType itemType, PrivateFitting<?> fitting, String saveAlias, Creator creator, UnaryOperator<Item> converter,
                        String installedLineKey, String storageChipKey) {
    }

    private final Shape shape;

    public UnlockedItemSupport(Shape shape) {
        super(shape.itemType(), shape.fitting().itemClass(), shape.saveAlias(), shape.creator(), shape.converter());
        this.shape = shape;
    }

    @Override
    public boolean available(SectorAPI sector) {
        return UnlockedItemsSettings.enabled() && shape.fitting().specs().available();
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
    public boolean shapedByChartRuns() {
        return false;
    }

    @Override
    public boolean takesInfusedCrafting(ItemDefinition definition) {
        return true;
    }

    @Override
    public String installedLineKey() {
        return shape.installedLineKey();
    }

    @Override
    public String storageChipKey() {
        return shape.storageChipKey();
    }

    @Override
    public CorruptionOdds corruptionOdds(Item item) {
        return CorruptionOdds.shared(CORRUPTION_OUTCOMES);
    }

    @Override
    public CorruptionOdds twiceCorruptionOdds(Item item) {
        return CorruptionOdds.shared(TWICE_CORRUPTION_OUTCOMES);
    }

    @Override
    public Item becomeRare(ItemStore store, Item item, Random random) {
        return shape.fitting().itemClass().isInstance(item) ? UnlockedItemReforging.becomeRare(store, (UnlockedItem) item, random) : null;
    }

    @Override
    public boolean metamorphsInto(Item item, ItemDefinition unique) {
        return false;
    }
}
