package exiledsector.items.hull;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.UseVerdict;
import exiledsector.items.custody.SocketPeers;
import exiledsector.skills.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class HullItemSocketLimits {

    private static final Logger LOG = Logger.getLogger(HullItemSocketLimits.class);
    static final int HULL_ITEMS_PER_SECTION = 1;

    private HullItemSocketLimits() {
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
        List<Item> unsocketedItems = SocketPeers.unsocketPastLimits(shipDataById, store, HullItemSocketLimits::limitsOf);
        if (!unsocketedItems.isEmpty()) {
            LOG.info("[ExiledSector] Returned " + unsocketedItems.size() + " hull items to storage that repeated a section already filled on the same ship: "
                    + unsocketedItems.stream().map(Item::definitionId).toList());
        }
        return unsocketedItems;
    }

    private static List<SocketPeers.Limit> limitsOf(Item item) {
        ShipSection section = item instanceof HullItem hullItem ? hullItem.section() : null;
        return section == null ? List.of() : List.of(new SocketPeers.Limit(section, HULL_ITEMS_PER_SECTION,
                () -> UseVerdict.refused("socketable.socket.sectionLimit").with("section", section.displayName())));
    }
}
