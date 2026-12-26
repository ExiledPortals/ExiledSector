package exiledsector.items.drop;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import exiledsector.ExiledSector;
import exiledsector.SectorMarkets;
import exiledsector.items.ItemData;
import exiledsector.items.custody.SavedCargo;
import exiledsector.persistence.OneTimeLoadPass;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

public final class MarketHullItemRemoval {

    static final String DONE_KEY = "exiledSector_marketHullItemsRemoved";
    private static final Logger LOG = Logger.getLogger(MarketHullItemRemoval.class);

    private MarketHullItemRemoval() {
    }

    public static void removeOnce(SectorAPI sector) {
        OneTimeLoadPass.runOnce(sector, DONE_KEY, "Market Hull Item Removal", () -> remove(sector));
    }

    private static void remove(SectorAPI sector) {
        int removedCount = SavedCargo.removeStacks(marketCargoes(sector), MarketHullItemRemoval::isHullItemListing);
        if (removedCount > 0) {
            LOG.info(ExiledSector.LOG_PREFIX + "Removed " + removedCount + " hull items from market stock");
        }
    }

    private static List<CargoAPI> marketCargoes(SectorAPI sector) {
        List<CargoAPI> cargoes = new ArrayList<>();
        SectorMarkets.forEach(sector, market -> {
            for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
                if (!SectorMarkets.isPlayerStorage(submarket)) {
                    cargoes.add(submarket.getCargoNullOk());
                }
            }
        });
        return cargoes;
    }

    static boolean isHullItemListing(CargoStackAPI stack) {
        SpecialItemData special = stack.isSpecialStack() ? stack.getSpecialDataIfSpecial() : null;
        ItemData listing = ItemData.isMarketListing(special) ? ItemData.of(special) : null;
        return listing != null && listing.isSectionItem();
    }
}
