package exiledsector.items.blueprint;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.PlayerMarketTransaction;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.listeners.ColonyInteractionListener;
import com.fs.starfarer.api.campaign.listeners.SubmarketUpdateListener;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.SectorMarkets;
import exiledsector.items.drop.MarketItemStock;
import org.apache.log4j.Logger;

import java.util.Map;
import java.util.Random;

public final class NodeBlueprintStock implements SubmarketUpdateListener, ColonyInteractionListener {

    static final String ROLLED_RESTOCK_KEY_PREFIX = "$exiledSector_nodeBlueprintStockRolledAt_";
    static final Map<String, Float> LISTING_CHANCE_BY_SUBMARKET = Map.of(Submarkets.GENERIC_MILITARY, 0.3f, Submarkets.SUBMARKET_BLACK, 0.2f);
    private static final Logger LOG = Logger.getLogger(NodeBlueprintStock.class);
    private final Random random;

    public NodeBlueprintStock() {
        this(new Random());
    }

    NodeBlueprintStock(Random random) {
        this.random = random;
    }

    @Override
    public void reportSubmarketCargoAndShipsUpdated(SubmarketAPI submarket) {
        Float listingChance = submarket == null ? null : LISTING_CHANCE_BY_SUBMARKET.get(submarket.getSpecId());
        if (listingChance == null || !MarketItemStock.justRestocked(submarket)) {
            return;
        }
        try {
            if (!MarketItemStock.claimRestock(submarket, ROLLED_RESTOCK_KEY_PREFIX)) {
                return;
            }
            CargoAPI cargo = submarket.getCargo();
            removeListings(cargo);
            if (random.nextFloat() >= listingChance) {
                return;
            }
            String blueprintId = NodeBlueprints.pickUnknown(random);
            if (blueprintId != null) {
                cargo.addSpecial(NodeBlueprints.marketListing(blueprintId), 1f);
            }
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Stocking node blueprints failed", e);
        }
    }

    private static void removeListings(CargoAPI cargo) {
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            if (stack.isSpecialStack() && NodeBlueprints.isMarketListing(stack.getSpecialDataIfSpecial())) {
                cargo.removeStack(stack);
            }
        }
    }

    static void unlistBought(CargoAPI cargo) {
        if (cargo == null) {
            return;
        }
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            SpecialItemData special = stack.isSpecialStack() ? stack.getSpecialDataIfSpecial() : null;
            if (NodeBlueprints.isMarketListing(special)) {
                float size = stack.getSize();
                cargo.removeStack(stack);
                cargo.addSpecial(NodeBlueprints.item(special.getData()), size);
            }
        }
    }

    public static void unlistHeld(SectorAPI sector) {
        unlistPlayerCargo();
        try {
            SectorMarkets.forEach(sector, NodeBlueprintStock::unlistStorage);
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Converting stored node blueprint listings failed", e);
        }
    }

    private static void unlistStorage(MarketAPI market) {
        for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
            if (SectorMarkets.isPlayerStorage(submarket)) {
                unlistBought(submarket.getCargoNullOk());
            }
        }
    }

    private static void unlistPlayerCargo() {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        try {
            unlistBought(playerFleet == null ? null : playerFleet.getCargo());
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Converting bought node blueprints failed", e);
        }
    }

    @Override
    public void reportPlayerMarketTransaction(PlayerMarketTransaction transaction) {
        unlistPlayerCargo();
    }

    @Override
    public void reportPlayerClosedMarket(MarketAPI market) {
        unlistPlayerCargo();
        if (market == null) {
            return;
        }
        try {
            unlistStorage(market);
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Converting stored node blueprint listings failed", e);
        }
    }

    @Override
    public void reportPlayerOpenedMarket(MarketAPI market) {
        unlistPlayerCargo();
    }

    @Override
    public void reportPlayerOpenedMarketAndCargoUpdated(MarketAPI market) {
        unlistPlayerCargo();
    }
}
