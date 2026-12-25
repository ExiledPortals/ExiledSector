package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.i18n.Translation;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.ShipLevelSystem;
import exiledsector.skills.progression.ShipOpBudget;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.ui.util.BorderedPanel;

final class SkillTreeChrome {

    static final float SHIP_CARD_FRAME_OUTSET = 8f;
    private static final int READOUT_ROWS = 3;
    private static final float TUTORIAL_BUTTON_GAP = 8f;
    private static final float DIMMED_SHIP_CARD_OPACITY = 0.3f;

    private final SkillTreeStatPanel statPanel;
    private final CanvasSearchBar searchBar;
    private final SkillTreeTemplateController templateUi;
    private final SocketPlacement socketPlacement;
    private final SchematicButtons schematicButtons;
    private final LinkedTreesBar linkedTrees;
    private final FleetMemberAPI member;
    private final SkillTreeReadoutBar ordnancePointsBar = new SkillTreeReadoutBar(SkillTreeChrome.class, 0, "ui.readout.opBar");
    private final SkillTreeLevelBar levelBar;
    private final SkillTreeReadoutBar nodesBar = new SkillTreeReadoutBar(SkillTreeChrome.class, 2, "ui.readout.nodesBar",
            "ui.readout.nodesBarPlanned");
    private final int maxAllocatedNodes = ShipLevelConfig.maxAllocatedNodes();
    private final SkillTreeInfoTooltipRenderer infoTooltipRenderer;
    private final String readoutTooltipTitle = Translation.text("ui.readout.title");
    private final String readoutTooltipBody;
    private final CanvasButton tutorialButton = new CanvasButton(Translation.text("ui.tutorial.replayButton"));
    private final String tutorialTooltipTitle = Translation.text("ui.tutorial.replayTitle");
    private final String tutorialTooltipBody = Translation.text("ui.tutorial.replayBody");
    private final Runnable tutorialReplay;
    private final ChromeVisibility visibility = new ChromeVisibility();
    private final float shipCardHeight;
    private ScreenRect shipCardFrame = ScreenRect.NONE;
    private float shipCardFrameCanvasX = Float.NaN;
    private float shipCardFrameCanvasY = Float.NaN;
    private UIComponentAPI shipCard;
    private float shipCardOpacity = 1f;

    SkillTreeChrome(FleetMemberAPI member, SkillTreePanelStyle panelStyle, SkillTreeStatPanel statPanel, CanvasSearchBar searchBar,
                    SkillTreeTemplateController templateUi, SocketPlacement socketPlacement, SchematicButtons schematicButtons,
                    LinkedTreesBar linkedTrees, float shipCardHeight, Runnable tutorialReplay) {
        this.member = member;
        this.tutorialReplay = tutorialReplay;
        this.statPanel = statPanel;
        this.searchBar = searchBar;
        this.templateUi = templateUi;
        this.socketPlacement = socketPlacement;
        this.schematicButtons = schematicButtons;
        this.linkedTrees = linkedTrees;
        this.levelBar = new SkillTreeLevelBar(member, 1);
        this.infoTooltipRenderer = new SkillTreeInfoTooltipRenderer(panelStyle);
        this.readoutTooltipBody = buildReadoutTooltipBody(member);
        this.shipCardHeight = shipCardHeight;
    }

    void setShipCard(UIComponentAPI component) {
        shipCard = component;
        shipCardOpacity = 1f;
    }

    void advanceVisibility(float amount, CanvasMode mode, float chromeAlpha, float treeAlpha) {
        visibility.advance(amount, mode, chromeAlpha, treeAlpha);
    }

