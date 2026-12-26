package exiledsector;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;

public final class SectorMarkets {

    private SectorMarkets() {
    }

    public static void forEach(SectorAPI sector, Consumer<MarketAPI> visitor) {
        if (sector == null) {
            return;
        }
        Set<MarketAPI> visitedMarkets = Collections.newSetFromMap(new IdentityHashMap<>());
        if (sector.getEconomy() != null) {
            sector.getEconomy().getMarketsCopy().forEach(market -> visitOnce(market, visitedMarkets, visitor));
        }
        for (LocationAPI location : sector.getAllLocations()) {
            for (SectorEntityToken entity : location.getAllEntities()) {
                visitOnce(entity.getMarket(), visitedMarkets, visitor);
            }
        }
    }

    public static void forEachPlayerStorage(SectorAPI sector, Consumer<CargoAPI> visitor) {
        forEach(sector, market -> forEachPlayerStorage(market, visitor));
    }

    public static void forEachPlayerStorage(MarketAPI market, Consumer<CargoAPI> visitor) {
        for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
            CargoAPI storageCargo = isPlayerStorage(submarket) ? submarket.getCargoNullOk() : null;
            if (storageCargo != null) {
                visitor.accept(storageCargo);
            }
        }
    }

    public static boolean isPlayerStorage(SubmarketAPI submarket) {
        return Submarkets.SUBMARKET_STORAGE.equals(submarket.getSpecId()) || submarket.getPlugin() != null && submarket.getPlugin().isFreeTransfer();
    }

    private static void visitOnce(MarketAPI market, Set<MarketAPI> visitedMarkets, Consumer<MarketAPI> visitor) {
        if (market != null && visitedMarkets.add(market)) {
            visitor.accept(market);
        }
    }
}
