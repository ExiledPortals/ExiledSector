package exiledsector.items.blueprint;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.listeners.SubmarketUpdateListener;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import exiledsector.ExiledSector;
import exiledsector.items.drop.MarketItemStock;
import org.apache.log4j.Logger;

import java.util.Map;
import java.util.Random;

public final class NodeBlueprintStock implements SubmarketUpdateListener {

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
                cargo.addSpecial(NodeBlueprints.item(blueprintId), 1f);
            }
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Stocking node blueprints failed", e);
        }
    }

    private static void removeListings(CargoAPI cargo) {
        for (CargoStackAPI stack : cargo.getStacksCopy()) {
            if (stack.isSpecialStack() && NodeBlueprints.is(stack.getSpecialDataIfSpecial())) {
                cargo.removeStack(stack);
            }
        }
    }
}
