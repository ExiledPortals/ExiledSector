package exiledsector.items.unlocked;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.persistence.SaveData;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class UnlockedUniqueDrops {

    static final String DROPPED_KEY = "exiledSector_droppedUnlockedUniques";

    private UnlockedUniqueDrops() {
    }

    public static boolean dropped(ItemDefinition unique) {
        Set<String> droppedIds = SaveData.findOrNull(DROPPED_KEY, Set.class);
        return droppedIds != null && droppedIds.contains(unique.id());
    }

    public static void record(List<ItemData> drops) {
        for (ItemData drop : drops) {
            ItemDefinition definition = drop.definition();
            if (definition != null && definition.unique()) {
                SaveData.<Set<String>>getOrCreate(DROPPED_KEY, LinkedHashSet::new).add(definition.id());
            }
        }
    }
}
