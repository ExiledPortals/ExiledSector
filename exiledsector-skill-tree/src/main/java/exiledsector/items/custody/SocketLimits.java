package exiledsector.items.custody;

import exiledsector.ExiledSector;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.UseVerdict;
import exiledsector.skills.shiptree.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class SocketLimits {

    private static final Logger LOG = Logger.getLogger(SocketLimits.class);

    private SocketLimits() {
    }

    public static UseVerdict refusal(Item item, String socketNodeId, Map<String, String> socketedItemIds) {
        SocketPeers.Limit reached = reachedLimit(item, socketNodeId, socketedItemIds, ItemStore::lookup);
        return reached == null ? UseVerdict.ALLOW : reached.refusal().get();
    }

    public static boolean limitReached(Item item, String socketNodeId, Map<String, String> socketedItemIds) {
        return reachedLimit(item, socketNodeId, socketedItemIds, ItemStore::lookup) != null;
    }

    static SocketPeers.Limit reachedLimit(Item item, String socketNodeId, Map<String, String> socketedItemIds, Function<String, Item> itemLookup) {
        if (item == null) {
            return null;
        }
        return SocketPeers.reachedLimit(limitsOf(item), item.id(), socketNodeId, socketedItemIds,
                socketedItemId -> limitsOf(itemLookup.apply(socketedItemId)));
    }

    public static List<Item> unsocketExtras(Map<String, ShipSkillData> shipDataById, ItemStore store) {
        List<Item> unsocketedItems = SocketPeers.unsocketPastLimits(shipDataById, store, SocketLimits::limitsOf);
        if (!unsocketedItems.isEmpty()) {
            LOG.info(ExiledSector.LOG_PREFIX + "Returned " + unsocketedItems.size() + " socketed items to storage that went past a per-ship limit: "
                    + unsocketedItems.stream().map(Item::definitionId).toList());
        }
        return unsocketedItems;
    }

    private static List<SocketPeers.Limit> limitsOf(Item item) {
        return item instanceof NodeSocketable socketable ? socketable.socketLimits() : List.of();
    }
}
