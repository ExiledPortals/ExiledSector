package exiledsector.ui.market;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.PlayerMarketTransaction;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.listeners.CargoScreenListener;
import exiledsector.ExiledSector;
import exiledsector.ModSettings;
import exiledsector.SectorMarkets;
import exiledsector.ui.refit.InjectionGuard;
import exiledsector.ui.socket.HullCraftingBench;

public final class MarketBench implements CargoScreenListener {

    public static final String SUBMARKET_ID = "exiledSector_crafting_bench";
    static final String STORAGE_ID = "storage";
    public static final String FULL_SCREEN_FIELD_ID = "exiledSector_marketBenchFullScreen";
    public static final boolean DEFAULT_FULL_SCREEN = false;

    static final InjectionGuard GUARD = new InjectionGuard(MarketBench.class,
            ExiledSector.LOG_PREFIX + "Could not show the crafting bench in the market screen; it stays available from the refit screen");

    private static MarketBenchSession openSession;

    public static void install(SectorAPI sector) {
        removeFromMarkets(sector);
        sector.getListenerManager().addListener(new MarketBench(), true);
    }

    public static void beforeGameSave() {
        if (openSession != null) {
            openSession.end();
        }
    }

    static void removeFromMarkets(SectorAPI sector) {
        SectorMarkets.forEach(sector, market -> {
            if (market.hasSubmarket(SUBMARKET_ID)) {
                market.removeSubmarket(SUBMARKET_ID);
            }
        });
    }

    static boolean opensFullScreen() {
        return ModSettings.booleanOr(FULL_SCREEN_FIELD_ID, DEFAULT_FULL_SCREEN);
    }

    static void sessionEnded(MarketBenchSession session) {
        if (openSession == session) {
            openSession = null;
        }
    }

    @Override
    public void reportCargoScreenOpened() {
        SectorAPI sector = Global.getSector();
        MarketAPI market = dockedMarket(sector);
        if (GUARD.failed() || market == null || !trades(market) || !HullCraftingBench.offered()) {
            return;
        }
        if (openSession != null) {
            openSession.end();
        }
        if (!market.hasSubmarket(SUBMARKET_ID)) {
            market.addSubmarket(SUBMARKET_ID);
        }
        openSession = new MarketBenchSession(market);
        sector.addTransientScript(openSession);
    }

    private static boolean trades(MarketAPI market) {
        for (SubmarketAPI submarket : market.getSubmarketsCopy()) {
            if (!STORAGE_ID.equals(submarket.getSpecId()) && !SUBMARKET_ID.equals(submarket.getSpecId())) {
                return true;
            }
        }
        return false;
    }

    private static MarketAPI dockedMarket(SectorAPI sector) {
        CampaignUIAPI campaignUI = sector == null ? null : sector.getCampaignUI();
        InteractionDialogAPI dialog = campaignUI == null ? null : campaignUI.getCurrentInteractionDialog();
        SectorEntityToken target = dialog == null ? null : dialog.getInteractionTarget();
        return target == null ? null : target.getMarket();
    }

    @Override
    public void reportSubmarketOpened(SubmarketAPI submarket) {
    }

    @Override
    public void reportPlayerLeftCargoPods(SectorEntityToken entity) {
    }

    @Override
    public void reportPlayerNonMarketTransaction(PlayerMarketTransaction transaction, InteractionDialogAPI dialog) {
    }
}
