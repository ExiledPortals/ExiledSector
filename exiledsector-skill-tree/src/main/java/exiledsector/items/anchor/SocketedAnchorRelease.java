package exiledsector.items.anchor;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.TreeReach;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.persistence.OneTimeLoadPass;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

public final class SocketedAnchorRelease {

    static final String DONE_KEY = "exiledSector_socketedAnchorReleaseDone";
    private static final Logger LOG = Logger.getLogger(SocketedAnchorRelease.class);

    private SocketedAnchorRelease() {
    }

    public static void releaseOnce(SectorAPI sector, Map<String, ShipSkillData> shipDataById) {
        OneTimeLoadPass.runOnce(sector, DONE_KEY, "Socketed Anchor Release", () -> releaseAll(shipDataById));
    }

    private static void releaseAll(Map<String, ShipSkillData> shipDataById) {
        List<String> releasedItemIds = release(shipDataById, ItemStore::lookup, SkillTree.topology());
        if (!releasedItemIds.isEmpty()) {
            LOG.info(ExiledSector.LOG_PREFIX + "Returned " + releasedItemIds.size() + " wormhole anchors installed outside Stable Locations to storage: " + releasedItemIds);
        }
    }

    static List<String> release(Map<String, ShipSkillData> shipDataById, Function<String, Item> itemLookup, SkillTreeTopology topology) {
        List<String> releasedItemIds = new ArrayList<>();
        for (ShipSkillData shipData : shipDataById.values()) {
            List<String> misplacedSocketIds = misplacedAnchorSocketIds(shipData, itemLookup);
            if (misplacedSocketIds.isEmpty()) {
                continue;
            }
            String rootId = StartingRoots.resolveId(shipData);
            Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(shipData, topology, rootId);
            for (String socketId : misplacedSocketIds) {
                String anchorId = shipData.unsocketItem(socketId);
                NodeGrantStatus.forget(anchorId);
                releasedItemIds.add(anchorId);
            }
            ShipTrees.releaseNewlyStranded(shipData, topology, rootId, reachableBefore).refundToPlayer();
        }
        return releasedItemIds;
    }

    public static boolean returnsAsMisfit(Item socketedItem) {
        return socketedItem.hullItemType() != null;
    }

    private static List<String> misplacedAnchorSocketIds(ShipSkillData shipData, Function<String, Item> itemLookup) {
        List<String> misplacedSocketIds = new ArrayList<>();
        new TreeMap<>(shipData.getSocketedItems()).forEach((socketId, itemId) -> {
            SkillNode socket = SkillTree.get(socketId);
            if (itemLookup.apply(itemId) instanceof WormholeAnchor anchor && socket != null && !anchor.heldBy(socket.getType().getTier())) {
                misplacedSocketIds.add(socketId);
            }
        });
        return misplacedSocketIds;
    }
}
