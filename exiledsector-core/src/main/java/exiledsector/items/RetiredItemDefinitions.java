package exiledsector.items;

import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.ShipSkillData;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class RetiredItemDefinitions {

    static final String DATA_FILE = "retired_item_definitions.csv";
    private static final Logger LOG = Logger.getLogger(RetiredItemDefinitions.class);
    private static final CsvTable<Set<String>> IDS = new CsvTable<>(ExiledSector.configPath(DATA_FILE), "id", LOG, Set.of(),
            (csv, rows) -> parseIds(rows));

    private RetiredItemDefinitions() {
    }

    public static String dataPath() {
        return IDS.path();
    }

    public static void load() {
        IDS.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        IDS.register(rows);
    }

    public static void clear() {
        IDS.clear();
    }

    public static Set<String> ids() {
        return IDS.get();
    }

    static boolean holds(SpecialItemData special, Set<String> retiredDefinitionIds) {
        ItemData itemData = ItemData.of(special);
        if (itemData == null) {
            itemData = ItemData.ofStarChart(special);
        }
        return itemData != null && retiredDefinitionIds.contains(itemData.definitionId());
    }

    public static int removeFrom(Set<String> retiredDefinitionIds, List<ItemStore> stores, Collection<ShipSkillData> shipRecords) {
        int removedCount = 0;
        for (ItemStore store : stores) {
            Set<String> retiredItemIds = retiredItemIds(store, retiredDefinitionIds);
            if (retiredItemIds.isEmpty()) {
                continue;
            }
            for (ShipSkillData shipData : shipRecords) {
                emptySlotsHolding(shipData.getSocketedItems(), retiredItemIds, shipData::unsocketItem);
                emptySlotsHolding(shipData.getSectionItems(), retiredItemIds, shipData::removeFromSection);
            }
            for (String itemId : retiredItemIds) {
                removedCount += store.remove(store.find(itemId)) ? 1 : 0;
            }
        }
        return removedCount;
    }

    private static Set<String> retiredItemIds(ItemStore store, Set<String> retiredDefinitionIds) {
        Set<String> retiredItemIds = new HashSet<>();
        for (Item item : store.owned()) {
            if (retiredDefinitionIds.contains(item.definitionId())) {
                retiredItemIds.add(item.id());
            }
        }
        return retiredItemIds;
    }

    private static void emptySlotsHolding(Map<String, String> itemIdsBySlot, Set<String> itemIds, Consumer<String> emptySlot) {
        Map.copyOf(itemIdsBySlot).forEach((slotId, itemId) -> {
            if (itemIds.contains(itemId)) {
                emptySlot.accept(slotId);
            }
        });
    }

    private static Set<String> parseIds(JSONArray rows) throws JSONException {
        Set<String> loaded = new HashSet<>();
        CsvRows.forEachIdRow(rows, "id", (id, row) -> loaded.add(id));
        return Set.copyOf(loaded);
    }
}
