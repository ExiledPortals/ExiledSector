package exiledsector.items.custody;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.UseVerdict;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.UnsocketedItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class SocketPeers {

    public record Limit(Object key, int limit, Supplier<UseVerdict> refusal) {
    }

    private SocketPeers() {
    }

    public static Limit reachedLimit(List<Limit> limits, String itemId, String socketNodeId, Map<String, String> socketedItemIds,
                                     Function<String, List<Limit>> limitsOfSocketedItem) {
        if (socketedItemIds == null) {
            return null;
        }
        for (Limit limit : limits) {
            if (count(socketedItemIds, socketNodeId, itemId, socketedItemId -> sharesKey(limitsOfSocketedItem.apply(socketedItemId), limit))
                    >= limit.limit()) {
                return limit;
            }
        }
        return null;
    }

    private static boolean sharesKey(List<Limit> limits, Limit wanted) {
        return limits.stream().anyMatch(limit -> limit.key().equals(wanted.key()));
    }

    public static int count(Map<String, String> socketedItemIds, String socketNodeId, String itemId, Predicate<String> matches) {
        if (socketedItemIds == null) {
            return 0;
        }
        int matching = 0;
        for (Map.Entry<String, String> socketedEntry : socketedItemIds.entrySet()) {
            String socketedItemId = socketedEntry.getValue();
            if (!socketedEntry.getKey().equals(socketNodeId) && socketedItemId != null && !socketedItemId.equals(itemId)
                    && matches.test(socketedItemId)) {
                matching++;
            }
        }
        return matching;
    }

    public static List<Item> unsocketPastLimits(Map<String, ShipSkillData> shipDataById, ItemStore store, Function<Item, List<Limit>> limitsOf) {
        List<Item> unsocketedItems = new ArrayList<>();
        for (ShipSkillData shipData : shipDataById.values()) {
            Map<Object, Integer> keptCountByKey = new HashMap<>();
            List<String> extraSocketIds = new ArrayList<>();
            for (Map.Entry<String, String> socketedEntry : new TreeMap<>(shipData.getSocketedItems()).entrySet()) {
                Item item = store.find(socketedEntry.getValue());
                List<Limit> limits = item == null ? List.of() : limitsOf.apply(item);
                if (limits.stream().anyMatch(limit -> keptCountByKey.getOrDefault(limit.key(), 0) >= limit.limit())) {
                    extraSocketIds.add(socketedEntry.getKey());
                    continue;
                }
                limits.forEach(limit -> keptCountByKey.merge(limit.key(), 1, Integer::sum));
            }
            if (!extraSocketIds.isEmpty()) {
                UnsocketedItems unsocketed = ShipTrees.unsocket(shipData, extraSocketIds);
                unsocketed.refundToPlayer();
                unsocketed.itemIds().stream().map(store::find).filter(Objects::nonNull).forEach(unsocketedItems::add);
            }
        }
        return unsocketedItems;
    }
}
