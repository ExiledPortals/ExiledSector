package exiledsector.ui.atlas;

import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.ui.chart.StarChartCraftingBench;
import exiledsector.ui.socket.AtlasAnomalyPanel;
import exiledsector.ui.socket.BenchLayout;
import exiledsector.ui.socket.BenchModeSupport;
import exiledsector.ui.socket.CraftingBenchPanel;
import exiledsector.ui.socket.GameTextTooltip;
import exiledsector.ui.socket.SocketPanelPlacement;

import java.util.function.Consumer;

final class AtlasChartParts {

    static final float STAR_SHARE = 1.35f;
    private static final float SIDE_PANEL_WIDTH = AtlasAnomalyPanel.PANEL_WIDTH;
    private static final float COLUMN_GAP = 16f;
    private static final float SOCKET_SHARE = 0.085f;
    private static final float MIN_SOCKET_RADIUS = 40f;
    private static final float MAX_SOCKET_RADIUS = 72f;
    private static final float STAR_HEADROOM = 1.3f;
    private static final float DETAILS_GAP = 14f;
    private static final float DETAILS_MAX_WIDTH = 760f;
    private static final float NOTICE_HEIGHT = 40f;
    private static final float OPEN_HEIGHT = 40f;
    private static final float FX_ROOM = 16f;
    private static final float ROW_GAP = 8f;
    private static final float DEBUG_WIDTH = 90f;
    private static final float DEBUG_HEIGHT = 24f;
    private static final float DEBUG_TOOLTIP_WIDTH = 340f;

    private final CustomPanelAPI panelRoot;
    private final Consumer<String> targetOpened;
    private final Consumer<AtlasCell> debugCompleted;
    private final Runnable pickerClosed;
    private CraftingBenchPanel chartBench;
    private BenchModeSupport.PickerSession chartPicker;
    private TooltipMakerAPI debugElement;
    private BenchLayout chartLayout;
    private boolean closing;

    AtlasChartParts(CustomPanelAPI panelRoot, Consumer<String> targetOpened, Consumer<AtlasCell> debugCompleted, Runnable pickerClosed) {
        this.panelRoot = panelRoot;
        this.targetOpened = targetOpened;
        this.debugCompleted = debugCompleted;
        this.pickerClosed = pickerClosed;
    }

    void open(AtlasMapCanvas map, AtlasCell cell) {
        BenchLayout layout = layout();
        BenchModeSupport.OpenTarget target = new BenchModeSupport.OpenTarget(cell,
                () -> AtlasNodeText.confirmLines(map.generator(), map.state(), cell, CraftingMaterials.forPlayer(PlayerFleet.cargoOrNull())::count), () -> AtlasNodeText.entryChoices(map.generator(), map.state(), cell));
        chartBench = CraftingBenchPanel.openEmbedded(panelRoot, StarChartCraftingBench.MODE, layout, new CraftingBenchPanel.Listener() {
            @Override
            public void changed(Item loaded) {
                if (chartPicker != null) {
                    chartPicker.changed(loaded);
                }
            }

            @Override
            public void closed() {
                chartBench = null;
            }

            @Override
            public void pressedInside() {
            }

            @Override
            public BenchModeSupport.OpenTarget openTarget() {
                return target;
            }

            @Override
            public void targetOpened(String message) {
                targetOpened.accept(message);
            }

            @Override
            public void debugActionApplied() {
                debugCompleted.accept(cell);
            }
        });
        chartPicker = StarChartCraftingBench.INSTANCE.pickerSession();
        chartPicker.open(panelRoot, new SocketPanelPlacement(AtlasScreen.PANEL_MARGIN + AtlasScreen.CHROME_PAD, AtlasScreen.sidePanelTop(), SIDE_PANEL_WIDTH,
                        AtlasScreen.sidePanelHeight(panelRoot.getPosition()), false),
                null, new BenchModeSupport.PickerListener() {
                    @Override
                    public boolean accepting() {
                        return chartBench != null;
                    }

                    @Override
                    public void picked(Item item) {
                        chartBench.load(item);
                        chartPicker.refresh();
                    }

                    @Override
                    public void closed() {
                        if (!closing) {
                            chartPicker = null;
                            pickerClosed.run();
                        }
                    }

                    @Override
                    public void pressedInside() {
                    }

                    @Override
                    public void storeChanged() {
                        if (chartBench != null) {
                            chartBench.refresh();
                        }
                    }
                });
        addDebugButton();
    }

