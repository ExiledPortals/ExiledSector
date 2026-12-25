package exiledsector.ui.atlas;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.Easing;
import exiledsector.PlayerFleet;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.ui.util.SpriteCache;
import exiledsector.ui.OverlayFade;
import exiledsector.charts.atlas.ActiveCatalysts;
import exiledsector.charts.atlas.AtlasAnomalies;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasNames;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.layout.sketch.ChartSystemSketch;
import exiledsector.charts.layout.sketch.SectorSystemSketcher;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerText;
import exiledsector.charts.wormhole.WormholeGateway;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.ui.CampaignOverlay;
import exiledsector.ui.CanvasCamera;
import exiledsector.ui.CanvasDrag;
import exiledsector.ui.CanvasSearchBar;
import exiledsector.ui.ChromeMetrics;
import exiledsector.ui.PointerGesture;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.SkillTreeSounds;
import exiledsector.ui.tooltip.TitleBodyTooltip;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.UiFonts;
import exiledsector.ui.ZoomableScreen;
import exiledsector.ui.cargo.CatalystCargo;
import exiledsector.ui.decoration.StarfieldRenderer;
import exiledsector.ui.bench.AtlasAnomalyPanel;
import exiledsector.ui.bench.BenchLayout;
import exiledsector.ui.perf.ScreenPerformance;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import exiledsector.ui.atlas.tree.AtlasTreeButton;
import exiledsector.ui.atlas.tree.AtlasTreeScreen;
import exiledsector.ui.officerboard.OfficerBoardHost;
import exiledsector.ui.officerboard.OfficerBoardTooltip;
import org.lwjgl.input.Keyboard;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public final class AtlasScreen extends BaseCustomUIPanelPlugin implements CampaignOverlay.Screen, ZoomableScreen {

    public static final float PANEL_MARGIN = 20f;
    static final float BORDER_INSET = 16f;
    public static final float CHROME_PAD = 24f;
    public static final float CLOSE_WIDTH = 120f;
    public static final float BORDERS_WIDTH = 160f;
    public static final float BIOMES_WIDTH = 120f;
    public static final float BUTTON_GAP = 10f;
    public static final float SEARCH_WIDTH = 280f;
    public static final float OPEN_SECONDS = 0.2f;
    static final float BACKDROP_ALPHA = 0.8f;
    static final float FOCUS_SECONDS = 0.6f;
    static final float CHOOSE_WIDTH = 320f;
    static final float CHOOSE_HEIGHT = 50f;
    public static final Color HINT_COLOUR = new Color(150, 150, 150);

    public enum Control { CLOSE, BORDERS, BIOMES, TREE, FOCUS_SWITCH, DEBUG_COMPLETE, OFFICERS, OFFICERS_REPLAY }

    enum Overlay { NONE, FACTIONS, BIOMES }

    private static final AtomicReference<Overlay> OVERLAY_SHOWN = new AtomicReference<>(Overlay.FACTIONS);

    private final CampaignOverlay.Host host;
    private final SkillTreePanelStyle panelStyle = new SkillTreePanelStyle();
    private final StarfieldRenderer starfield = new StarfieldRenderer(panelStyle);
    private final StarfieldRenderer focusStarscape = new StarfieldRenderer(panelStyle);
    private final CanvasCamera camera = new CanvasCamera(AtlasMapCanvas.MIN_ZOOM, AtlasMapCanvas.MAX_ZOOM);
    private final CanvasDrag<Void> drag = new CanvasDrag<>(camera);
    private final PointerGesture<Void> gesture = drag.gesture();
    private final AtlasOverlayFrame frame = new AtlasOverlayFrame();
    private final TextLabel titleLabel = new TextLabel(UiFonts.TITLE, SkillTreePanelStyle.TOOLTIP_TITLE_COLOR);
    private final TitleBodyTooltip titleBodyTooltip = new TitleBodyTooltip();
    private final TermSearch<AtlasCell> search = new TermSearch<>();
    private CanvasSearchBar searchBar;
    private AtlasMapCanvas map;
    private CustomPanelAPI panelRoot;
    private PositionAPI panelPosition;
    private ButtonAPI bordersButton;
    private ButtonAPI biomesButton;
    private AtlasAnomalyPanel anomalyPanel;
    private TooltipMakerAPI chooseElement;
    private ButtonAPI chooseButton;
    private AtlasChartParts chartParts;
    private final AtlasTreeButton treeButton = new AtlasTreeButton();
    private AtlasCell focusedCell;
    private boolean focusing;
    private boolean chartMode;
    private float focusLevel;
    private float chartLevel;
    private Object tooltipSubject;
    private AtlasCell hoveredCell;
    private final AtlasSpotlight spotlight = new AtlasSpotlight();
    private final OfficerBoardHost officerBoard = new OfficerBoardHost(camera, drag, frame, spotlight);
    private AtlasMapCanvas.AnomalyIcon hoveredAnomaly;
    private final SpriteCache spriteCache = new SpriteCache(AtlasScreen.class);
    private final OfficerBoardTooltip officerTooltip = new OfficerBoardTooltip(spriteCache);
    private final AtlasSystemCard systemCard = new AtlasSystemCard(spriteCache);
    private String leaveMessage;
    private float mouseX;
    private float mouseY;
    private final OverlayFade fade = new OverlayFade(OPEN_SECONDS);

    private AtlasScreen(CampaignOverlay.Host host) {
        this.host = host;
    }

    public static AtlasScreen create(CampaignOverlay.Host host) {
        return new AtlasScreen(host);
    }

    public static boolean open(CampaignUIAPI campaignUI) {
        return open(campaignUI, null);
    }

    public static boolean open(CampaignUIAPI campaignUI, Runnable afterClose) {
        return CampaignOverlay.open(campaignUI, AtlasScreen::new, afterClose);
    }

    static boolean openIn(InteractionDialogAPI dialog, Runnable afterClose) {
        return CampaignOverlay.openIn(dialog, AtlasScreen::new, afterClose);
    }

    @Override
    public CanvasCamera camera() {
        return camera;
    }

    @Override
    public void attach(CustomPanelAPI panel) {
        panelRoot = panel;
        chartParts = new AtlasChartParts(panelRoot, this::leaveThroughChart, this::debugCompleted, this::leaveChartMode);
        SectorAPI sector = Global.getSector();
        AtlasGenerator generator = ScreenPerformance.phase("atlas generator", () -> AtlasRuntime.generator(sector));
        searchBar = new CanvasSearchBar(search, Translation.gameText("chart.atlas.search.placeholder"), this::jumpToNextSearchMatch,
                SEARCH_WIDTH);
        AtlasScenery scenery = ScreenPerformance.phase("scenery", () -> new AtlasScenery(generator.seed()));
        ChartSystemSketch gatewaySketch = ScreenPerformance.phase("gateway sketch",
                () -> SectorSystemSketcher.sketch(WormholeGateway.playerGatewaySystem(sector)));
        map = ScreenPerformance.phase("map canvas", () -> new AtlasMapCanvas(generator, AtlasState.get(sector), scenery, gatewaySketch));
        ScreenPerformance.phase("search index", this::indexSearch);
        showOverlay(true);
        camera.jumpZoomTo(AtlasMapCanvas.MIN_ZOOM);
        AtlasCameraMemory.Centre remembered = AtlasCameraMemory.recall(sector);
        if (remembered != null) {
            camera.centreOn(remembered.treeX(), remembered.treeY());
        } else {
            camera.centreOn(map.gatewayX(), map.gatewayY());
        }
        ScreenPerformance.phase("chrome", () -> I18n.forGameText(this::buildChrome));
    }

    private void buildChrome() {
        titleLabel.set(Translation.text("chart.atlas.title"));
        PositionAPI position = panelRoot.getPosition();
        AtlasOverlayFrame.addTopRightButton(panelRoot, Translation.text("chart.atlas.close"), Control.CLOSE, CLOSE_WIDTH);
        TooltipMakerAPI toggles = panelRoot.createUIElement(BORDERS_WIDTH, ChromeMetrics.CONTROL_HEIGHT, false);
        bordersButton = toggles.addAreaCheckbox(Translation.text("chart.atlas.borders"), Control.BORDERS, Misc.getBasePlayerColor(),
                Misc.getDarkPlayerColor(), Misc.getBrightPlayerColor(), BORDERS_WIDTH, ChromeMetrics.CONTROL_HEIGHT, 0f);
        bordersButton.setChecked(OVERLAY_SHOWN.get() == Overlay.FACTIONS);
        float bordersLeft = position.getWidth() - PANEL_MARGIN - CHROME_PAD - CLOSE_WIDTH - BUTTON_GAP - BORDERS_WIDTH;
        panelRoot.addUIElement(toggles).inTL(bordersLeft, PANEL_MARGIN + CHROME_PAD);
        TooltipMakerAPI biomeToggle = panelRoot.createUIElement(BIOMES_WIDTH, ChromeMetrics.CONTROL_HEIGHT, false);
        biomesButton = biomeToggle.addAreaCheckbox(Translation.text("chart.atlas.biomes"), Control.BIOMES, Misc.getBasePlayerColor(),
                Misc.getDarkPlayerColor(), Misc.getBrightPlayerColor(), BIOMES_WIDTH, ChromeMetrics.CONTROL_HEIGHT, 0f);
        biomesButton.setChecked(OVERLAY_SHOWN.get() == Overlay.BIOMES);
        panelRoot.addUIElement(biomeToggle).inTL(bordersLeft - BUTTON_GAP - BIOMES_WIDTH, PANEL_MARGIN + CHROME_PAD);
        treeButton.add(panelRoot, Translation.text("chart.atlas.tree"), Control.TREE, PANEL_MARGIN + CHROME_PAD);
        treeButton.refresh(map.state());
        officerBoard.addButtons(panelRoot);
    }

    private void indexSearch() {
        map.highlight(search);
        search.index(I18n.forGameText(() -> map.searchTerms()));
    }

    private void jumpToNextSearchMatch() {
        AtlasCell match = search.nextMatch();
        if (match == null) {
            SkillTreeSounds.refused();
            return;
        }
        camera.panTo(map.displayX(match), map.displayY(match));
        map.pulse(match);
    }

    private float searchBarLeft() {
        return panelPosition.getX() + AtlasTreeButton.searchBarLeft(panelPosition.getWidth(), SEARCH_WIDTH);
    }

    private float searchBarBottom() {
        return panelPosition.getY() + panelPosition.getHeight() - PANEL_MARGIN - CHROME_PAD - ChromeMetrics.CONTROL_HEIGHT;
    }

    private float searchBarOpacity() {
        return officerBoard.isShowing() ? 0f : 1f - Easing.smooth(focusLevel);
    }

    private boolean overSearchBar(float x, float y) {
        return searchBarOpacity() > 0f && searchBar.contains(searchBarLeft(), searchBarBottom(), x, y);
    }

    public static float sidePanelTop() {
        return PANEL_MARGIN + CHROME_PAD + ChromeMetrics.CONTROL_HEIGHT + BUTTON_GAP;
    }

    static float sidePanelHeight(PositionAPI position) {
        return position.getHeight() - sidePanelTop() - PANEL_MARGIN - CHROME_PAD;
    }

    static float chooseTop(PositionAPI position) {
        return position.getHeight() - PANEL_MARGIN - CHROME_PAD - CHOOSE_HEIGHT;
    }

    public boolean focusOn(AtlasCell cell) {
        if (map == null || focusedCell != null || !map.canFocus(cell)) {
            return false;
        }
        camera.centreOn(map.displayX(cell), map.displayY(cell));
        enterFocus(cell);
        return true;
    }

    public boolean centreOn(AtlasCell cell) {
        if (map == null || focusedCell != null) {
            return false;
        }
        camera.centreOn(map.displayX(cell), map.displayY(cell));
        AtlasCameraMemory.remember(Global.getSector(), camera.centreTreeX(), camera.centreTreeY());
        return true;
    }

    private void enterFocus(AtlasCell cell) {
        focusedCell = cell;
        focusing = true;
        tooltipSubject = null;
        searchBar.unfocus();
        gesture.clear();
        camera.stopMoving();
        map.pulse(cell);
        SkillTreeSounds.panelOpened();
        I18n.forGameText(() -> {
            addChooseButton(cell);
            openAnomalyPanel();
        });
    }

    private void openAnomalyPanel() {
        anomalyPanel = AtlasAnomalyPanel.open(panelRoot, PANEL_MARGIN + CHROME_PAD, sidePanelTop(), sidePanelHeight(panelRoot.getPosition()), map.state(), this::focusedAnomalies, () -> {
            anomalyPanel = null;
            if (!chartMode) {
                leaveFocus();
            }
        });
    }

    private void addChooseButton(AtlasCell cell) {
        PositionAPI position = panelRoot.getPosition();
        TooltipMakerAPI element = panelRoot.createUIElement(CHOOSE_WIDTH, CHOOSE_HEIGHT, false);
        element.setButtonFontOrbitron20Bold();
        chooseButton = element.addButton(Translation.text("chart.atlas.focus.chooseChart"), Control.FOCUS_SWITCH, CHOOSE_WIDTH, CHOOSE_HEIGHT, 0f);
        element.setButtonFontDefault();
        chooseButton.setEnabled(map.isReachable(cell));
        panelRoot.addUIElement(element).inTL((position.getWidth() - CHOOSE_WIDTH) / 2f, chooseTop(position));
        element.setOpacity(0f);
        chooseElement = element;
    }

    private void removeChooseButton() {
        if (chooseElement != null) {
            panelRoot.removeComponent(chooseElement);
            chooseElement = null;
            chooseButton = null;
        }
    }

    private void leaveFocus() {
        if (!focusing) {
            return;
        }
        focusing = false;
        if (chartMode) {
            chartParts.close();
            chartMode = false;
        }
        if (chooseButton != null) {
            chooseButton.setEnabled(false);
        }
        if (anomalyPanel != null) {
            anomalyPanel.close();
        }
    }

    private void enterChartMode() {
        if (!focusing || chartMode || focusedCell == null) {
            return;
        }
        if (!map.isReachable(focusedCell)) {
            SkillTreeSounds.refused();
            return;
        }
        chartMode = true;
        map.pulse(focusedCell);
        SkillTreeSounds.panelOpened();
        if (anomalyPanel != null) {
            anomalyPanel.close();
        }
        I18n.forGameText(() -> {
            chartParts.open(map, focusedCell);
            chooseButton.setText(Translation.text("chart.atlas.focus.viewAnomalies"));
            chooseButton.setEnabled(true);
        });
    }

    private void leaveChartMode() {
        if (!chartMode) {
            return;
        }
        chartParts.close();
        chartMode = false;
        SkillTreeSounds.panelOpened();
        I18n.forGameText(() -> {
            openAnomalyPanel();
            if (chooseButton != null) {
                chooseButton.setText(Translation.text("chart.atlas.focus.chooseChart"));
                chooseButton.setEnabled(map.isReachable(focusedCell));
            }
        });
    }

    private void leaveThroughChart(String message) {
        leaveMessage = message;
        close();
    }

    private void debugCompleted(AtlasCell cell) {
        map = map.rebuilt();
        treeButton.refresh(map.state());
        indexSearch();
        tooltipSubject = null;
        map.pulse(cell);
        leaveFocus();
        map.collapse(cell);
    }

    private AtlasAnomalyPanel.Listing focusedAnomalies() {
        if (focusedCell == null) {
            return new AtlasAnomalyPanel.Listing(List.of(), List.of());
        }
        List<AtlasAnomalyPanel.Entry> system = new ArrayList<>();
        List<String> present = AtlasAnomalies.effective(map.generator(), map.state(), focusedCell);
        for (String anomalyId : present) {
            system.add(new AtlasAnomalyPanel.Entry(AtlasNames.anomaly(anomalyId), ChartAnomalies.iconPath(anomalyId),
                    AtlasNodeText.anomalyBody(map.generator(), map.state(), focusedCell, anomalyId)));
        }
        AtlasOfficer officer = map.shownOfficerAt(focusedCell);
        if (officer != null) {
            String portraitPath = OfficerText.portraitPath(officer);
            system.add(new AtlasAnomalyPanel.Entry(OfficerText.title(officer), portraitPath == null ? "" : portraitPath, AtlasNodeText.officerBody(officer)));
        }
        List<AtlasAnomalyPanel.Entry> catalysts = new ArrayList<>();
        CraftingMaterials materials = CraftingMaterials.forPlayer(PlayerFleet.cargoOrNull());
        List<ActiveCatalysts.Planned> plan = ActiveCatalysts.plan(map.generator(), map.state(), focusedCell, materials::count);
        map.previewCatalysts(focusedCell, ActiveCatalysts.anomalyIds(plan));
        for (ActiveCatalysts.Planned planned : plan) {
            String anomalyId = planned.catalyst().anomalyId();
            if (present.contains(anomalyId)) {
                continue;
            }
            String refusal = planned.verdict().text(MaterialItems.displayName(planned.catalyst().itemId()), systemName(focusedCell));
            catalysts.add(new AtlasAnomalyPanel.Entry(AtlasNames.anomaly(anomalyId), planned.catalyst().iconPath(),
                    CatalystCargo.look(planned.catalyst().family()), AtlasNodeText.anomalyBody(anomalyId), refusal));
        }
        return new AtlasAnomalyPanel.Listing(system, catalysts);
    }

    private float focusCentreX() {
        return frame.innerLeft() + frame.innerWidth() / 2f;
    }

    private float focusCentreY() {
        return frame.innerBottom() + frame.innerHeight() / 2f;
    }

    private float focusReach() {
        return Math.min(frame.innerWidth() / 2f - BORDER_INSET, frame.innerHeight() / 2f);
    }

    private AtlasMapCanvas.Focus focus() {
        float level = Easing.smooth(focusLevel);
        float chart = Easing.smooth(chartLevel);
        if (chart <= 0f) {
            return new AtlasMapCanvas.Focus(focusCentreX(), focusCentreY(), focusReach(), level, AtlasSystemPreview.Spotlight.NONE);
        }
        BenchLayout layout = chartParts.layout();
        float chartX = panelPosition.getX() + layout.panel().left() + layout.socketX();
        float chartY = panelPosition.getY() + panelPosition.getHeight() - layout.panel().top() - layout.socketY();
        return new AtlasMapCanvas.Focus(Easing.lerp(focusCentreX(), chartX, chart), Easing.lerp(focusCentreY(), chartY, chart),
                focusReach(), level, new AtlasSystemPreview.Spotlight(chart, layout.socketRadius() * AtlasChartParts.STAR_SHARE));
    }

    private String systemName(AtlasCell cell) {
        return AtlasNodeText.title(map.generator(), cell);
    }

    private void showOverlay(boolean instantly) {
        map.scenery().borders().show(OVERLAY_SHOWN.get() == Overlay.FACTIONS, instantly);
        map.scenery().biomes().show(OVERLAY_SHOWN.get() == Overlay.BIOMES, instantly);
    }

    private void toggleOverlay(Overlay overlay, ButtonAPI pressed, ButtonAPI other) {
        OVERLAY_SHOWN.set(pressed.isChecked() ? overlay : Overlay.NONE);
        if (pressed.isChecked() && other != null) {
            other.setChecked(false);
        }
        showOverlay(false);
    }

    @Override
    public void positionChanged(PositionAPI position) {
        panelPosition = position;
        frame.place(position);
        officerBoard.positionChanged(position);
    }

    public Vector2f cellScreenCentre(AtlasCell cell) {
        if (map == null || panelPosition == null) {
            return null;
        }
        TreeViewport view = viewport();
        return new Vector2f(map.screenX(view, cell), map.screenY(view, cell));
    }

    public List<Vector2f> officerFaceScreenCentres() {
        return officerBoard.activeFaceCentres();
    }

    public List<Vector2f> battleMarkScreenCentres() {
        return officerBoard.battleMarkCentres();
    }

    private TreeViewport viewport() {
        return camera.viewport(panelPosition);
    }

    @Override
    public void buttonPressed(Object buttonId) {
        if (fade.handedOver()) {
            return;
        }
        if (buttonId == Control.OFFICERS) {
            toggleOfficers();
            return;
        }
        if (buttonId == Control.OFFICERS_REPLAY) {
            officerBoard.replay();
            return;
        }
        if (officerBoard.isOpen()) {
            officerBoard.close();
        }
        if (buttonId == Control.CLOSE) {
            closeByPlayer();
        } else if (buttonId == Control.BORDERS && bordersButton != null) {
            toggleOverlay(Overlay.FACTIONS, bordersButton, biomesButton);
        } else if (buttonId == Control.BIOMES && biomesButton != null) {
            toggleOverlay(Overlay.BIOMES, biomesButton, bordersButton);
        } else if (buttonId == Control.TREE && !focusing && !fade.closing() && !host.replacing()) {
            openAtlasTree();
        } else if (buttonId == Control.FOCUS_SWITCH && focusing) {
            if (chartMode) {
                leaveChartMode();
            } else {
                enterChartMode();
            }
        } else if (buttonId == Control.DEBUG_COMPLETE) {
            chartParts.runDebugAction();
        }
    }

    private void toggleOfficers() {
        if (officerBoard.isOpen()) {
            officerBoard.close();
            return;
        }
        if (focusing || fade.closing()) {
            return;
        }
        drag.release();
        hoveredCell = null;
        hoveredAnomaly = null;
        searchBar.unfocus();
        officerBoard.open(map);
    }

    private void openAtlasTree() {
        AtlasCameraMemory.remember(Global.getSector(), camera.centreTreeX(), camera.centreTreeY());
        officerBoard.close();
        officerTooltip.cleanup();
        fade.handOver();
        host.switchTo(AtlasTreeScreen::new);
    }

    private void closeByPlayer() {
        if (!host.replacing()) {
            close();
        }
    }

    private void close() {
        fade.close();
        officerBoard.close();
        officerTooltip.cleanup();
        leaveFocus();
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (panelPosition == null || map == null || fade.handedOver()) {
            return;
        }
        for (InputEventAPI event : events) {
            if (event.isConsumed()) {
                continue;
            }
            if (fade.closing()) {
                event.consume();
            } else if (officerBoard.isOpen()) {
                trackMouse(event);
                officerBoard.input(event, map);
            } else if (focusedCell != null) {
                focusInput(event);
            } else if (event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
                if (event.isKeyDownEvent() && !searchBar.escape()) {
                    closeByPlayer();
                }
                event.consume();
            } else if (event.isKeyboardEvent() && searchBar.handleKey(event)) {
                event.consume();
            } else if (event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_F2) {
                if (event.isKeyDownEvent() && hoveredAnomaly != null && hoveredAnomaly.isOfficer()) {
                    officerTooltip.openCodex(hoveredAnomaly.officer().recordId());
                }
                event.consume();
            } else if (event.isMouseEvent()) {
                mapInput(event);
            } else {
                event.consume();
            }
        }
    }

    private void trackMouse(InputEventAPI event) {
        if (event.isMouseMoveEvent()) {
            mouseX = event.getX();
            mouseY = event.getY();
        }
    }

    private void focusInput(InputEventAPI event) {
        trackMouse(event);
        if (event.isKeyDownEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE && focusing) {
            focusEscape();
        }
        event.consume();
    }

    private void focusEscape() {
        if (chartMode) {
            if (!chartParts.escape()) {
                leaveChartMode();
            }
        } else {
            leaveFocus();
        }
    }

    private void mapInput(InputEventAPI event) {
        float x = event.getX();
        float y = event.getY();
        if (event.isMouseMoveEvent()) {
            mouseX = x;
            mouseY = y;
            drag.pointerMoved(x, y, event.getDX(), event.getDY());
        } else if (event.isMouseDownEvent() && event.isLMBEvent()) {
            if (!searchBar.handleClick(searchBarLeft(), searchBarBottom(), x, y)) {
                pressMap(event, x, y);
            }
        } else if (event.isMouseUpEvent() && event.isLMBUpEvent()) {
            AtlasCell released = map.cellAt(viewport(), x, y);
            if (released != null && gesture.releasedOn(released)) {
                clicked(released);
            }
            drag.release();
        } else if (event.isMouseScrollEvent()) {
            camera.scrollAt(event.getEventValue() > 0, x, y, panelPosition);
        }
        event.consume();
    }

    private void pressMap(InputEventAPI event, float x, float y) {
        AtlasCell target = map.cellAt(viewport(), x, y);
        if (target != null) {
            gesture.pressTarget(null, target, x, y, event.isCtrlDown(), event.isShiftDown(), true);
        } else {
            drag.pressPan(null, x, y);
        }
    }

    private void clicked(AtlasCell cell) {
        if (map.canFocus(cell)) {
            enterFocus(cell);
        } else {
            SkillTreeSounds.refused();
        }
    }

    @Override
    public void advance(float amount) {
        if (panelRoot == null || map == null) {
            return;
        }
        boolean finishedClosing = fade.advance(amount);
        if (fade.fullyOpen()) {
            host.shown();
        }
        focusLevel = Easing.step(focusLevel, focusing, amount / FOCUS_SECONDS);
        chartLevel = Easing.step(chartLevel, chartMode, amount / FOCUS_SECONDS);
        if (!focusing && focusLevel <= 0f) {
            focusedCell = null;
            removeChooseButton();
        }
        if (chooseElement != null) {
            chooseElement.setOpacity(Easing.smooth(focusLevel));
        }
        if (finishedClosing) {
            AtlasCameraMemory.remember(Global.getSector(), camera.centreTreeX(), camera.centreTreeY());
            if (leaveMessage != null) {
                host.leave(leaveMessage);
            } else {
                host.close();
            }
            return;
        }
        starfield.advance(amount);
        focusStarscape.advance(amount);
        searchBar.advance(amount);
        map.advance(amount);
        camera.advanceZoom(amount);
        camera.advancePan(amount);
        advanceSpotlight(amount);
        officerBoard.advance(amount, mouseX, mouseY, focusLevel, focusing);
        treeButton.advance(amount, 1f - Easing.smooth(focusLevel), !focusing);
        if (panelPosition != null) {
            boolean hovering = focusedCell == null && !officerBoard.isShowing() && !camera.isDragging() && !overSearchBar(mouseX, mouseY);
            hoveredAnomaly = hovering ? map.anomalyAt(viewport(), mouseX, mouseY) : null;
            if (hoveredAnomaly == null || !hoveredAnomaly.isOfficer()) {
                officerTooltip.cleanup();
            }
            AtlasCell hovered = hovering && hoveredAnomaly == null ? map.cellAt(viewport(), mouseX, mouseY) : null;
            if (hovered != null && !hovered.equals(hoveredCell)) {
                map.pulse(hovered);
            }
            hoveredCell = hovered;
        }
    }

    private void advanceSpotlight(float amount) {
        spotlight.advance(amount, camera.isPanning());
    }

    private void renderSpotlight(float alpha) {
        AtlasCell cell = spotlight.cell();
        if (cell != null) {
            TreeViewport view = viewport();
            spotlight.render(map.screenX(view, cell), map.screenY(view, cell), map.footprint(view, cell), panelStyle.getAccentColor(), alpha);
        }
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (panelPosition == null || map == null) {
            return;
        }
        float alpha = fade.smoothLevel() * alphaMult;
        if (alpha <= 0f) {
            return;
        }
        frame.drawBackdrop(alpha, !host.replacing());
        try (GlScope clip = frame.clipContent()) {
            float level = focusedCell == null ? 0f : Easing.smooth(focusLevel);
            if (level < 1f) {
                starfield.render(panelPosition, camera.panX(), camera.panY(), search.backgroundAlpha() * alpha);
                map.render(viewport(), panelStyle.getAccentColor(), alpha, focusedCell);
                renderSpotlight(alpha);
            }
            if (focusedCell != null) {
                frame.fillInner(Color.BLACK, level * alpha);
                focusStarscape.renderInside(frame.contentLeft(), frame.innerBottom(), frame.contentWidth(), frame.innerHeight(), level * alpha);
                map.renderFocus(viewport(), focusedCell, focus(), alpha);
            }
        }
        treeButton.render(alpha);
        drawChrome(alpha);
        officerBoard.render(alpha, mouseX, mouseY, panelStyle.getAccentColor());
        if (hoveredAnomaly != null && hoveredAnomaly.isOfficer() && !gesture.isPanning()) {
            officerTooltip.show(hoveredAnomaly.officer());
            officerTooltip.draw(panelStyle.getAccentColor(), mouseX, mouseY, alpha);
        } else if (hoveredAnomaly != null && !gesture.isPanning()) {
            drawTooltip(hoveredAnomaly, this::writeAnomalyTooltip, alpha);
        } else if (hoveredCell != null && !gesture.isPanning()) {
            if (!hoveredCell.equals(tooltipSubject)) {
                tooltipSubject = hoveredCell;
                I18n.forGameText(this::writeSystemCard);
            }
            systemCard.draw(mouseX, mouseY, alpha);
        }
    }

    private void drawChrome(float alpha) {
        titleLabel.setAlpha(alpha).draw(frame.chromeLeft(), frame.chromeTop());
        float searchOpacity = searchBarOpacity();
        if (searchOpacity > 0f) {
            searchBar.render(searchBarLeft(), searchBarBottom(), searchOpacity * alpha);
        }
    }

    private void drawTooltip(Object subject, Runnable writer, float alpha) {
        if (!subject.equals(tooltipSubject)) {
            tooltipSubject = subject;
            I18n.forGameText(writer);
        }
        titleBodyTooltip.draw(panelStyle, mouseX, mouseY, alpha);
    }

    private void writeAnomalyTooltip() {
        titleBodyTooltip.write(AtlasNames.anomaly(hoveredAnomaly.anomalyId()),
                List.of(AtlasNodeText.anomalyBody(map.generator(), map.state(), hoveredAnomaly.cell(), hoveredAnomaly.anomalyId())));
    }

    private void writeSystemCard() {
        systemCard.write(AtlasNodeText.card(map.generator(), map.state(), hoveredCell, map.isReachable(hoveredCell)));
    }
}
