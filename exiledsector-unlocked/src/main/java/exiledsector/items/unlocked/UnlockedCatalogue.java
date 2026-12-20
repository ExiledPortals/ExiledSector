package exiledsector.items.unlocked;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.loot.DropType;

public interface UnlockedCatalogue {

    ItemType itemType();

    DropType dropType();

    String commonId();

    String rareId();

    ItemDefinition forBase(ItemDefinition definition, String baseId);

    String uniqueBaseId(String definitionId);

    UnlockedItem add(ItemStore store, ItemData itemData, String baseId);
}