    void advance(float amount, PositionAPI canvasPosition, CanvasMode mode, ShipOpBudget budget, float mouseX, float mouseY,
                 boolean mouseKnown, boolean shipCardDimmed) {
        layoutTutorialButton(canvasPosition, visibility.alpha(CanvasMode.Chrome.TUTORIAL_BUTTON) > 0f);
        boolean storageButtonShown = visibility.alpha(CanvasMode.Chrome.STORAGE_BUTTON) > 0f;
        socketPlacement.layoutButton(canvasPosition, shipCardFrame(canvasPosition), storageButtonShown);
        schematicButtons.layout(socketPlacement.buttonBounds(), visibility.alpha(CanvasMode.Chrome.SCHEMATIC_BUTTONS) > 0f, mouseX, mouseY);
        float linkedTreesAlpha = visibility.alpha(CanvasMode.Chrome.LINKED_TREES);
        linkedTrees.layout(canvasPosition, shipCardFrame(canvasPosition), linkedTreesAlpha > 0f, linkedTreesAlpha);
        if (!mode.enables(CanvasMode.Chrome.SEARCH)) {
            searchBar.unfocus();
        }
        setShipCardOpacity(mode == CanvasMode.MODAL ? 0f : shipCardDimmed ? DIMMED_SHIP_CARD_OPACITY : 1f);
        statPanel.setBottomClearance(mode.shows(CanvasMode.Chrome.TEMPLATE_BAR) ? templateUi.barStatusHeight() : 0f);
        boolean readoutsLive = mouseKnown && mode.enables(CanvasMode.Chrome.READOUTS);
        ordnancePointsBar.advance(amount, canvasPosition, budget.usedOp, budget.totalOp, mouseX, mouseY, readoutsLive);
        levelBar.advance(amount, canvasPosition, mouseX, mouseY, readoutsLive);
        nodesBar.setPlanned(templateUi.plannedNodeSlots());
        nodesBar.advance(amount, canvasPosition, ShipTrees.usedNodeSlots(ShipSkillDataManager.get(member.getId())), maxAllocatedNodes, mouseX,
                mouseY, readoutsLive);
    }

    private void layoutTutorialButton(PositionAPI canvasPosition, boolean shown) {
        if (!shown) {
            tutorialButton.hide();
            return;
        }
        ScreenRect readouts = SkillTreeReadoutBar.stackBounds(canvasPosition, READOUT_ROWS);
        float buttonSize = ChromeMetrics.CONTROL_HEIGHT;
        tutorialButton.place(readouts.right() + TUTORIAL_BUTTON_GAP, readouts.top() - buttonSize, buttonSize, buttonSize);
    }

    private void setShipCardOpacity(float opacity) {
        if (shipCard != null && opacity != shipCardOpacity) {
            shipCardOpacity = opacity;
            shipCard.setOpacity(opacity);
        }
    }

    boolean contains(PositionAPI canvasPosition, CanvasMode mode, float x, float y) {
        return (mode.shows(CanvasMode.Chrome.STATS_TOGGLE) && statPanel.contains(x, y))
                || ordnancePointsBar.isHovered(canvasPosition, x, y)
                || levelBar.isHovered(canvasPosition, x, y)
                || nodesBar.isHovered(canvasPosition, x, y)
                || (mode.shows(CanvasMode.Chrome.SEARCH) && searchBar.contains(canvasPosition, x, y))
                || (mode.shows(CanvasMode.Chrome.TUTORIAL_BUTTON) && tutorialButton.contains(x, y))
                || (mode.shows(CanvasMode.Chrome.TEMPLATE_BAR) && templateUi.barContains(x, y))
                || (mode.shows(CanvasMode.Chrome.STORAGE_BUTTON) && socketPlacement.buttonContains(x, y))
                || (mode.shows(CanvasMode.Chrome.SCHEMATIC_BUTTONS) && schematicButtons.contains(x, y))
                || (mode.shows(CanvasMode.Chrome.LINKED_TREES) && linkedTrees.contains(x, y))
                || socketPlacement.panelContains(x, y)
                || shipCardFrame(canvasPosition).contains(x, y);
    }

    boolean press(PositionAPI canvasPosition, CanvasMode mode, float x, float y) {
        templateUi.forgetBarPress();
        if (statsToggleLive(mode) && statPanel.isExpandHit(x, y)) {
            statPanel.toggleExpanded();
            return true;
        }
        if (statsToggleLive(mode) && statPanel.sheetContains(x, y)) {
            return true;
        }
        if (mode.enables(CanvasMode.Chrome.SEARCH) && searchBar.handleClick(canvasPosition, x, y)) {
            return true;
        }
        if (mode.enables(CanvasMode.Chrome.TUTORIAL_BUTTON) && tutorialButton.isClickable(x, y)) {
            tutorialReplay.run();
            return true;
        }
        if (mode.enables(CanvasMode.Chrome.STORAGE_BUTTON) && socketPlacement.isButtonClickable(x, y)) {
            socketPlacement.toggle(canvasPosition, shipCardFrame(canvasPosition));
            return true;
        }
        if (mode.enables(CanvasMode.Chrome.SCHEMATIC_BUTTONS) && schematicButtons.press(x, y)) {
            return true;
        }
        if (mode.enables(CanvasMode.Chrome.LINKED_TREES) && linkedTrees.press(x, y)) {
            return true;
        }
        if (mode.enables(CanvasMode.Chrome.TEMPLATE_BAR) && templateUi.handleLmbDown(x, y)) {
            return true;
        }
        if (statsToggleLive(mode) && statPanel.isToggleHit(x, y)) {
            statPanel.toggle();
            return true;
        }
        return contains(canvasPosition, mode, x, y);
    }

