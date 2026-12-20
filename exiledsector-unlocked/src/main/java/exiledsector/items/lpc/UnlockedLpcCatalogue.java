package exiledsector.items.lpc;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.loot.DropType;

public final class UnlockedLpcCatalogue implements UnlockedCatalogue {

    public static final UnlockedLpcCatalogue INSTANCE = new UnlockedLpcCatalogue();

    private UnlockedLpcCatalogue() {
    }

    @Override
    public ItemType itemType() {
        return ItemType.LPC;
    }

    @Override
    public DropType dropType() {
        return DropType.UNLOCKED_LPC;
    }

    @Override
    public String commonId() {
        return UnlockedLpcDefinitions.COMMON_ID;
    }

    @Override
    public String rareId() {
        return UnlockedLpcDefinitions.RARE_ID;
    }

    @Override
    public ItemDefinition forBase(ItemDefinition definition, String baseId) {
        return LpcModifierPool.forBaseWing(definition, baseId);
    }

    @Override
    public String uniqueBaseId(String definitionId) {
        return UnlockedLpcDefinitions.uniqueBaseWingId(definitionId);
    }

    @Override
    public UnlockedItem add(ItemStore store, ItemData itemData, String baseId) {
        return UnlockedLpcs.add(store, itemData, baseId);
    }
}
