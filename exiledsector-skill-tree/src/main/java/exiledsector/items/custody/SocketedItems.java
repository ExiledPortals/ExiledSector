package exiledsector.items.custody;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.skills.shiptree.ShipSkillData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class SocketedItems {

    public record Socketed(String socketNodeId, String itemId) {

        public Item item() {
            return ItemStore.lookup(itemId);
        }
    }

    private SocketedItems() {
    }

    public static List<Socketed> inAllocatedSockets(ShipSkillData data) {
        List<Socketed> socketed = new ArrayList<>();
        for (Map.Entry<String, String> entry : new TreeMap<>(data.getSocketedItems()).entrySet()) {
            if (data.isAllocated(entry.getKey())) {
                socketed.add(new Socketed(entry.getKey(), entry.getValue()));
            }
        }
        return socketed;
    }
}
