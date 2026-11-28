package exiledsector.items.anchor;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.UseVerdict;
import exiledsector.items.custody.SocketPeers;
import exiledsector.skills.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class WormholeAnchorSocketLimits {

    private static final Logger LOG = Logger.getLogger(WormholeAnchorSocketLimits.class);
    private static final int ANCHORS_PER_VOLUME = 1;

    private WormholeAnchorSocketLimits() {
    }

    public static UseVerdict refusal(WormholeAnchor anchor, String socketNodeId, Map<String, String> socketedItemIds) {
        if (anchor == null) {
            return UseVerdict.ALLOW;
        }
        SocketPeers.Limit reached = reachedLimit(anchor.volume(), anchor.id(), socketNodeId, socketedItemIds, WormholeAnchorSocketLimits::volumeOf);
        return reached == null ? UseVerdict.ALLOW : reached.refusal().get();
    }

    static boolean volumeTaken(String volume, String itemId, String socketNodeId, Map<String, String> socketedItemIds,
                               Function<String, String> volumeLookup) {
        return reachedLimit(volume, itemId, socketNodeId, socketedItemIds, volumeLookup) != null;
    }

    private static SocketPeers.Limit reachedLimit(String volume, String itemId, String socketNodeId, Map<String, String> socketedItemIds,
                                                  Function<String, String> volumeLookup) {
        return SocketPeers.reachedLimit(limitsOf(volume), itemId, socketNodeId, socketedItemIds,
                socketedItemId -> limitsOf(volumeLookup.apply(socketedItemId)));
    }

    private static List<SocketPeers.Limit> limitsOf(String volume) {
        return volume == null ? List.of() : List.of(new SocketPeers.Limit(volume, ANCHORS_PER_VOLUME,
                () -> UseVerdict.refused("socketable.anchor.volumeLimit").with("volume", WormholeAnchor.volumeName(volume))));
    }

    public static List<Item> unsocketExtras(Map<String, ShipSkillData> shipDataById, ItemStore store) {
        List<Item> unsocketedItems = SocketPeers.unsocketPastLimits(shipDataById, store,
                item -> item instanceof WormholeAnchor anchor ? limitsOf(anchor.volume()) : List.of());
        if (!unsocketedItems.isEmpty()) {
            LOG.info("[ExiledSector] Returned " + unsocketedItems.size() + " wormhole anchors to storage that repeated a volume already anchored on the same ship: "
                    + unsocketedItems.stream().map(Item::definitionId).toList());
        }
        return unsocketedItems;
    }

    static String volumeOf(String itemId) {
        Item item = ItemStore.lookup(itemId);
        return item instanceof WormholeAnchor anchor ? anchor.volume() : null;
    }
}
