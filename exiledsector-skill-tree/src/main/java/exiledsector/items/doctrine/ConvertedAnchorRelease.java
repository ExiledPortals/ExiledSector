package exiledsector.items.doctrine;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.UnsocketedItems;
import exiledsector.persistence.OneTimeLoadPass;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

public final class ConvertedAnchorRelease {

    static final String DONE_KEY = "exiledSector_infestedAnchorReleaseDone";
    private static final Logger LOG = Logger.getLogger(ConvertedAnchorRelease.class);

    private ConvertedAnchorRelease() {
    }

    public static void releaseOnce(SectorAPI sector, Map<String, ShipSkillData> shipDataById) {
        if (DoctrineArchives.all().stream().anyMatch(DoctrineArchiveDefinition::infested)) {
            OneTimeLoadPass.runOnce(sector, DONE_KEY, "Converted Anchor Release", () -> releaseAll(shipDataById));
        }
    }

    private static void releaseAll(Map<String, ShipSkillData> shipDataById) {
        List<String> releasedItemIds = release(shipDataById, ItemStore::lookup);
        if (!releasedItemIds.isEmpty()) {
            LOG.info(ExiledSector.LOG_PREFIX + "Returned " + releasedItemIds.size()
                    + " Threat and Shrouded Wormhole Anchors to storage as Fabricator Seeds and Shroud Grafts: " + releasedItemIds);
        }
    }

    static List<String> release(Map<String, ShipSkillData> shipDataById, Function<String, Item> itemLookup) {
        List<String> releasedItemIds = new ArrayList<>();
        for (ShipSkillData shipData : shipDataById.values()) {
            List<String> infestedSocketIds = new ArrayList<>();
            new TreeMap<>(shipData.getSocketedItems()).forEach((socketId, itemId) -> {
                Item item = itemLookup.apply(itemId);
                if (item != null && DoctrineArchives.infested(item.definitionId())) {
                    infestedSocketIds.add(socketId);
                }
            });
            if (!infestedSocketIds.isEmpty()) {
                UnsocketedItems unsocketed = ShipTrees.unsocket(shipData, infestedSocketIds);
                unsocketed.refundToPlayer();
                releasedItemIds.addAll(unsocketed.itemIds());
            }
        }
        return releasedItemIds;
    }
}
