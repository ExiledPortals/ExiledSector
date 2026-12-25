package exiledsector.ui.bench;

import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.Easing;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.material.MaterialItemPlugin;
import exiledsector.ui.tooltip.TooltipTextSize;
import exiledsector.ui.VanillaText;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.ScrollMemory;

import java.awt.Color;
import java.util.List;

final class CraftingBenchTrayDock {

    private static final float TRAY_SECONDS = 0.3f;
    private static final float FILTER_DELAY_SECONDS = 0.25f;

    private final CraftingBenchPanel bench;
    private final BenchTrayContext trayContext;
    private final BenchTrays trays = new BenchTrays();
    private TooltipMakerAPI trayElement;
    private float trayProgress;
    private float trayFromWidth;
    private float trayToWidth;
    private float trayResizeProgress = 1f;
    private BenchTrayList.FilterBar filterBar;
    private String filterText = "";
    private String typedFilter = "";
    private float filterDelay;
    private boolean builtWithLargeText;

    CraftingBenchTrayDock(CraftingBenchPanel bench, BenchTrayContext trayContext) {
        this.bench = bench;
        this.trayContext = trayContext;
    }

    float progress() {
        return trayProgress;
    }

    float shownWidth() {
        return Easing.lerp(trayFromWidth, trayToWidth, Easing.smooth(trayResizeProgress));
    }

    boolean reshaping() {
        return trayProgress != target() || trayResizeProgress < 1f;
    }

    boolean isOpen(BenchTray tray) {
        return trays.isOpen(tray);
    }

    boolean isTyping() {
        return filterBar != null && filterBar.field().hasFocus();
    }

    void keepOnly(List<BenchTray> offeredTrays) {
        trays.keepOnly(offeredTrays);
    }

    UIComponentAPI listComponent() {
        return HoloPanel.placedComponent(trayElement);
    }

    UIComponentAPI filterComponent() {
        return filterBar == null ? null : filterBar.element();
    }

    private float target() {
        return trays.isOpen() ? 1f : 0f;
    }

    private CraftingBenchGeometry geometry() {
        return bench.geometry();
    }

    private CustomPanelAPI parent() {
        return geometry().traysBeside() ? bench.hostPanel : bench.panelRoot;
    }

    void advance(float amount) {
        advanceSlide(amount);
        advanceFilter(amount);
        if (trayElement != null && builtWithLargeText != TooltipTextSize.large()) {
            I18n.forGameText(this::rebuild);
        }
    }

    private void advanceSlide(float amount) {
        float slideTarget = target();
        if (trayProgress == slideTarget && trayResizeProgress == 1f) {
            return;
        }
        float step = amount / TRAY_SECONDS;
        trayProgress = slideTarget > trayProgress ? Math.min(slideTarget, trayProgress + step) : Math.max(slideTarget, trayProgress - step);
        trayResizeProgress = Math.min(1f, trayResizeProgress + step);
        I18n.forGameText(bench::applySpread);
        if (trayProgress == 1f && trayResizeProgress == 1f) {
            I18n.forGameText(() -> {
                rebuild();
                bench.refreshOpacity();
            });
        } else if (trayProgress == 0f) {
            I18n.forGameText(bench::rebuildNotice);
        }
    }

    private void advanceFilter(float amount) {
        if (filterBar == null || bench.isConfirmOpen()) {
            return;
        }
        String typed = filterBar.field().getText();
        if (!typed.equals(typedFilter)) {
            typedFilter = typed;
            filterDelay = FILTER_DELAY_SECONDS;
        } else if (filterDelay > 0f) {
            filterDelay -= amount;
            BenchTray openTray = trays.open();
            if (filterDelay <= 0f && openTray != null) {
                filterText = typed;
                bench.hoverTooltip.hide();
                I18n.forGameText(() -> rebuildList(openTray, false));
            }
        }
    }

    void toggle(BenchTray tray) {
        bench.hoverTooltip.hide();
        if (bench.blocksTrays()) {
            return;
        }
        float shownWidth = shownWidth();
        trays.toggle(tray);
        if (trays.isOpen()) {
            bench.trayOpened();
            float wantedWidth = geometry().wantedTrayWidth(trays.open());
            trayFromWidth = trayProgress > 0f ? shownWidth : wantedWidth;
            trayToWidth = wantedWidth;
            trayResizeProgress = trayFromWidth == trayToWidth ? 1f : 0f;
            remove();
            rebuild();
        } else {
            remove();
        }
        bench.rebuildNotice();
        bench.refreshOpacity();
    }

    void close() {
        trays.close();
        remove();
    }

    void remove() {
        if (trayElement != null) {
            parent().removeComponent(HoloPanel.placedComponent(trayElement));
            trayElement = null;
        }
        removeFilter();
    }

    private void removeFilter() {
        if (filterBar != null) {
            filterText = filterBar.field().getText();
            parent().removeComponent(filterBar.element());
            filterBar = null;
        }
    }

    void rebuild() {
        BenchTray openTray = trays.open();
        if (openTray == null || trayProgress < 1f || trayResizeProgress < 1f || geometry().embedded() || bench.isClosing()) {
            remove();
            return;
        }
        builtWithLargeText = TooltipTextSize.large();
        if (openTray.iconColumns() > 0) {
            removeFilter();
            TooltipMakerAPI element = BenchTrayList.tiles(parent(), geometry().trayListWidth(), geometry().trayHeight() - HoloPanel.PAD * 2f, openTray,
                    trayContext, this::entryHandler, geometry().tileSize());
            trayElement = place(element, geometry().trayLeft(), geometry().trayTop());
            return;
        }
        rebuildFilter();
        rebuildList(openTray, true);
    }