    boolean release(float x, float y) {
        return templateUi.handleLmbUp(x, y);
    }

    private boolean statsToggleLive(CanvasMode mode) {
        return mode.enables(CanvasMode.Chrome.STATS_TOGGLE);
    }

    void render(PositionAPI canvasPosition, CanvasMode mode, float mouseX, float mouseY, float alphaMult, float craftingBenchDim) {
        statPanel.render(canvasPosition, mouseX, mouseY, alphaMult, visibility.alpha(CanvasMode.Chrome.STATS_TOGGLE) * (1f - craftingBenchDim),
                statsToggleLive(mode));
        float readoutAlpha = alphaMult * visibility.alpha(CanvasMode.Chrome.READOUTS);
        ordnancePointsBar.render(canvasPosition, readoutAlpha, null);
        levelBar.render(canvasPosition, readoutAlpha);
        nodesBar.render(canvasPosition, readoutAlpha, null);
        float searchAlpha = visibility.alpha(CanvasMode.Chrome.SEARCH);
        if (searchAlpha > 0f) {
            searchBar.render(canvasPosition, alphaMult * searchAlpha);
        }
        tutorialButton.setEnabled(mode.enables(CanvasMode.Chrome.TUTORIAL_BUTTON));
        tutorialButton.render(mouseX, mouseY, alphaMult * visibility.alpha(CanvasMode.Chrome.TUTORIAL_BUTTON));
        float templateBarAlpha = visibility.alpha(CanvasMode.Chrome.TEMPLATE_BAR);
        if (templateBarAlpha > 0f) {
            templateUi.renderBar(canvasPosition, mouseX, mouseY, alphaMult * templateBarAlpha);
        }
        socketPlacement.renderButton(mouseX, mouseY, alphaMult * visibility.alpha(CanvasMode.Chrome.STORAGE_BUTTON),
                mode.enables(CanvasMode.Chrome.STORAGE_BUTTON));
        schematicButtons.renderButtons(mouseX, mouseY, alphaMult * visibility.alpha(CanvasMode.Chrome.SCHEMATIC_BUTTONS),
                mode.enables(CanvasMode.Chrome.SCHEMATIC_BUTTONS));
        linkedTrees.render(mouseX, mouseY, alphaMult * visibility.alpha(CanvasMode.Chrome.LINKED_TREES), mode.enables(CanvasMode.Chrome.LINKED_TREES));
        ScreenRect frame = shipCardFrame(canvasPosition);
        BorderedPanel.draw(frame, alphaMult);
        statPanel.renderSheet(canvasPosition, mouseX, mouseY, alphaMult * visibility.alpha(CanvasMode.Chrome.STATS_TOGGLE) * (1f - craftingBenchDim),
                statsToggleLive(mode));
    }

    ScreenRect tutorialButtonBounds() {
        return tutorialButton.bounds();
    }

    void renderTooltips(PositionAPI canvasPosition, CanvasMode mode, float mouseX, float mouseY, float alphaMult) {
        if (!mode.showsChromeTooltips()) {
            return;
        }
        if (statPanel.sheetContains(mouseX, mouseY)) {
            statPanel.renderTooltip(mouseX, mouseY, alphaMult);
            return;
        }
        if (mode.enables(CanvasMode.Chrome.READOUTS)
                && readoutHovered(canvasPosition, mouseX, mouseY)) {
            infoTooltipRenderer.render(readoutTooltipTitle, readoutTooltipBody, mouseX, mouseY, alphaMult);
        }
        if (mode.enables(CanvasMode.Chrome.TUTORIAL_BUTTON) && tutorialButton.contains(mouseX, mouseY)) {
            infoTooltipRenderer.render(tutorialTooltipTitle, tutorialTooltipBody, mouseX, mouseY, alphaMult);
        }
        SchematicButton hoveredSchematic = mode.enables(CanvasMode.Chrome.SCHEMATIC_BUTTONS) ? schematicButtons.hovered(mouseX, mouseY) : null;
        if (hoveredSchematic != null) {
            infoTooltipRenderer.render(hoveredSchematic.tooltipTitle(), hoveredSchematic.tooltipBody(), mouseX, mouseY, alphaMult);
        }
        if (mode.enables(CanvasMode.Chrome.LINKED_TREES) && !linkedTrees.isListOpen() && linkedTrees.hovered(mouseX, mouseY)) {
            infoTooltipRenderer.render(linkedTrees.tooltipTitle(), linkedTrees.tooltipBody(), mouseX, mouseY, alphaMult);
        }
        if (mode.enables(CanvasMode.Chrome.TEMPLATE_BAR)) {
            templateUi.renderBarTooltip(mouseX, mouseY, alphaMult);
        }
        statPanel.renderTooltip(mouseX, mouseY, alphaMult);
    }

