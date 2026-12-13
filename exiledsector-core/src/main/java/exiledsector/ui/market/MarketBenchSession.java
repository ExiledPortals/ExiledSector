package exiledsector.ui.market;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import exiledsector.ui.CraftingBenchCargoLauncher;

final class MarketBenchSession implements EveryFrameScript {

    static final int MAX_WAIT_FRAMES = 60;

    private final MarketAPI market;
    private TradePanel tradePanel;
    private MarketBenchOverlay overlay;
    private SubmarketAPI lastOtherSubmarket;
    private int waitedFrames;
    private boolean done;

    MarketBenchSession(MarketAPI market) {
        this.market = market;
    }

    @Override
    public boolean isDone() {
        return done;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    // java:S1181: UiReflection declares Throwable, and a changed engine may only cost the market bench, never the game
    @SuppressWarnings("java:S1181")
    @Override
    public void advance(float amount) {
        if (done) {
            return;
        }
        try {
            follow();
        } catch (Throwable e) {
            MarketBench.GUARD.disable(e);
            end();
        }
    }

    private void follow() throws Throwable {
        SectorAPI sector = Global.getSector();
        CampaignUIAPI campaignUI = sector == null ? null : sector.getCampaignUI();
        if (campaignUI == null) {
            end();
            return;
        }
        if (campaignUI.getCurrentCoreTab() != CoreUITabId.CARGO) {
            if (tradePanel != null || waitedTooLong()) {
                end();
            }
            return;
        }
        if (tradePanel == null) {
            tradePanel = TradePanel.find(campaignUI);
            if (tradePanel == null) {
                if (waitedTooLong()) {
                    end();
                }
                return;
            }
        }
        SubmarketAPI shown = tradePanel.shownSubmarket();
        if (shown == null || !MarketBench.SUBMARKET_ID.equals(shown.getSpecId())) {
            if (shown != null) {
                lastOtherSubmarket = shown;
            }
            closeOverlay();
            return;
        }
        if (overlay == null && MarketBench.opensFullScreen() && openFullScreenInstead(campaignUI)) {
            return;
        }
        if (overlay == null || !tradePanel.holds(overlay.hostPanel())) {
            closeOverlay();
            overlay = MarketBenchOverlay.attach(tradePanel);
        }
        overlay.follow(tradePanel.showingColonyInfo());
    }

    private boolean openFullScreenInstead(CampaignUIAPI campaignUI) throws Throwable {
        if (!tradePanel.showOtherSubmarket(MarketBench.SUBMARKET_ID, lastOtherSubmarket)) {
            return false;
        }
        if (lastOtherSubmarket != null) {
            CraftingBenchCargoLauncher.open(campaignUI);
        }
        return true;
    }

    private boolean waitedTooLong() {
        waitedFrames++;
        return waitedFrames > MAX_WAIT_FRAMES;
    }

    private void closeOverlay() {
        if (overlay != null) {
            overlay.detach();
            overlay = null;
        }
    }

    void end() {
        if (done) {
            return;
        }
        done = true;
        closeOverlay();
        if (market.hasSubmarket(MarketBench.SUBMARKET_ID)) {
            market.removeSubmarket(MarketBench.SUBMARKET_ID);
        }
        MarketBench.sessionEnded(this);
    }
}
