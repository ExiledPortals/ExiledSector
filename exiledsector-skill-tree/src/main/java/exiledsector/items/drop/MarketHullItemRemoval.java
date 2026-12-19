package exiledsector.items.drop;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import exiledsector.SectorMarkets;
import exiledsector.items.ItemData;
import exiledsector.items.custody.SavedCargo;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class MarketHullItemRemoval {

    static final String DONE_KEY = "exiledSector_marketHullItemsRemoved";
    private static final Logger LOG = Logger.getLogger(MarketHullItemRemoval.class);

    private MarketHullItemRemoval() {
    }

    public static void removeOnce(SectorAPI sector) {
        Map<String, Object> persistentData = sector == null ? null : sector.getPersistentData();
        if (persistentData == null || Boolean.TRUE.equals(persistentData.get(DONE_KEY))) {
            return;
        }
        int removedCount = SavedCargo.removeStacks(marketCargoes(sector), MarketHullItemRemoval::isHullItemListing);
        persistentData.put(DONE_KEY, Boolean.TRUE);
        if (removedCount > 0) {
            LOG.info("[ExiledSector] Removed " + removedCount + " hull items from market stock");
        }
    }

    private static List<CargoAPI> marketCargoes(SectorAPI sector) {
        List<CargoAPI> cargoes = new ArrayList<>();
        SectorMarkets.forEach(sector, market -> {
            for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
                cargoes.add(submarket.getCargoNullOk());
            }
        });
        return cargoes;
    }

    static boolean isHullItemListing(CargoStackAPI stack) {
        SpecialItemData special = stack.isSpecialStack() ? stack.getSpecialDataIfSpecial() : null;
        ItemData listing = ItemData.isMarketListing(special) ? ItemData.of(special) : null;
        return listing != null && listing.isHullItem();
    }
}