    ScreenRect shipCardFrame(PositionAPI canvasPosition) {
        float canvasX = canvasPosition.getX();
        float canvasY = canvasPosition.getY();
        if (canvasX != shipCardFrameCanvasX || canvasY != shipCardFrameCanvasY) {
            shipCardFrameCanvasX = canvasX;
            shipCardFrameCanvasY = canvasY;
            shipCardFrame = new ScreenRect(canvasX + ChromeMetrics.EDGE_MARGIN - SHIP_CARD_FRAME_OUTSET,
                    canvasY + ChromeMetrics.EDGE_MARGIN - SHIP_CARD_FRAME_OUTSET,
                    SkillTreeRefitButton.SHIP_CARD_ICON_SIZE + SHIP_CARD_FRAME_OUTSET * 2f, shipCardHeight + SHIP_CARD_FRAME_OUTSET * 2f);
        }
        return shipCardFrame;
    }

    ScreenRect bottomLeftBounds(PositionAPI canvasPosition) {
        return shipCardFrame(canvasPosition).union(socketPlacement.buttonBounds()).union(schematicButtons.bounds()).union(linkedTrees.bounds());
    }

    ScreenRect readoutBounds(PositionAPI canvasPosition) {
        return SkillTreeReadoutBar.stackBounds(canvasPosition, READOUT_ROWS);
    }

    ScreenRect statPanelBounds() {
        return statPanel.focusBounds();
    }

    ScreenRect searchBarBounds(PositionAPI canvasPosition, CanvasMode mode) {
        return mode.shows(CanvasMode.Chrome.SEARCH) ? searchBar.bounds(canvasPosition) : null;
    }

    ScreenRect socketItemsBounds(CanvasMode mode) {
        ScreenRect bounds = mode.shows(CanvasMode.Chrome.STORAGE_BUTTON) ? socketPlacement.buttonBounds() : ScreenRect.NONE;
        return bounds.isEmpty() ? null : bounds;
    }

    ScreenRect templateBarBounds(CanvasMode mode) {
        return mode.shows(CanvasMode.Chrome.TEMPLATE_BAR) ? templateUi.barBounds() : null;
    }

    private boolean readoutHovered(PositionAPI canvasPosition, float x, float y) {
        return ordnancePointsBar.isHovered(canvasPosition, x, y) || levelBar.isHovered(canvasPosition, x, y) || nodesBar.isHovered(canvasPosition, x, y);
    }

    static float sidePanelTop() {
        return SkillTreeReadoutBar.stackHeight(READOUT_ROWS) + ChromeMetrics.EDGE_MARGIN;
    }

    private static String buildReadoutTooltipBody(FleetMemberAPI member) {
        int opCost = SkillNodeOpCost.perNode(member.getHullSpec());
        int maxNodes = ShipLevelConfig.maxAllocatedNodes();
        return Translation.msg("ui.readout.body").arg("opCost", opCost).arg("maxNodes", maxNodes)
                .arg("xpRules", xpRulesText()).text();
    }

    static String xpRulesText() {
        int lossPercent = Math.round(ShipLevelConfig.xpLossMultiplier() * 100f);
        float maxMultiplier = ShipLevelSystem.difficultyMultiplier(FleetEncounterContext.MAX_XP_MULT,
                ShipLevelConfig.xpDifficultyStrength(), ShipLevelConfig.xpDifficultyMaxMultiplier());
        int maxBonus = Math.round((maxMultiplier - 1f) * 100f);
        if (maxBonus < 1) {
            return Translation.msg("ui.readout.xp").arg("lossPercent", lossPercent).text();
        }
        return Translation.msg("ui.readout.xpWithDifficulty").arg("lossPercent", lossPercent).arg("maxBonus", maxBonus).text();
    }
}