    void close() {
        closing = true;
        if (chartPicker != null) {
            chartPicker.close();
            chartPicker = null;
        }
        if (chartBench != null) {
            chartBench.close();
            chartBench = null;
        }
        if (debugElement != null) {
            panelRoot.removeComponent(debugElement);
            debugElement = null;
        }
        closing = false;
    }

    boolean escape() {
        return chartBench != null && chartBench.escape() || chartPicker != null && chartPicker.escape();
    }

    void runDebugAction() {
        if (chartBench != null) {
            chartBench.runDebugAction();
        }
    }

    private void addDebugButton() {
        BenchModeSupport.DebugAction debugAction = StarChartCraftingBench.INSTANCE.debugAction();
        if (debugAction == null) {
            return;
        }
        PositionAPI position = panelRoot.getPosition();
        TooltipMakerAPI element = panelRoot.createUIElement(DEBUG_WIDTH, DEBUG_HEIGHT, false);
        element.addButton(Translation.text(debugAction.buttonKey()), AtlasScreen.Control.DEBUG_COMPLETE, Misc.getNegativeHighlightColor(),
                Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.ALL, DEBUG_WIDTH, DEBUG_HEIGHT, 0f);
        element.addTooltipToPrevious(GameTextTooltip.plain(DEBUG_TOOLTIP_WIDTH, Translation.text(debugAction.tooltipKey())),
                TooltipMakerAPI.TooltipLocation.ABOVE);
        panelRoot.addUIElement(element).inTL(position.getWidth() - AtlasScreen.PANEL_MARGIN - AtlasScreen.CHROME_PAD - DEBUG_WIDTH,
                position.getHeight() - AtlasScreen.PANEL_MARGIN - AtlasScreen.CHROME_PAD - DEBUG_HEIGHT);
        debugElement = element;
    }

    BenchLayout layout() {
        if (chartLayout != null) {
            return chartLayout;
        }
        PositionAPI position = panelRoot.getPosition();
        float top = AtlasScreen.sidePanelTop();
        float sideLeft = AtlasScreen.PANEL_MARGIN + AtlasScreen.CHROME_PAD;
        float rightLeft = position.getWidth() - AtlasScreen.PANEL_MARGIN - AtlasScreen.CHROME_PAD - SIDE_PANEL_WIDTH;
        float columnLeft = sideLeft + SIDE_PANEL_WIDTH + COLUMN_GAP;
        float columnWidth = rightLeft - COLUMN_GAP - columnLeft;
        float columnHeight = AtlasScreen.chooseTop(position) - AtlasScreen.BUTTON_GAP - top;
        float socketRadius = Math.max(MIN_SOCKET_RADIUS, Math.min(MAX_SOCKET_RADIUS, columnHeight * SOCKET_SHARE));
        float starPixels = socketRadius * STAR_SHARE;
        float socketY = starPixels * STAR_HEADROOM;
        float rowWidth = Math.min(DETAILS_MAX_WIDTH, columnWidth - FX_ROOM * 2f);
        float rowLeft = (columnWidth - rowWidth) / 2f;
        float openWidth = Math.min(AtlasScreen.CHOOSE_WIDTH, rowWidth);
        float openTop = columnHeight - FX_ROOM - OPEN_HEIGHT;
        float noticeTop = openTop - FX_ROOM - NOTICE_HEIGHT;
        float detailsTop = socketY + starPixels + DETAILS_GAP;
        float detailsHeight = Math.max(0f, noticeTop - ROW_GAP - detailsTop);
        float materialsHeight = position.getHeight() - AtlasScreen.PANEL_MARGIN - AtlasScreen.CHROME_PAD - DEBUG_HEIGHT - AtlasScreen.BUTTON_GAP - top;
        chartLayout = new BenchLayout(new BenchLayout.Rect(columnLeft, top, columnWidth, columnHeight), columnWidth / 2f, socketY, socketRadius,
                new BenchLayout.Rect(rowLeft, detailsTop, rowWidth, detailsHeight), new BenchLayout.Rect(rowLeft, noticeTop, rowWidth, NOTICE_HEIGHT),
                new BenchLayout.Rect((columnWidth - openWidth) / 2f, openTop, openWidth, OPEN_HEIGHT),
                new BenchLayout.Rect(rightLeft, top, SIDE_PANEL_WIDTH, materialsHeight));
        return chartLayout;
    }
}
