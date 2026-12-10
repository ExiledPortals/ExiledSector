package exiledsector.ui.market;

import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CargoTransferHandlerAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ui.refit.UiReflection;

record TradePanel(UIPanelAPI panel) {

    static final float LEFT_COLUMN_OFFSET = 273f;
    static final float LEFT_COLUMN_WIDTH = 263f;

    static TradePanel find(CampaignUIAPI campaignUI) throws Throwable {
        Object cargoTab = UiReflection.call(UiReflection.coreUI(campaignUI), "getCurrentTab");
        if (cargoTab == null || Boolean.TRUE.equals(UiReflection.call(cargoTab, "isLootMode"))) {
            return null;
        }
        return UiReflection.call(cargoTab, "getTradePanel") instanceof UIPanelAPI tradePanel ? new TradePanel(tradePanel) : null;
    }

    String shownSubmarketId() throws Throwable {
        if (!(UiReflection.call(panel, "getTransferHandler") instanceof CargoTransferHandlerAPI transferHandler)) {
            return null;
        }
        SubmarketAPI submarket = transferHandler.getSubmarketTradedWith();
        return submarket == null ? null : submarket.getSpecId();
    }

    UIComponentAPI marketGrid() throws Throwable {
        return component("getEntityCargoDisplay");
    }

    UIComponentAPI playerGrid() throws Throwable {
        return component("getPlayerCargoDisplay");
    }

    UIComponentAPI flavourText() throws Throwable {
        return component("getFlavorText");
    }

    boolean showingColonyInfo() throws Throwable {
        return Boolean.TRUE.equals(UiReflection.call(panel, "isShowingMarketInfo"));
    }

    boolean holds(UIComponentAPI component) throws Throwable {
        return UiReflection.children(panel).contains(component);
    }

    void refreshCargo() throws Throwable {
        UiReflection.call(panel, "updateCargoViews");
    }

    PositionAPI position() {
        return panel.getPosition();
    }

    private UIComponentAPI component(String getter) throws Throwable {
        return UiReflection.call(panel, getter) instanceof UIComponentAPI component ? component : null;
    }
}