    private TooltipMakerAPI place(TooltipMakerAPI element, float left, float top) {
        if (trayElement != null) {
            parent().removeComponent(HoloPanel.placedComponent(trayElement));
        }
        parent().addUIElement(element).inTL(left, top);
        return element;
    }

    private void rebuildFilter() {
        boolean focused = false;
        if (filterBar != null) {
            focused = filterBar.field().hasFocus();
            removeFilter();
        }
        typedFilter = filterText;
        filterDelay = 0f;
        filterBar = BenchTrayList.filterBar(parent(), geometry().trayListWidth(), filterText);
        parent().addUIElement(filterBar.element()).inTL(geometry().trayLeft(), geometry().trayTop());
        if (focused) {
            filterBar.field().grabFocus();
        }
    }

    private void rebuildList(BenchTray openTray, boolean keepScroll) {
        float restoredScroll = keepScroll ? ScrollMemory.offsetOf(trayElement) : 0f;
        float listHeight = geometry().trayHeight() - HoloPanel.PAD * 2f - BenchTrayList.FILTER_HEIGHT - HoloPanel.GAP;
        TooltipMakerAPI element = BenchTrayList.rows(parent(), geometry().trayListWidth(), listHeight, openTray, trayContext,
                this::entryHandler, this::materialHandler, filterText);
        trayElement = place(element, geometry().trayLeft(), geometry().trayTop() + BenchTrayList.FILTER_HEIGHT + HoloPanel.GAP);
        ScrollMemory.restore(element, restoredScroll, listHeight);
    }

    void drawPlate(float alpha) {
        CraftingBenchGeometry geometry = geometry();
        if (geometry.traysBeside()) {
            if (trayProgress > 0f) {
                FreeArea trayPane = geometry.trayPane();
                PositionAPI host = bench.hostPanel.getPosition();
                float paneLeft = host.getX() + trayPane.left();
                float paneBottom = host.getY() + host.getHeight() - trayPane.bottom();
                float paneAlpha = alpha * Easing.smooth(trayProgress);
                GLDraw.fillQuad(paneLeft, paneBottom, trayPane.width(), trayPane.height(), Color.BLACK, paneAlpha);
                BorderedPanel.draw(paneLeft, paneBottom, trayPane.width(), trayPane.height(), paneAlpha);
            }
            return;
        }
        float trayWidth = geometry.spread().trayWidth();
        if (trayWidth <= 0f) {
            return;
        }
        PositionAPI panelPosition = bench.panelPosition;
        float trayBottom = panelPosition.getY() + bench.panelHeight - geometry.trayPlateTop() - geometry.trayHeight();
        BorderedPanel.draw(panelPosition.getX() + geometry.sceneLeft() + geometry.spread().trayLeft(), trayBottom, trayWidth, geometry.trayHeight(), alpha);
    }

    void showControlTooltip(BenchTray tray, PositionAPI anchor) {
        bench.hoverTooltip.show(tray, CraftingBenchPanel.TOOLTIP_WIDTH, (element, expanded) -> {
            TooltipTextSize.applyNameFont(element);
            VanillaText.plainPara(element, Translation.text(tray.titleKey()), 0f, Misc.getBasePlayerColor());
            TooltipTextSize.applyBodyFont(element);
            VanillaText.plainPara(element, Translation.text(trays.isOpen(tray) ? "ui.craftingBench.tray.close" : "ui.craftingBench.tray.open"),
                    HoloPanel.GAP, Misc.getGrayColor());
        }, anchor, bench.tilePlacement(), HoloPanel.PAD);
    }

    private TileInput.Handler entryHandler(BenchTrayEntry entry) {
        return bench.tileHandler(entry, anchor -> showEntryTooltip(entry, anchor), skipConfirm -> useEntry(entry, skipConfirm, false),
                skipConfirm -> useEntry(entry, skipConfirm, true));
    }

    private TileInput.Handler materialHandler(String materialId) {
        Object tooltipKey = new Object();
        return TileInput.Handler.of(anchor -> bench.queueHoverTooltip(() -> showMaterialTooltip(tooltipKey, materialId, anchor)),
                () -> bench.queueHoverLeave(tooltipKey), () -> false, () -> false);
    }

    private void showMaterialTooltip(Object tooltipKey, String materialId, PositionAPI anchor) {
        bench.hoverTooltip.show(tooltipKey, CraftingBenchPanel.itemTooltipWidth(), (element, expanded) -> MaterialItemPlugin.writeTooltip(element, materialId),
                anchor, bench.tilePlacement(), HoloPanel.PAD);
    }

    private void useEntry(BenchTrayEntry entry, boolean skipConfirm, boolean alternate) {
        bench.hoverTooltip.hide();
        if (trayContext.busy()) {
            return;
        }
        if (alternate) {
            entry.useAlternate(trayContext, skipConfirm);
        } else {
            entry.use(trayContext, skipConfirm);
        }
    }

    private void showEntryTooltip(BenchTrayEntry entry, PositionAPI anchor) {
        if (!entry.hasTooltip()) {
            return;
        }
        bench.hoverTooltip.show(entry, CraftingBenchPanel.itemTooltipWidth(), (element, expanded) -> entry.writeTooltip(element, trayContext), anchor,
                bench.tilePlacement(), HoloPanel.PAD);
    }
}
