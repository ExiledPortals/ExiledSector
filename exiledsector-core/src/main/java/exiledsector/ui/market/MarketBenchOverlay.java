package exiledsector.ui.market;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.i18n.I18n;
import exiledsector.items.Item;
import exiledsector.items.custody.SocketCustody;
import exiledsector.ui.socket.AdvancedSearchRoom;
import exiledsector.ui.socket.BenchMode;
import exiledsector.ui.socket.CraftingBenchPanel;
import exiledsector.ui.socket.FreeArea;
import exiledsector.ui.socket.ItemStoragePanel;
import exiledsector.ui.socket.SocketPanelPlacement;
import exiledsector.ui.socket.VanillaLook;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class MarketBenchOverlay extends BaseCustomUIPanelPlugin {

    private static final float SCREEN_MARGIN = 12f;
    private static final float TRAY_PANE_GAP = 8f;
    private static final float TRAY_PANE_MIN_WIDTH = 260f;

    private final TradePanel tradePanel;
    private final List<UIComponentAPI> hiddenParts = new ArrayList<>();
    private CustomPanelAPI hostPanel;
    private float hostLeft;
    private float hostTop;
    private Function<Item, String> installedShipLookup;
    private CraftingBenchPanel benchPanel;
    private ItemStoragePanel storagePanel;

    private MarketBenchOverlay(TradePanel tradePanel) {
        this.tradePanel = tradePanel;
    }

    static MarketBenchOverlay attach(TradePanel tradePanel) throws Throwable {
        UIComponentAPI marketGrid = tradePanel.marketGrid();
        UIComponentAPI playerGrid = tradePanel.playerGrid();
        if (marketGrid == null || playerGrid == null) {
            throw new IllegalStateException("The trade panel has no cargo grids to cover");
        }
        MarketBenchOverlay overlay = new MarketBenchOverlay(tradePanel);
        UIComponentAPI flavourText = tradePanel.flavourText();
        try {
            I18n.forGameText(() -> overlay.build(marketGrid, playerGrid, flavourText));
            tradePanel.refreshCargo();
        } catch (RuntimeException e) {
            overlay.detach();
            throw e;
        }
        return overlay;
    }

    CustomPanelAPI hostPanel() {
        return hostPanel;
    }

    private void build(UIComponentAPI marketGrid, UIComponentAPI playerGrid, UIComponentAPI flavourText) {
        PositionAPI trade = tradePanel.position();
        float columnLeft = trade.getX() - TradePanel.LEFT_COLUMN_OFFSET;
        hostLeft = Math.min(SCREEN_MARGIN, columnLeft);
        hostTop = trade.getY() + trade.getHeight();
        float tradeRight = trade.getX() + trade.getWidth();
        float hostRight = Math.max(tradeRight, Global.getSettings().getScreenWidth() - SCREEN_MARGIN);
        hostPanel = Global.getSettings().createCustom(hostRight - hostLeft, trade.getHeight(), this);
        tradePanel.panel().addComponent(hostPanel).inTL(hostLeft - trade.getX(), 0f);
        float columnRight = columnLeft + TradePanel.LEFT_COLUMN_WIDTH - hostLeft;
        installedShipLookup = SocketCustody.shipNames(SocketCustody.reconcile());
        hide(marketGrid);
        hide(playerGrid);
        SocketPanelPlacement benchArea = placementOver(marketGrid);
        SocketPanelPlacement storageArea = placementOver(playerGrid);
        SocketPanelPlacement flavourArea = flavourText == null ? null : placementOver(flavourText);
        float columnBottom = flavourArea != null ? flavourArea.panelTop() + flavourArea.panelHeight() : storageArea.panelTop() + storageArea.panelHeight();
        float trayPaneLeft = tradeRight + TRAY_PANE_GAP - hostLeft;
        float trayPaneWidth = hostRight - hostLeft - trayPaneLeft;
        FreeArea searchArea = new FreeArea(0f, 0f, columnRight, columnBottom);
        boolean trayInColumn = trayPaneWidth < TRAY_PANE_MIN_WIDTH;
        FreeArea trayPane = trayInColumn ? searchArea
                : new FreeArea(trayPaneLeft, benchArea.panelTop(), trayPaneWidth, storageArea.panelTop() + storageArea.panelHeight() - benchArea.panelTop());
        AdvancedSearchRoom searchRoom = !trayInColumn ? AdvancedSearchRoom.fixed(searchArea) : ready -> {
            if (benchPanel != null) {
                benchPanel.closeTrays();
            }
            ready.accept(searchArea);
        };
        benchPanel = CraftingBenchPanel.openDocked(hostPanel, benchArea, BenchMode.HULL_ITEMS, benchLook(), trayPane, benchListener(trayInColumn));
        storagePanel = ItemStoragePanel.openDocked(hostPanel, storageArea.withAdvancedSearchRoom(searchRoom), VanillaLook.of(Global.getSector().getPlayerFaction()),
                installedShipLookup, storageListener());
    }

    private static VanillaLook benchLook() {
        FactionAPI faction = Global.getSector().getFaction(MarketBench.SUBMARKET_ID);
        return VanillaLook.of(faction != null ? faction : Global.getSector().getPlayerFaction());
    }

    private SocketPanelPlacement placementOver(UIComponentAPI component) {
        PositionAPI position = component.getPosition();
        float left = position.getX() - hostLeft;
        float top = hostTop - position.getY() - position.getHeight();
        return new SocketPanelPlacement(left, top, position.getWidth(), position.getHeight(), false);
    }

    private void hide(UIComponentAPI component) {
        if (component != null) {
            hiddenParts.add(component);
            component.setOpacity(0f);
        }
    }

    private CraftingBenchPanel.Listener benchListener(boolean trayInColumn) {
        return new CraftingBenchPanel.Listener() {
            @Override
            public void trayOpened() {
                if (trayInColumn && storagePanel != null) {
                    storagePanel.closeAdvancedSearchPane();
                }
            }

            @Override
            public void changed(Item loaded) {
                showSelected(loaded);
            }

            @Override
            public void closed() {
            }

            @Override
            public void pressedInside() {
            }
        };
    }

    private ItemStoragePanel.Listener storageListener() {
        return new ItemStoragePanel.Listener() {
            @Override
            public void selected(Item item) {
                if (benchPanel != null) {
                    benchPanel.load(item);
                }
                showSelected(item);
            }

            @Override
            public void closed() {
            }

            @Override
            public void pressedInside() {
            }

            @Override
            public void disassembled() {
                if (benchPanel != null) {
                    benchPanel.refresh();
                }
            }
        };
    }

    private void showSelected(Item item) {
        if (storagePanel != null) {
            storagePanel.refresh(installedShipLookup);
            storagePanel.setSelected(item);
        }
    }

    void follow(boolean colonyInfoShown) {
        hostPanel.setOpacity(colonyInfoShown ? 0f : 1f);
        for (UIComponentAPI part : hiddenParts) {
            part.setOpacity(0f);
        }
    }

    void detach() {
        if (benchPanel != null) {
            benchPanel.close();
            benchPanel = null;
        }
        if (storagePanel != null) {
            storagePanel.close();
            storagePanel = null;
        }
        for (UIComponentAPI part : hiddenParts) {
            part.setOpacity(1f);
        }
        hiddenParts.clear();
        if (hostPanel != null) {
            tradePanel.panel().removeComponent(hostPanel);
        }
    }

    private boolean typing() {
        return (storagePanel != null && storagePanel.isTyping()) || (benchPanel != null && benchPanel.isTyping());
    }

    private boolean escapeInside() {
        return (benchPanel != null && benchPanel.escape()) || (storagePanel != null && storagePanel.escape());
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (hostPanel == null || hostPanel.getOpacity() <= 0f) {
            return;
        }
        for (InputEventAPI event : events) {
            if (event.isConsumed() || !event.isKeyboardEvent()) {
                continue;
            }
            if (event.isKeyDownEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
                if (typing() || escapeInside()) {
                    event.consume();
                }
            } else if (typing()) {
                event.consume();
            }
        }
    }
}
