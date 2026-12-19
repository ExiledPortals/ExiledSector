package exiledsector.items;

import exiledsector.items.custody.SocketPeers;
import exiledsector.skills.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class HullItemSocketLimits {

    private static final Logger LOG = Logger.getLogger(HullItemSocketLimits.class);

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
            LOG.info("[ExiledSector] Returned " + unsocketedItems.size() + " hull items to storage that went past a per-ship limit: "
                    + unsocketedItems.stream().map(Item::definitionId).toList());
        }
        return unsocketedItems;
    }

    static List<SocketPeers.Limit> limitsOf(Item item) {
        if (!(item instanceof HullItem hullItem)) {
            return List.of();
        }
        List<SocketPeers.Limit> limits = new ArrayList<>(3);
        HullItemType type = hullItem.socketLimitType();
        if (type != null && type.limitsSocketsPerShip()) {
            limits.add(typeLimit(type));
        }
        limits.addAll(hullItem.ownSocketLimits());
        ItemDefinition definition = hullItem.definition();
        if (definition != null && definition.limitsSocketsPerShip()) {
            limits.add(new SocketPeers.Limit(definition.id(), definition.socketLimit(),
                    () -> UseVerdict.refused("socketable.socket.definitionLimit").with("limit", String.valueOf(definition.socketLimit()))));
        }
        return limits;
    }

    private static SocketPeers.Limit typeLimit(HullItemType type) {
        if (type.isSection()) {
            return new SocketPeers.Limit(type, type.socketLimitPerShip(),
                    () -> UseVerdict.refused("socketable.socket.sectionLimit").with("section", type.displayName()));
        }
        return new SocketPeers.Limit(type, type.socketLimitPerShip(), () -> UseVerdict.refused("socketable.socket.typeLimit").with("noun", type.noun()));
    }
}
