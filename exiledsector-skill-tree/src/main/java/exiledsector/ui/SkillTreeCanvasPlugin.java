package exiledsector.ui;

import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.Easing;
import exiledsector.effectsource.OpReserveParity;
import exiledsector.i18n.Translation;
import exiledsector.effectsource.phantom.PhantomConflictWatch;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.items.Item;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.items.doctrine.DoctrineLayer;
import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.link.TreeLinks;
import exiledsector.ui.decoration.AbyssDarknessRenderer;
import exiledsector.ui.decoration.DecorationScene;
import exiledsector.ui.decoration.AiSubsystemOrbit;
import exiledsector.ui.decoration.ShipTreeDecorations;
import exiledsector.ui.decoration.SkillTreeFleetRenderer;
import exiledsector.ui.decoration.StarfieldRenderer;
import exiledsector.ui.decoration.TreeDecorations;
import exiledsector.ui.hyperspace.HyperspaceCamera;
import exiledsector.ui.hyperspace.HyperspaceMode;
import exiledsector.ui.codex.ItemCodex;
import exiledsector.ui.node.AnchorFan;
import exiledsector.ui.node.DoctrineColors;
import exiledsector.ui.infestation.InfestationEffects;
import exiledsector.ui.infestation.InfestedDoctrine;
import exiledsector.ui.node.NodeRadiusRingRenderer;
import exiledsector.ui.node.NodeSearch;
import exiledsector.ui.node.SkillTreeNodeDrawer;
import exiledsector.ui.node.TreeAllocationSession;
import exiledsector.ui.perf.ScreenPerformance;
import exiledsector.ui.refit.RefitButtonColumn;
import exiledsector.ui.refit.RefitFleetList;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialOverlay;
import exiledsector.ui.tutorial.TutorialsSeen;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.tooltip.TooltipExpansion;
import lunalib.lunaRefit.BaseRefitButton;
import org.lwjgl.input.Keyboard;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class SkillTreeCanvasPlugin extends BaseCustomUIPanelPlugin implements ZoomableScreen {

    private static final float CRAFTING_BENCH_DIM_SECONDS = 0.25f;
    private static final float CRAFTING_BENCH_DIM_ALPHA = 0.45f;
    private static final float POINTER_OUT_OF_REACH = -100_000f;
    private static final float OVER_RESERVED_GAP = 12f;
    private static final float OVER_RESERVED_MAX_TEXT_WIDTH = 620f;
    private static final float OVER_RESERVED_WIDTH_SHARE = 0.45f;

    private final StarfieldRenderer starfieldRenderer;
    private final AbyssDarknessRenderer abyssDarkness = AbyssDarknessRenderer.forActiveTree();
    private final TreeDecorations decorations;
    private final ExoshipView exoshipView = new ExoshipView();
    private final AiSubsystemOrbit aiSubsystemOrbit = AiSubsystemOrbit.atRandomPoint(new Random());
    private final AiSubsystemView aiSubsystemView = new AiSubsystemView(aiSubsystemOrbit);
    private final SkillTreeFleetRenderer fleetRenderer;
    private final NodeRadiusRingRenderer radiusRingRenderer = new NodeRadiusRingRenderer();
    private final InfestationEffects infestationEffects = new InfestationEffects();
    private DoctrineLayer shownInfestationLayer;
    private InfestedDoctrine shownInfestation;
    private final OverReservedBanner overReservedBanner = new OverReservedBanner(new OverReservedPlacement());
    private final FleetMemberAPI member;
    private final ShipVariantAPI variant;
    private final TreeAllocationSession treeSession;
    private final SkillTreeNodeDrawer nodeDrawer;
    private final SkillTreeStatPanel statPanel;
    private final NodeSearch nodeSearch;
    private final CanvasSearchBar searchBar;
    private final SkillTreeTemplateController templateUi;
    private final TreeCamera camera = new TreeCamera();
    private final HyperspaceMode hyperspaceMode;
    private final SocketPlacement socketPlacement;
    private final VolumeCompass volumeCompass;
    private final SchematicButtons schematicButtons;
    private final LinkedTreesBar linkedTrees;
    private final SkillTreeChrome chrome;
    private final CanvasDrag<CanvasMode> drag = new CanvasDrag<>(camera);
    private final PointerGesture<CanvasMode> gesture = drag.gesture();
    private final TreeCameraMemory.View cameraMemory;
    private final FleetShipList shipList;
    private final Consumer<FleetMemberAPI> shipSwitcher;
    private final ModularShip modularShip;
    private final ShipPartsDisplay shipParts;
    private final Predicate<String> partSwitcher;
    private final int openedStatsRevision;
    private final BaseRefitButton refitButton;
    private final TutorialOverlay tutorial = new TutorialOverlay(TutorialsSeen.standard(), this::tutorialFocusHeld);
    private final SkillTreeTutorial skillTreeTutorial;
    private final SocketTutorial socketTutorial;
    private boolean tutorialTriggerChecked;
    private boolean renderedOnce;

    private PositionAPI canvasPosition;
    private float mouseX = 0f;
    private float mouseY = 0f;
    private boolean mouseKnown = false;
    private float craftingBenchDimProgress;
    private boolean hoverRingShown;

    public SkillTreeCanvasPlugin(FleetMemberAPI member, ShipVariantAPI variant, float shipCardHeight, BaseRefitButton refitButton,
                                 CustomPanelAPI hostPanel, Consumer<FleetMemberAPI> shipSwitcher, ModularShip modularShip,
                                 Predicate<String> partSwitcher) {
        ScreenPerformance.phase("ship sync", () -> {
            OpReserveParity.warnIfOutOfSync(member, variant, "before the skill tree re-synced it");
            PhantomConflictWatch.applyPendingReverts(member.getId());
            if (ShipTreeSync.memberChanged(member, variant) && refitButton != null) {
                refitButton.refreshVariant();
            }
            SocketCustody.reconcile();
        });
        this.member = member;
        this.variant = variant;
        this.modularShip = modularShip;
        this.partSwitcher = partSwitcher;
        FleetMemberAPI fleetShip = modularShip != null ? modularShip.parentMember() : member;
        SkillTreePanelStyle panelStyle = new SkillTreePanelStyle();
        this.starfieldRenderer = ScreenPerformance.phase("starfield", () -> new StarfieldRenderer(panelStyle));
        this.fleetRenderer = ScreenPerformance.phase("fleet", () -> SkillTreeFleetRenderer.forPlayerFleet(fleetShip.getId()));
        ScreenPerformance.phase("exoship", () -> exoshipView.setPlayerShip(fleetShip));
        this.shipParts = ScreenPerformance.phase("ship parts", () -> ShipPartsDisplay.of(modularShip, member));
        NodeSearch shipNodeSearch = new NodeSearch(member.getHullSpec().getHullSize());
        this.nodeSearch = shipNodeSearch;
        this.searchBar = new CanvasSearchBar(nodeSearch, Translation.text("ui.search.placeholder"), this::jumpToNextSearchMatch);
        TreeAllocationSession session = ScreenPerformance.phase("tree session",
                () -> new TreeAllocationSession(member, variant, refitButton, shipNodeSearch));
        this.treeSession = session;
        session.integration().onAiSubsystemIntegrated(this::enterAiSubsystemViewIfOutside);
        this.volumeCompass = new VolumeCompass(session);
        this.decorations = ScreenPerformance.phase("decorations",
                () -> ShipTreeDecorations.forActiveTree(session::isLocked, session::isConcealed, aiSubsystemOrbit));
        this.nodeDrawer = ScreenPerformance.phase("node drawer", () -> SkillTreeNodeDrawer.attachedTo(session, member, panelStyle, shipNodeSearch));
        this.templateUi = ScreenPerformance.phase("templates", () -> new SkillTreeTemplateController(member, session, panelStyle));
        SkillTreeStatPanel shipStatPanel = ScreenPerformance.phase("stat panel", () -> new SkillTreeStatPanel(member, variant, panelStyle));
        this.statPanel = shipStatPanel;
        this.hyperspaceMode = ShipHyperspace.mode(camera, statPanel, treeSession);
        this.socketPlacement = new SocketPlacement(hostPanel, treeSession, nodeSearch, searchBar, panelStyle);
        this.schematicButtons = new SchematicButtons(new LogisticsSlots(member.getId()),
                new IntegrationResetButton(member.getId(), treeSession.integration()::refreshAfterReset));
        this.linkedTrees = new LinkedTreesBar(hostPanel, member, shipCardHeight);
        this.chrome = ScreenPerformance.phase("chrome", () -> new SkillTreeChrome(member, panelStyle, shipStatPanel, searchBar, templateUi,
                socketPlacement, schematicButtons, linkedTrees, shipCardHeight, this::replayTutorial));
        this.shipList = new FleetShipList(hostPanel, shipCardHeight, this::switchToShip, modularShip != null && !modularShip.isParent(member));
        this.shipSwitcher = shipSwitcher;
        this.openedStatsRevision = treeSession.statsRevision();
        this.refitButton = refitButton;
        TutorialScreen tutorialScreen = new TutorialScreen();
        this.skillTreeTutorial = new SkillTreeTutorial(member.getId(), tutorialScreen, treeSession, chrome, statPanel);
        this.socketTutorial = new SocketTutorial(member.getId(), tutorialScreen, treeSession, chrome);

        this.cameraMemory = TreeCameraMemory.forShip(member.getId());
        SkillNode startingRoot = treeSession.getStartingRoot();
        if (startingRoot != null && cameraMemory.isSaved()) {
            camera.jumpTo(cameraMemory.camera());
        } else if (startingRoot != null) {
            camera.jumpZoomTo(SmoothZoom.MIN_ZOOM);
            camera.centreOn(startingRoot.getOffsetX(), startingRoot.getOffsetY());
        }
    }

    public TreeAllocationSession treeSession() {
        return treeSession;
    }

    public Vector2f nodeScreenCentre(SkillNode node) {
        return nodeDrawer.screenCentre(layers(), node);
    }

    public Vector2f tutorialControlScreenCentre(String control) {
        ScreenRect bounds = switch (control) {
            case "next" -> tutorial.nextButtonBounds();
            case "skip" -> tutorial.skipButtonBounds();
            case "replay" -> chrome.tutorialButtonBounds();
            default -> ScreenRect.NONE;
        };
        return bounds.isEmpty() ? null : new Vector2f(bounds.centreX(), bounds.centreY());
    }

    public Vector2f anchorFanSlotScreenCentre(String anchorDefinitionId) {
        return canvasPosition == null ? null : socketPlacement.fanSlotCentre(layers(), anchorDefinitionId);
    }

    public Vector2f hyperspaceVolumeScreenCentre(String volume) {
        return hyperspaceMode.anchorScreenCentre(volume, canvasPosition);
    }

    @Override
    public CanvasCamera camera() {
        return camera;
    }

    @Override
    public void positionChanged(PositionAPI canvasPosition) {
        this.canvasPosition = canvasPosition;
        tutorial.refocus();
    }

    void setShipCard(UIComponentAPI component) {
        chrome.setShipCard(component);
    }

    HyperspaceCamera rememberedCamera() {
        return cameraMemory.isSaved() ? cameraMemory.camera() : null;
    }

    void carryCamera(HyperspaceCamera carried) {
        if (carried != null && treeSession.getStartingRoot() != null) {
            camera.jumpTo(carried);
        }
    }

    ModularShip modularShip() {
        return modularShip;
    }

    boolean shipPartsExpanded() {
        return shipParts != null && shipParts.isExpanded();
    }

    void carryShipPartsExpanded(boolean expanded) {
        if (expanded && shipParts != null) {
            shipParts.startExpanded();
        }
    }

    boolean editedModuleTree() {
        return modularShip != null && !modularShip.isParent(member) && treeSession.statsRevision() != openedStatsRevision;
    }

    void closed() {
        if (shipParts != null) {
            shipParts.dispose();
        }
        overReservedBanner.dispose();
        linkedTrees.dispose();
    }

    private void switchToShip(FleetMemberAPI target) {
        if (modularShip != null && modularShip.isParent(target) && !modularShip.isParent(member) && partSwitcher.test(null)) {
            return;
        }
        shipSwitcher.accept(target);
    }

    boolean shipListAvailable() {
        return canvasPosition != null && mode().switchesShips() && !tutorial.isRunning();
    }

    void toggleShipList() {
        if (shipList.isOpen()) {
            shipList.close();
            return;
        }
        if (!shipListAvailable()) {
            return;
        }
        collapseShipParts();
        socketPlacement.dismiss();
        linkedTrees.closeList();
        treeSession.closeChoicePicker();
        searchBar.unfocus();
        ScreenRect cardFrame = chrome.shipCardFrame(canvasPosition);
        float listLeft = cardFrame.left() - canvasPosition.getX();
        float listBottom = cardFrame.bottom() + cardFrame.height() - canvasPosition.getY() + FleetShipList.CARD_GAP;
        float listTop = canvasPosition.getHeight() - SkillTreeChrome.sidePanelTop();
        shipList.open(listLeft, listBottom, listTop - listBottom);
    }

    private CanvasMode mode() {
        return CanvasMode.resolve(treeSession.isStartingRootInputLocked(), templateUi.isModalOpen() || schematicButtons.isDialogBlocking(),
                socketPlacement.isCraftingBenchOpen(),
                hyperspaceMode.isActive(), exoshipView.isActive(), aiSubsystemView.isActive());
    }

    @Override
    public void advance(float amount) {
        if (canvasPosition == null) return;

        camera.advanceZoom(amount);
        hyperspaceMode.advance(amount);
        camera.advancePan(amount);
        searchBar.advance(amount);
        starfieldRenderer.advance(amount);
        decorations.advance(amount);
        if (camera.isFollowing() && hyperspaceMode.isActive()) {
            stopFollowing();
        }
        fleetRenderer.advance(amount);
        exoshipView.setBoardable(!treeSession.isHidden(exoshipView.exoshipNode()));
        exoshipView.advance(amount, exoshipView.isAvailable() && treeSession.isAllocated(exoshipView.exoshipNode()));
        if (exoshipView.isActive()) {
            camera.follow(exoshipView.focusX(), exoshipView.focusY(), amount);
        }
        if (aiSubsystemView.isAvailable()) {
            SkillNode integrationNode = aiSubsystemView.integrationNode();
            aiSubsystemView.setIntegration(treeSession.isAllocated(integrationNode), treeSession.integration().progressFor(integrationNode));
        }
        aiSubsystemView.advance(amount, treeSession.selectedAiSubsystem());
        if (aiSubsystemView.isActive()) {
            camera.follow(aiSubsystemView.focusX(), aiSubsystemView.focusY(), amount);
        }
        boolean followingStartingRoot = treeSession.isStartingRootMoving();
        camera.beginStartingRootFollow(treeSession);
        treeSession.advance(amount);
        nodeDrawer.advance(amount);
        refreshSocketedRadiusRing();
        radiusRingRenderer.advance(amount);
        infestationEffects.advance(amount);
        camera.applyStartingRootFollow(treeSession, followingStartingRoot);
        CanvasMode mode = mode();
        dropStaleGesture(mode);
        volumeCompass.advance(amount, volumeCompassWanted(mode), canvasPosition, viewport(),
                (centreX, centreY, iconRadius) -> blocksVolumeCompassIcon(mode, centreX, centreY, iconRadius));
        if (keyboardPans(mode) && !tutorial.isRunning()) {
            KeyboardPan.advance(camera, amount);
        }
        if (!mode.switchesShips()) {
            shipList.close();
        }
        if (!mode.enables(CanvasMode.Chrome.LINKED_TREES)) {
            linkedTrees.closeList();
        }
        templateUi.advance(amount, canvasPosition, mode.enables(CanvasMode.Chrome.TEMPLATE_BAR));
        schematicButtons.advance(amount);
        socketPlacement.advance(amount, mode.closesStorage());
        statPanel.refresh(treeSession.budget(), treeSession.statsRevision());
        overReservedBanner.update(amount, treeSession.takeReservationRefusal(), treeSession.statsRevision(), member, variant);
        statPanel.advance(amount);
        nodeSearch.setStatFocus(statPanel.hoveredNodeIds());
        chrome.advanceVisibility(amount, mode, hyperspaceMode.chromeAlpha(), hyperspaceMode.treeAlpha());
        chrome.advance(amount, canvasPosition, mode, treeSession.budget(), mouseX, mouseY, pointerLive(),
                tutorial.isRunning() && !tutorial.highlights(chrome.shipCardFrame(canvasPosition)));
        nodeSearch.setLogisticsFocus(pointerLive() && schematicButtons.hovered(mouseX, mouseY) instanceof LogisticsSlots);
        advanceShipParts(amount, mode);
        float dimStep = amount / CRAFTING_BENCH_DIM_SECONDS;
        craftingBenchDimProgress = Easing.step(craftingBenchDimProgress, socketPlacement.isCraftingBenchOpen(), dimStep);
        rememberCamera(mode);
        advanceTutorial(amount, mode);
    }

    private void advanceShipParts(float amount, CanvasMode mode) {
        if (shipParts == null) {
            return;
        }
        boolean shown = (mode == CanvasMode.TREE || mode == CanvasMode.ROOT_CHOICE) && !tutorial.isRunning();
        boolean pointerOnParts = pointerLive() && !chrome.contains(canvasPosition, mode, mouseX, mouseY) && !shipList.contains(mouseX, mouseY);
        shipParts.advance(amount, shown, canvasPosition, chrome.bottomLeftBounds(canvasPosition), chrome.templateBarBounds(mode), pointerOnParts,
                mouseX, mouseY);
    }

    private boolean shipPartsBlock(float x, float y) {
        return shipParts != null && shipParts.blocksPointer(x, y);
    }

    private ShipPartsDisplay.Target shipPartAt(float x, float y) {
        return shipParts == null ? null : shipParts.targetAt(x, y);
    }

    private void collapseShipParts() {
        if (shipParts != null) {
            shipParts.collapse();
        }
    }

    private boolean pressShipParts(CanvasMode mode, float x, float y, boolean chromeTookPress) {
        ShipPartsDisplay.Target target = chromeTookPress ? null : shipPartAt(x, y);
        if (target != null) {
            gesture.pressTarget(mode, target, x, y, false, false, false);
            return true;
        }
        return shipParts != null && shipParts.collapse() && !chromeTookPress;
    }

    private boolean releaseShipParts(float x, float y) {
        ShipPartsDisplay.Target target = shipPartAt(x, y);
        if (target == null || !gesture.releasedOn(target)) {
            return false;
        }
        gesture.clear();
        switch (shipParts.click(target)) {
            case EXPAND -> {
                shipList.close();
                treeSession.closeChoicePicker();
                searchBar.unfocus();
                SkillTreeSounds.play("ui_button_pressed");
            }
            case COLLAPSE -> SkillTreeSounds.play("ui_button_pressed");
            case REFUSE -> SkillTreeSounds.play("ui_button_disabled_pressed");
            case SWAP -> SkillTreeSounds.play(partSwitcher.test(shipParts.slotOf(target)) ? "ui_button_pressed" : "ui_button_disabled_pressed");
        }
        return true;
    }

    private void advanceTutorial(float amount, CanvasMode mode) {
        tutorial.advance(amount);
        if (tutorial.isRunning() && mode != CanvasMode.TREE && mode != CanvasMode.HYPERSPACE) {
            tutorial.stop();
        }
        if (!tutorialTriggerChecked && renderedOnce && mode == CanvasMode.TREE && nodeDrawer.isRootSettled()) {
            tutorialTriggerChecked = true;
            Tutorial firstTutorial = skillTreeTutorial.build();
            if (tutorial.shouldShow(firstTutorial)) {
                startTutorial(firstTutorial, null);
            } else if (socketPlacement.hasSocketItems()) {
                Tutorial socketsTutorial = socketTutorial.build();
                if (tutorial.shouldShow(socketsTutorial)) {
                    startTutorial(socketsTutorial, socketTutorial::ended);
                }
            }
        }
    }

    private boolean tutorialFocusHeld() {
        return camera.isPanning() || camera.isDragging() || hyperspaceMode.isMoving();
    }

    private void replayTutorial() {
        if (treeSession.getStartingRoot() != null && !tutorial.isRunning()) {
            tutorialTriggerChecked = true;
            startTutorial(skillTreeTutorial.build(), null);
        }
    }

    private void startTutorial(Tutorial shown, Runnable ended) {
        drag.release();
        gesture.clear();
        treeSession.integration().cancel();
        treeSession.closeChoicePicker();
        socketPlacement.dismiss();
        searchBar.unfocus();
        shipList.close();
        linkedTrees.closeList();
        collapseShipParts();
        tutorial.start(shown, ended);
    }

    private boolean pointerLive() {
        return mouseKnown && tutorial.pointerReaches(mouseX, mouseY);
    }

    private boolean volumeCompassWanted(CanvasMode mode) {
        return mode.showsVolumeCompass() && !tutorial.isRunning() && !treeSession.isChoicePickerOpen() && socketPlacement.placingItem() == null
                && !socketPlacement.isFanOpen() && VolumeCompass.altHeld();
    }

    private boolean blocksVolumeCompassIcon(CanvasMode mode, float centreX, float centreY, float iconRadius) {
        for (int corner = 0; corner < 4; corner++) {
            float x = centreX + (corner % 2 == 0 ? -iconRadius : iconRadius);
            float y = centreY + (corner < 2 ? -iconRadius : iconRadius);
            if (uiCovers(mode, x, y)) {
                return true;
            }
        }
        return uiCovers(mode, centreX, centreY);
    }

    private boolean uiCovers(CanvasMode mode, float x, float y) {
        return chrome.contains(canvasPosition, mode, x, y) || shipList.contains(x, y) || shipPartsBlock(x, y);
    }

    private boolean keyboardPans(CanvasMode mode) {
        if (searchBar.isFocused() || socketPlacement.isTyping()) {
            return false;
        }
        return switch (mode) {
            case TREE, EXOSHIP_VIEW, AI_SUBSYSTEM_VIEW -> true;
            case HYPERSPACE -> hyperspaceMode.isOnMap();
            case ROOT_CHOICE, MODAL, CRAFTING_BENCH -> false;
        };
    }

    private void rememberCamera(CanvasMode mode) {
        if (mode == CanvasMode.TREE && treeSession.getStartingRoot() != null) {
            cameraMemory.save(camera.centreTreeX(), camera.centreTreeY(), camera.zoom());
        }
    }

    private void dropStaleGesture(CanvasMode mode) {
        if (drag.dropIfStaleIn(mode)) {
            treeSession.integration().cancel();
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (canvasPosition == null) return;

        for (InputEventAPI event : events) {
            if (!event.isConsumed() && tutorial.passes(event)) {
                handleEvent(event);
            }
        }
    }

    private void handleEvent(InputEventAPI event) {
        CanvasMode mode = mode();
        dropStaleGesture(mode);
        if (event.isMouseMoveEvent()) {
            handleMouseMove(event);
        } else if (event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
            handleEscapeKey(event, mode);
        } else if (event.isKeyDownEvent() && event.getEventValue() == Keyboard.KEY_F2 && openHoveredItemCodex(mode)) {
            event.consume();
        } else if (isOpenShortcut(event) && closesOnOpenShortcut(mode)) {
            refitButton.closePanel();
            event.consume();
        } else if (event.isKeyDownEvent() && cycleShip(ShipCycle.actionFor(event.getEventValue()), mode)) {
            event.consume();
        } else if (mode != CanvasMode.MODAL && TooltipExpansion.isToggle(event)) {
            TooltipExpansion.toggle();
            event.consume();
        } else if (pressesOverReservedBanner(event, mode)) {
            event.consume();
        } else {
            switch (mode) {
                case ROOT_CHOICE -> handleRootChoiceEvent(event, mode);
                case MODAL -> handleModalEvent(event);
                case CRAFTING_BENCH -> handleCraftingBenchEvent(event, mode);
                case HYPERSPACE -> hyperspaceMode.handleEvent(event, canvasPosition,
                        event.isLMBDownEvent() && chrome.contains(canvasPosition, mode, event.getX(), event.getY()));
                case EXOSHIP_VIEW, AI_SUBSYSTEM_VIEW, TREE -> handleTreeEvent(event, mode);
            }
        }
    }

    private static boolean isOpenShortcut(InputEventAPI event) {
        RefitButtonColumn.ButtonSpec button = SkillTreeRefitButton.COLUMN_BUTTON;
        return event.isKeyDownEvent() && button.wanted().getAsBoolean() && event.getEventValue() == button.hotkey().getAsInt();
    }

    private boolean closesOnOpenShortcut(CanvasMode mode) {
        if (refitButton == null || searchBar.isFocused() || socketPlacement.isEngaged()) {
            return false;
        }
        return switch (mode) {
            case TREE, EXOSHIP_VIEW, AI_SUBSYSTEM_VIEW, HYPERSPACE, ROOT_CHOICE -> true;
            case MODAL, CRAFTING_BENCH -> false;
        };
    }

    private boolean cycleShip(ShipCycle.Action action, CanvasMode mode) {
        if (action == null || !mode.switchesShips() || searchBar.isFocused() || socketPlacement.isEngaged()) {
            return false;
        }
        FleetMemberAPI target = ShipCycle.target(RefitFleetList.read(), action,
                member -> SkillTreeRefitButton.treeOpen(member, member.getVariant()) && TreeLinks.activeParentId(member.getId()) == null,
                UnusedPointsBadge::hasUnusedPoints);
        if (target == null) {
            SkillTreeSounds.play("ui_button_disabled_pressed");
            return true;
        }
        shipList.close();
        SkillTreeSounds.play("ui_button_pressed");
        shipSwitcher.accept(target);
        return true;
    }

    private boolean openHoveredItemCodex(CanvasMode mode) {
        if (!mouseKnown || !mode.hoversTree() || treeSession.isChoicePickerOpen() || socketPlacement.isEngaged()
                || chrome.contains(canvasPosition, mode, mouseX, mouseY) || shipPartsBlock(mouseX, mouseY)) {
            return false;
        }
        Item socketed = treeSession.sockets().socketedItem(nodeDrawer.findNodeAt(layers(), mouseX, mouseY));
        return socketed != null && ItemCodex.open(socketed.definitionId());
    }

    private void handleEscapeKey(InputEventAPI event, CanvasMode mode) {
        if (event.isKeyDownEvent() && !escapeTopmost(mode) && refitButton != null) {
            refitButton.closePanel();
        }
        event.consume();
    }

    private boolean escapeTopmost(CanvasMode mode) {
        if (shipList.isOpen()) {
            shipList.close();
            return true;
        }
        if (linkedTrees.isListOpen()) {
            linkedTrees.closeList();
            return true;
        }
        if (shipParts != null && shipParts.collapse()) {
            return true;
        }
        if (performEscapeAction(mode)) {
            return true;
        }
        if (mode == CanvasMode.MODAL) {
            escapeModal();
            return true;
        }
        if (statPanel.collapse()) {
            return true;
        }
        return (mode == CanvasMode.TREE || mode.followsAView()) && searchBar.escape();
    }

    private void escapeModal() {
        if (schematicButtons.isDialogBlocking()) {
            schematicButtons.escape();
        } else {
            templateUi.escape();
        }
    }

    private boolean performEscapeAction(CanvasMode mode) {
        EscapeAction action = EscapeAction.resolve(mode, socketPlacement.isEngaged(), treeSession.isChoicePickerOpen(),
                templateUi.isPlanning() && !searchBar.isFocused());
        switch (action) {
            case NONE -> {
                return false;
            }
            case SOCKET_PLACEMENT -> socketPlacement.escape();
            case CLOSE_CHOICE_PICKER -> treeSession.closeChoicePicker();
            case STOP_FOLLOWING -> stopFollowing();
            case EXIT_TEMPLATE_MODE -> templateUi.exitTemplateMode();
        }
        return true;
    }

    private void handleMouseMove(InputEventAPI event) {
        mouseX = event.getX();
        mouseY = event.getY();
        mouseKnown = true;
        CanvasDrag.Move move = drag.pointerMoved(mouseX, mouseY, event.getDX(), event.getDY());
        if (move == CanvasDrag.Move.STARTED_PANNING) {
            treeSession.integration().cancel();
        }
        if (move != CanvasDrag.Move.NONE) {
            event.consume();
        }
    }

    private void handleRootChoiceEvent(InputEventAPI event, CanvasMode mode) {
        if (event.isLMBDownEvent() && canvasPosition.containsEvent(event)) {
            treeSession.hurryStartingRootFlight();
            boolean chromePressed = chrome.press(canvasPosition, mode, event.getX(), event.getY());
            if (!pressShipParts(mode, event.getX(), event.getY(), chromePressed) && !chromePressed) {
                pressTarget(mode, nodeDrawer.findNodeAt(layers(), event.getX(), event.getY()), event, false);
            }
            event.consume();
        } else if (event.isLMBUpEvent() && gesture.isActive() && releaseShipParts(event.getX(), event.getY())) {
            event.consume();
        } else if (event.isLMBUpEvent() && gesture.isActive()) {
            SkillNode released = nodeDrawer.findNodeAt(layers(), event.getX(), event.getY());
            if (gesture.releasedOn(released)) {
                treeSession.chooseStartingRoot(released);
            }
            gesture.clear();
            event.consume();
        } else if (event.isMouseScrollEvent() && canvasPosition.containsEvent(event)) {
            statPanel.handleScroll(event.getX(), event.getY(), event.getEventValue());
            event.consume();
        }
    }

    private void handleModalEvent(InputEventAPI event) {
        if (schematicButtons.isDialogBlocking()) {
            schematicButtons.handleModalEvent(event);
        } else if (event.isLMBDownEvent()) {
            templateUi.handleLmbDown(event.getX(), event.getY());
        } else if (event.isLMBUpEvent()) {
            templateUi.handleLmbUp(event.getX(), event.getY());
        } else if (event.isMouseScrollEvent()) {
            templateUi.handleScroll(event);
        } else if (event.isKeyboardEvent()) {
            templateUi.handleKey(event);
        }
        event.consume();
    }

    private void handleCraftingBenchEvent(InputEventAPI event, CanvasMode mode) {
        if ((event.isMouseDownEvent() || event.isMouseScrollEvent()) && canvasPosition.containsEvent(event)) {
            if (event.isLMBDownEvent()) {
                chrome.press(canvasPosition, mode, event.getX(), event.getY());
            }
            event.consume();
        }
    }

    private void boardExoship() {
        if (!exoshipView.isBoardable()) {
            return;
        }
        stopFollowing();
        drag.release();
        treeSession.closeChoicePicker();
        exoshipView.enter();
        camera.startFollowing(exoshipView.fitZoom(canvasPosition));
        searchBar.unfocus();
    }

    private void stopFollowing() {
        if (exoshipView.isActive()) {
            treeSession.closeChoicePicker();
        }
        camera.stopFollowing();
        exoshipView.leave();
        aiSubsystemView.leave();
    }

    private void enterAiSubsystemView() {
        if (!aiSubsystemView.isAvailable()) {
            return;
        }
        stopFollowing();
        drag.release();
        treeSession.closeChoicePicker();
        aiSubsystemView.enter();
        camera.startFollowing(aiSubsystemView.fitZoom(canvasPosition));
        searchBar.unfocus();
    }

    private void enterAiSubsystemViewIfOutside() {
        if (!aiSubsystemView.isActive()) {
            enterAiSubsystemView();
        }
    }

    private void handleTreeEvent(InputEventAPI event, CanvasMode mode) {
        if (event.isLMBDownEvent() && canvasPosition.containsEvent(event) && travelledToVolumeAt(event.getX(), event.getY())) {
            event.consume();
        } else if (event.isRMBDownEvent() && canvasPosition.containsEvent(event) && socketPlacement.isFanOpen()
                && !chrome.contains(canvasPosition, mode, event.getX(), event.getY())) {
            socketPlacement.closeFan();
            event.consume();
        } else if (event.isRMBDownEvent() && canvasPosition.containsEvent(event) && travelledThroughWormholeAt(mode, event.getX(), event.getY())) {
            event.consume();
        } else if (event.isRMBDownEvent() && canvasPosition.containsEvent(event) && emptySocketAt(mode, event.getX(), event.getY())) {
            event.consume();
        } else if (event.isLMBDownEvent() && canvasPosition.containsEvent(event)) {
            handleTreePress(event, mode);
        } else if (event.isLMBUpEvent()) {
            handleTreeRelease(event);
        } else if (event.isMouseScrollEvent() && statPanel.handleScroll(event.getX(), event.getY(), event.getEventValue())) {
            event.consume();
        } else if (event.isMouseScrollEvent() && canvasPosition.containsEvent(event)) {
            handleMouseScroll(event, mode);
        } else if (event.isKeyboardEvent() && searchBar.handleKey(event)) {
            event.consume();
        }
    }

    private boolean travelledThroughWormholeAt(CanvasMode mode, float x, float y) {
        if (gesture.isActive() || treeSession.isChoicePickerOpen() || chrome.contains(canvasPosition, mode, x, y) || shipPartsBlock(x, y)) {
            return false;
        }
        return treeTargetAt(x, y) instanceof SkillNode node && travelThroughWormhole(node);
    }

    private boolean travelledToVolumeAt(float x, float y) {
        VolumeCompass.Destination destination = volumeCompass.destinationAt(x, y);
        if (destination == null) {
            return false;
        }
        treeSession.integration().cancel();
        drag.release();
        gesture.clear();
        stopFollowing();
        camera.panTo(destination.treeX(), destination.treeY());
        SkillTreeSounds.wormholeJumped();
        return true;
    }

    private boolean emptySocketAt(CanvasMode mode, float x, float y) {
        return !chrome.contains(canvasPosition, mode, x, y) && !shipPartsBlock(x, y)
                && socketPlacement.emptySocket(nodeDrawer.findNodeAt(layers(), x, y));
    }

    private void handleTreePress(InputEventAPI event, CanvasMode mode) {
        float x = event.getX();
        float y = event.getY();
        treeSession.integration().cancel();
        boolean chromePressed = chrome.press(canvasPosition, mode, x, y);
        if (pressShipParts(mode, x, y, chromePressed) || chromePressed) {
            event.consume();
            return;
        }
        camera.stopDrag();
        if (socketPlacement.isFanOpen()) {
            AnchorFan.Slot slot = socketPlacement.fanSlotAt(layers(), x, y);
            if (slot != null) {
                gesture.pressTarget(mode, slot, x, y, false, false, true);
            } else {
                socketPlacement.closeFan();
            }
        } else if (treeSession.isChoicePickerOpen()) {
            SkillType option = nodeDrawer.findChoicePickerOptionAt(layers(), x, y);
            if (option != null) {
                gesture.pressTarget(mode, option, x, y, false, false, true);
            } else {
                treeSession.closeChoicePicker();
            }
        } else {
            Object target = treeTargetAt(x, y);
            if (!pressTarget(mode, target, event, true)) {
                drag.pressPan(mode, x, y);
            } else if (target instanceof SkillNode pressedNode && !event.isCtrlDown() && !event.isShiftDown()) {
                treeSession.integration().begin(pressedNode);
            }
        }
        event.consume();
    }

    private Object treeTargetAt(float x, float y) {
        if (!aiSubsystemView.isActive() && exoshipView.shipContains(viewport(), x, y)) {
            return exoshipView;
        }
        return nodeDrawer.findNodeAt(layers(), x, y);
    }

    private boolean pressTarget(CanvasMode mode, Object target, InputEventAPI event, boolean mayPan) {
        if (target == null) {
            return false;
        }
        gesture.pressTarget(mode, target, event.getX(), event.getY(), event.isCtrlDown(), event.isShiftDown(), mayPan);
        return true;
    }

    private void handleTreeRelease(InputEventAPI event) {
        boolean integrationHeld = treeSession.integration().release();
        if (gesture.isActive() && releaseShipParts(event.getX(), event.getY())) {
            event.consume();
            return;
        }
        boolean panning = gesture.isPanning() || camera.isDragging();
        if (!gesture.isActive() && !panning) {
            if (chrome.release(event.getX(), event.getY())) {
                event.consume();
            }
            return;
        }
        if (panning) {
            camera.stopDrag();
        } else if (socketPlacement.isFanOpen()) {
            AnchorFan.Slot releasedSlot = socketPlacement.fanSlotAt(layers(), event.getX(), event.getY());
            if (gesture.releasedOn(releasedSlot)) {
                socketPlacement.commitFanSlot(releasedSlot);
            }
        } else if (treeSession.isChoicePickerOpen()) {
            SkillType releasedOption = nodeDrawer.findChoicePickerOptionAt(layers(), event.getX(), event.getY());
            if (gesture.releasedOn(releasedOption)) {
                treeSession.commitChoicePickerSelection(releasedOption);
            }
        } else {
            Object released = treeTargetAt(event.getX(), event.getY());
            if (gesture.releasedOn(released) && released == exoshipView) {
                boardExoship();
                SkillTreeSounds.wormholeJumped();
            } else if (gesture.releasedOn(released) && released instanceof SkillNode releasedNode && !integrationHeld) {
                commitNodeClick(releasedNode, gesture.ctrlDown(), gesture.shiftDown());
            }
        }
        gesture.clear();
        event.consume();
    }

    private void commitNodeClick(SkillNode node, boolean ctrlDown, boolean shiftDown) {
        if (AiSubsystemNodes.isIntegrationNode(node)) {
            enterAiSubsystemView();
            return;
        }
        if (AiSubsystemNodes.isSubsystem(node)) {
            treeSession.clickAiSubsystem(node);
            return;
        }
        if (socketPlacement.placeInto(node)) {
            return;
        }
        if (ctrlDown && shiftDown && treeSession.isAllocatedOrPlanned(node)) {
            treeSession.respec(node);
            return;
        }
        if (ctrlDown && shiftDown && (treeSession.allocatePath(node) || treeSession.allocateAnchoredPath(node))) {
            return;
        }
        if (socketPlacement.handleSocketClick(node, ctrlDown, canvasPosition, chrome.shipCardFrame(canvasPosition))) {
            return;
        }
        treeSession.clickNode(node, ctrlDown);
    }

    private boolean travelThroughWormhole(SkillNode node) {
        SkillNode jumpTarget = treeSession.wormholeJumpTarget(node);
        if (jumpTarget == null) {
            return false;
        }
        if (ExoshipNodes.isExoship(jumpTarget)) {
            boardExoship();
        } else {
            stopFollowing();
            camera.panTo(jumpTarget.getOffsetX(), jumpTarget.getOffsetY());
            if (!ExoshipNodes.isExoship(node)) {
                nodeDrawer.launchWormholeGhosts(node, jumpTarget);
            }
        }
        SkillTreeSounds.wormholeJumped();
        return true;
    }

    private void jumpToNextSearchMatch() {
        SkillNode match = treeSession.nextSearchMatch();
        if (AiSubsystemNodes.isAiSubsystemNode(match)) {
            enterAiSubsystemView();
        } else if (match != null) {
            stopFollowing();
            camera.panTo(match.getOffsetX(), match.getOffsetY());
        }
    }

    private void handleMouseScroll(InputEventAPI event, CanvasMode mode) {
        boolean scrollingIn = event.getEventValue() > 0;
        if (!scrollingIn && mode.entersHyperspaceOnScrollOut() && camera.isSettledAtMinimum() && !camera.isPanning()) {
            enterHyperspace();
        } else if (scrollingIn) {
            camera.scrollAt(true, event.getX(), event.getY(), canvasPosition);
        } else {
            camera.scroll(false, 0f, 0f);
        }
        event.consume();
    }

    private void enterHyperspace() {
        if (!hyperspaceMode.enter(canvasPosition)) {
            return;
        }
        gesture.clear();
        treeSession.closeChoicePicker();
        searchBar.unfocus();
    }

    @Override
    public void render(float alphaMult) {
        if (canvasPosition == null) return;

        renderedOnce = true;
        TreeViewport viewport = viewport();
        CanvasMode mode = mode();
        boolean pointerLive = pointerLive();
        float pointerX = pointerLive ? mouseX : POINTER_OUT_OF_REACH;
        float pointerY = pointerLive ? mouseY : POINTER_OUT_OF_REACH;
        float treeAlpha = hyperspaceMode.treeAlpha();
        float searchDim = nodeSearch.backgroundAlpha() + (1f - nodeSearch.backgroundAlpha()) * (1f - treeAlpha);
        float backgroundAlpha = alphaMult * searchDim * treeSession.treeAlpha();
        float exoshipFade = 1f - exoshipView.viewLevel();
        float sceneryAlpha = backgroundAlpha * exoshipFade;
        starfieldRenderer.render(canvasPosition, camera.panX(), camera.panY(), backgroundAlpha * exoshipView.starfieldAlpha());
        abyssDarkness.render(canvasPosition, viewport, alphaMult);
        DecorationScene decorationScene = new DecorationScene(viewport, sceneryAlpha, treeAlpha, hyperspaceMode.anchorIds(),
                new DecorationScene.StarMap(hyperspaceMode.starRadius(), hyperspaceMode.mapAmount(), hyperspaceMode.hiddenStarIds()));
        decorations.renderBehindTree(decorationScene);
        boolean pointerOverTree = pointerLive && !uiCovers(mode, mouseX, mouseY) && !overReservedBanner.contains(mouseX, mouseY);
        boolean shipHovered = pointerOverTree && mode.hoversTree() && exoshipView.shipContains(viewport, mouseX, mouseY);
        VolumeCompass.Destination hoveredVolume = pointerOverTree ? volumeCompass.destinationAt(mouseX, mouseY) : null;
        boolean treeHovered = pointerOverTree && mode.hoversTree() && !shipHovered && hoveredVolume == null;
        exoshipView.setHovered(shipHovered);
        TreeLayers layers = exoshipView.layers(viewport, alphaMult * treeAlpha).withAiSubsystems(aiSubsystemView.layer()).withFocus(socketPlacement.fanFocus());
        AnchorFan.Slot hoveredFanSlot = treeHovered ? socketPlacement.fanSlotAt(layers, mouseX, mouseY) : null;
        boolean nodesHovered = treeHovered && !socketPlacement.isFanOpen();
        aiSubsystemView.setHovered(nodesHovered && layers.aiSubsystems().isIntegrationNode(nodeDrawer.hoveredNode()));
        if (treeAlpha > 0f) {
            aiSubsystemView.render(viewport, alphaMult * treeAlpha * exoshipFade);
            refreshRadiusRing(layers, nodesHovered);
            radiusRingRenderer.renderSocketed(layers);
            radiusRingRenderer.render(layers);
            infestationEffects.renderUnderNodes(layers);
            nodeDrawer.render(layers, mouseX, mouseY, nodesHovered);
            infestationEffects.renderOverNodes(layers);
            socketPlacement.renderFan(layers, hoveredFanSlot);
        }
        fleetRenderer.render(viewport, backgroundAlpha * treeAlpha * exoshipFade);
        float shipAlpha = backgroundAlpha + (alphaMult * treeSession.treeAlpha() - backgroundAlpha) * exoshipView.viewLevel();
        exoshipView.render(viewport, shipAlpha * treeAlpha);
        decorations.renderOverTree(decorationScene);
        if (craftingBenchDimProgress > 0f) {
            GLDraw.fillQuad(canvasPosition, Color.BLACK, CRAFTING_BENCH_DIM_ALPHA * craftingBenchDimProgress * alphaMult);
        }
        if (hyperspaceMode.isActive()) {
            hyperspaceMode.render(viewport, alphaMult, pointerOverTree, mouseX, mouseY);
        }
        volumeCompass.render(alphaMult, hoveredVolume);
        if (shipParts != null) {
            shipParts.render(alphaMult);
        }
        chrome.render(canvasPosition, mode, pointerX, pointerY, alphaMult, craftingBenchDimProgress);
        overReservedBanner.render(alphaMult);
        tutorial.render(canvasPosition, mouseX, mouseY, alphaMult);
        boolean nodeTooltipShown = !camera.isDragging() && pointerLive && treeHovered;
        if (nodeTooltipShown && socketPlacement.isFanOpen()) {
            nodeDrawer.endHover();
            socketPlacement.renderFanTooltip(hoveredFanSlot, mouseX, mouseY, alphaMult);
        } else if (nodeTooltipShown) {
            nodeDrawer.renderHoverTooltip(layers, mouseX, mouseY, alphaMult);
        } else {
            nodeDrawer.endHover();
        }
        if (!camera.isDragging() && pointerLive) {
            chrome.renderTooltips(canvasPosition, mode, mouseX, mouseY, alphaMult);
        }
        if (!camera.isDragging()) {
            volumeCompass.renderTooltip(hoveredVolume, mouseX, mouseY, alphaMult);
        }
        templateUi.renderModals(canvasPosition, mouseX, mouseY, alphaMult);
        schematicButtons.renderDialogs(canvasPosition, mouseX, mouseY, alphaMult);
    }

    private final class OverReservedPlacement implements OverReservedBanner.Placement {

        @Override
        public float centreX() {
            return canvasPosition.getX() + canvasPosition.getWidth() / 2f;
        }

        @Override
        public float top() {
            return canvasPosition.getY() + canvasPosition.getHeight() - ChromeMetrics.EDGE_MARGIN - ChromeMetrics.CONTROL_HEIGHT - OVER_RESERVED_GAP;
        }

        @Override
        public float maxTextWidth() {
            return Math.min(OVER_RESERVED_MAX_TEXT_WIDTH, canvasPosition.getWidth() * OVER_RESERVED_WIDTH_SHARE);
        }
    }

    private boolean pressesOverReservedBanner(InputEventAPI event, CanvasMode mode) {
        return mode != CanvasMode.MODAL && mode != CanvasMode.CRAFTING_BENCH && event.isMouseDownEvent()
                && overReservedBanner.contains(event.getX(), event.getY());
    }

    private void refreshRadiusRing(TreeLayers layers, boolean treeHovered) {
        SubroutineRadius.Footprint footprint = treeHovered ? socketFootprint(nodeDrawer.findSocketAt(layers, mouseX, mouseY)) : null;
        if (footprint == null) {
            footprint = socketPlacement.hoveredStorageFootprint();
        }
        SkillNode centre = footprint == null ? null : SkillTree.get(footprint.centreNodeId());
        if (centre != null && shownInfestation != null && shownInfestation.scene().socket() == centre) {
            centre = null;
        }
        if (centre != null) {
            radiusRingRenderer.setHighlightedRadius(centre, footprint.size());
            hoverRingShown = true;
        } else if (hoverRingShown) {
            radiusRingRenderer.clearHighlightedRadius();
            hoverRingShown = false;
        }
    }

    private void refreshSocketedRadiusRing() {
        InfestedDoctrine infestation = refreshInfestation();
        SubroutineRadius.Footprint footprint = treeSession.sockets().socketedRadiusFootprint();
        boolean infestationDrawsTheRim = infestation != null && footprint != null
                && infestation.scene().socket().getId().equals(footprint.centreNodeId());
        SkillNode centre = footprint == null || infestationDrawsTheRim ? null : SkillTree.get(footprint.centreNodeId());
        Color factionColor = footprint == null ? null : DoctrineColors.forFaction(footprint.factionId());
        radiusRingRenderer.setSocketedRadius(centre, footprint == null ? null : footprint.size(), factionColor);
    }

    private InfestedDoctrine refreshInfestation() {
        DoctrineLayer doctrineLayer = treeSession.sockets().doctrineLayer();
        if (doctrineLayer != shownInfestationLayer) {
            shownInfestationLayer = doctrineLayer;
            shownInfestation = InfestedDoctrine.of(doctrineLayer);
            infestationEffects.show(shownInfestation == null ? null : shownInfestation.look(),
                    shownInfestation == null ? null : shownInfestation.scene());
        }
        return shownInfestation;
    }

    private SubroutineRadius.Footprint socketFootprint(SkillNode socket) {
        if (socket == null) {
            return null;
        }
        Item placing = socketPlacement.placingItem();
        Item item = placing != null && treeSession.sockets().isAllocatedSocket(socket) ? placing : treeSession.sockets().socketedItem(socket);
        return SubroutineRadius.footprint(item, socket.getId());
    }

    private TreeViewport viewport() {
        return camera.viewport(canvasPosition);
    }

    private TreeLayers layers() {
        return exoshipView.layers(viewport(), 1f).withAiSubsystems(aiSubsystemView.layer());
    }

    private final class TutorialScreen implements SkillTreeTutorialScreen {

        @Override
        public PositionAPI canvasPosition() {
            return canvasPosition;
        }

        @Override
        public CanvasMode mode() {
            return SkillTreeCanvasPlugin.this.mode();
        }

        @Override
        public ScreenRect nodeBounds(SkillNode node) {
            return node == null ? null : nodeDrawer.screenBounds(layers(), node);
        }

        @Override
        public boolean choicePickerOptionAt(float x, float y) {
            return treeSession.isChoicePickerOpen() && nodeDrawer.findChoicePickerOptionAt(layers(), x, y) != null;
        }

        @Override
        public void panTo(SkillNode node) {
            if (node != null) {
                stopFollowing();
                camera.panTo(node.getOffsetX(), node.getOffsetY());
            }
        }

        @Override
        public boolean hasHyperspaceMap() {
            return hyperspaceMode.hasMap();
        }

        @Override
        public boolean showsVolume(String volume) {
            return hyperspaceMode.showsVolume(volume);
        }

        @Override
        public void enterHyperspace() {
            if (!hyperspaceMode.isActive()) {
                SkillTreeCanvasPlugin.this.enterHyperspace();
            }
        }

        @Override
        public void returnFromHyperspace() {
            hyperspaceMode.returnToTree();
        }

        @Override
        public boolean isOnHyperspaceMap() {
            return hyperspaceMode.isOnMap();
        }

        @Override
        public ScreenRect volumeBounds(String volume) {
            return hyperspaceMode.volumeScreenBounds(volume, canvasPosition);
        }
    }
}
