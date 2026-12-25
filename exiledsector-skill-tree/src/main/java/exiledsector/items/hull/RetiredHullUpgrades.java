package exiledsector.items.hull;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.thoughtworks.xstream.XStream;
import exiledsector.ExiledSector;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.persistence.OneTimeLoadPass;
import exiledsector.skills.shiptree.ShipSkillData;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class RetiredHullUpgrades {

    static final String DONE_KEY = "exiledSector_hullUpgradesRetired";
    static final String HULL_PATTERNS_KEY = "exiledSector_hullPatterns";
    static final int FEEDSTOCK_PER_PATTERN_SOCKET = 500;
    private static final Logger LOG = Logger.getLogger(RetiredHullUpgrades.class);

    private RetiredHullUpgrades() {
    }

    public static void configureXStream(XStream xstream) {
        xstream.alias(RetiredHullPattern.SAVED_CLASS_NAME, RetiredHullPattern.class);
    }

    public static void retireOnce(SectorAPI sector, Map<String, ShipSkillData> shipDataById) {
        OneTimeLoadPass.runOnce(sector, DONE_KEY, "Retired Hull Upgrades", () -> retire(sector, shipDataById));
    }

    private static void retire(SectorAPI sector, Map<String, ShipSkillData> shipDataById) {
        List<String> storedItemIds = clearSections(shipDataById);
        ItemStore store = ItemStore.get();
        boolean heldRefitSchematics = store.holdsRetiredRefitSchematics();
        store.clearRetiredRefitSchematics();
        int refundedFeedstock = feedstockRefund(sector.getPersistentData().remove(HULL_PATTERNS_KEY));
        if (refundedFeedstock > 0 && sector.getPlayerFleet() != null) {
            CraftingMaterials.forPlayer(sector.getPlayerFleet().getCargo()).add(ItemDisassembly.FEEDSTOCK_ITEM_ID, refundedFeedstock);
        }
        if (!storedItemIds.isEmpty() || heldRefitSchematics || refundedFeedstock > 0) {
            LOG.info(ExiledSector.LOG_PREFIX + "Retired Hull Upgrades: returned " + storedItemIds.size() + " hull items from sections to storage, cleared "
                    + (heldRefitSchematics ? "" : "no ") + "Refit Schematics and refunded " + refundedFeedstock + " Nanite Feedstock for hull patterns");
        }
    }

    static List<String> clearSections(Map<String, ShipSkillData> shipDataById) {
        List<String> storedItemIds = new ArrayList<>();
        for (ShipSkillData shipData : shipDataById.values()) {
            if (shipData.holdsRetiredHullUpgrades()) {
                storedItemIds.addAll(shipData.clearRetiredHullUpgrades());
            }
        }
        return storedItemIds;
    }

    static int feedstockRefund(Object savedPatterns) {
        if (!(savedPatterns instanceof Map<?, ?> patternsByHullType)) {
            return 0;
        }
        int paidSockets = 0;
        for (Object pattern : patternsByHullType.values()) {
            if (pattern instanceof RetiredHullPattern retiredPattern) {
                paidSockets += retiredPattern.paidSockets();
            }
        }
        return paidSockets * FEEDSTOCK_PER_PATTERN_SOCKET;
    }
}
