package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.items.hull.HullItem;
import exiledsector.items.Item;
import exiledsector.items.ItemKind;
import exiledsector.items.ItemStore;
import exiledsector.items.hull.ShipSection;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.HeldItemTransfer;
import exiledsector.items.custody.SocketCustody;
import exiledsector.skills.ShipSections;
import exiledsector.ui.decoration.InspectedShip;
import exiledsector.ui.decoration.RefitShipPortrait;
import exiledsector.ui.decoration.ShipAnchors;
import exiledsector.ui.decoration.ShipModuleParts;
import exiledsector.ui.refit.RefitFleetList;
import exiledsector.ui.refit.RefitScreenLayout;
import exiledsector.ui.section.SectionLayout;
import exiledsector.ui.socket.HullPatternPanel;
import exiledsector.ui.socket.HullUpgradePanel;
import exiledsector.ui.socket.PatternShipPortraits;
import exiledsector.ui.socket.ItemStoragePanel;
import exiledsector.ui.socket.CraftingBench;
import exiledsector.ui.socket.HeldItemText;
import exiledsector.ui.socket.SocketPanelPlacement;
import exiledsector.ui.socket.SocketPanelTab;
import exiledsector.ui.socket.StoragePlacement;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialOverlay;
import exiledsector.ui.tutorial.TutorialPanel;
import exiledsector.ui.tutorial.TutorialsSeen;
import exiledsector.ui.util.ClickSwallow;
import exiledsector.ui.util.GLDraw;
import lunalib.backend.ui.refit.RefitButtonAdder;
import lunalib.lunaRefit.BaseRefitButton;
import org.lwjgl.input.Keyboard;

import java.awt.Color;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class HullItemsScreen extends BaseCustomUIPanelPlugin {

    static final float OPEN_SECONDS = 0.25f;
    static final float CONTENT_SECONDS = 0.3f;
    static final Set<SocketPanelTab> SHOWN_TABS = EnumSet.of(SocketPanelTab.HULL_ITEMS, SocketPanelTab.HULL_UPGRADES,
            SocketPanelTab.HULL_PATTERNS);
    private static final float BAY_BACKDROP_ALPHA = 0.8f;
    private static final int TUTORIAL_SETTLE_FRAMES = 2;
    private static final float OVER_RESERVED_MARGIN = 16f;
    private static final float OVER_RESERVED_MAX_TEXT_WIDTH = 620f;
    private static final float OVER_RESERVED_WIDTH_SHARE = 0.8f;

    private final BaseRefitButton refitButton;
    private RefitScreenLayout layout;
    private final RefitBackdrop backdrop = new RefitBackdrop();
    private FleetMemberAPI member;
    private ShipVariantAPI variant;
    private RefitShipPortrait portrait;
    private ModularHull modularHull;
    private ShipModuleParts moduleParts;
    private ShipModuleParts.Part shownPart;
    private ShipModuleParts.Part hoveredPart;
    private RefitShipPortrait shownModulePortrait;
    private ShipAnchors sectionAnchors;
    private SectionLayout.ShipExtent shipExtent;
    private float settledShipZoom;
    private HullItemsLayout screenLayout;
    private final Consumer<SocketPanelTab> tabListener = this::switchTab;
    private RefitButtonAdder refitAdder;
    private FleetMemberAPI lastRefitMember;
    private boolean switchingShip;
    private final ClickSwallow fleetListClickSwallow = new ClickSwallow();
    private boolean pointerInFleetList;
    private CustomPanelAPI hostPanel;
    private SectionEditor sectionEditor;
    private SectionsDisplay sectionsDisplay;
    private PatternEditor patternEditor;
    private final StoragePlacement<ShipSection> storage = new StoragePlacement<>(this::placingHint);
    private HullUpgradePanel upgradesPanel;
    private HullPatternPanel patternsPanel;
    private final PatternShipPortraits patternShipPortraits = new PatternShipPortraits();
    private CraftingBench bay;
    private float bayDim;
    private final OverlayFade fade = new OverlayFade(OPEN_SECONDS);
    private float contentLevel;
    private boolean panelOpened;
    private boolean pointerOverPanel;
    private float mouseX;
    private float mouseY;
    private HullItemsLevelNotice levelNotice;
    private final OverReservedBanner overReservedBanner = new OverReservedBanner(new OverReservedPlacement());
    private final TutorialOverlay tutorial = new TutorialOverlay(TutorialsSeen.standard(), this::tutorialFocusHeld);
    private TutorialPanel tutorialPanel;
    private HullItemsTutorialButton tutorialButton;
    private boolean tutorialTriggerChecked;
    private int tutorialSettleFrames;

    HullItemsScreen(FleetMemberAPI member, ShipVariantAPI variant, BaseRefitButton refitButton, RefitScreenLayout layout) {
        this.refitButton = refitButton;
        this.layout = layout;
        loadShip(member, variant);
    }

    private void loadShip(FleetMemberAPI shownMember, ShipVariantAPI shownVariant) {
        HullItemsRefitButton.adoptShownRecord(shownMember, shownVariant);
        member = shownMember;
        variant = shownVariant;
        modularHull = ModularHull.of(member, variant, modularHull);
        shownPart = modularHull == null ? null : new ShipModuleParts.Part(modularHull.slotOf(member));
        hoveredPart = null;
        portrait = modularHull == null ? RefitShipPortrait.of(member, variant)
                : RefitShipPortrait.of(modularHull.parentMember(), modularHull.parentVariant());
        shownModulePortrait = shownPart == null || shownPart.equals(ShipModuleParts.Part.PARENT) ? null : RefitShipPortrait.of(member, variant);
        moduleParts = modularHull == null || portrait == null ? null
                : ShipModuleParts.of(portrait, modularHull.parentVariant(), modularHull.moduleSlots());
        sectionAnchors = portrait == null ? null : moduleParts == null ? ShipAnchors.of(portrait) : moduleParts.anchors(shownPart);
        SectionLayout.ShipExtent naturalExtent = portrait == null ? SectionLayout.ShipExtent.square(0f)
                : new SectionLayout.ShipExtent(portrait.halfWidthPixels(1f), portrait.halfLengthPixels(1f));
        settledShipZoom = HullItemsLayout.settledShipZoom(layout, naturalExtent);
        shipExtent = naturalExtent.scaled(settledShipZoom);
        screenLayout = HullItemsLayout.of(layout, shipExtent);
    }

    void attach(CustomPanelAPI panel) {
        hostPanel = panel;
        refitAdder = RefitPanelLauncher.refitButtonAdder();
        lastRefitMember = refitAdder == null ? null : refitAdder.getMember();
        storage.reconcileOwnedShips();
        levelNotice = HullItemsLevelNotice.forSector(Global.getSector());
        tutorialButton = new HullItemsTutorialButton(panel);
        startEditing();
    }

    private void startEditing() {
        sectionEditor = new SectionEditor(member, variant, refitButton);
        overReservedBanner.forgetWarning();
        storage.offerTransfersTo(sectionEditor.shipId(), heldItem -> null);
        sectionsDisplay = new SectionsDisplay(hostPanel, sectionEditor);
        patternEditor = new PatternEditor(member, sectionEditor);
        sectionsDisplay.refreshIfChanged();
    }

    private void switchShip(FleetMemberAPI target) {
        if (switchingShip || target == member || fade.closing()) {
            return;
        }
        switchingShip = true;
        SkillTreeSounds.play("ui_button_pressed");
        Global.getSector().addTransientScript(RefitShipSwitch.to(target, shown -> {
            switchingShip = false;
            if (fade.closing()) {
                return;
            }
            if (shown == null) {
                close();
            } else {
                showShip(shown.member(), shown.variant());
            }
        }));
    }

    private void switchPart(ShipModuleParts.Part part) {
        ModularHull.PartShip target = modularHull == null ? null : modularHull.ship(part.slotId());
        if (target == null || switchingShip || target.member() == member || fade.closing()) {
            return;
        }
        switchingShip = true;
        hoveredPart = null;
        SkillTreeSounds.play("ui_button_pressed");
        sectionsDisplay.hideTooltip();
        Global.getSector().addTransientScript(new RefitShipSwitch(target.member(), RefitButtonAdder::getRequiresVariantUpdate,
                partMember -> new RefitFleetList.Shown(partMember, target.variant()), shown -> {
            switchingShip = false;
            if (!fade.closing()) {
                showShip(shown.member(), shown.variant());
            }
        }));
    }

    private ShipModuleParts.Part switchablePartAt(float x, float y) {
        if (moduleParts == null || portrait == null || switchingShip || contentLevel < 0.5f || bay != null || pointerOverPanel || tutorial.isRunning()
                || !insideFrame(x, y) || overReservedBanner.contains(x, y) || sectionIndexAt(x, y) >= 0) {
            return null;
        }
        ShipModuleParts.Part part = moduleParts.partAt(portrait.at(shipCentreX(), layout.shipCentreY(), shipZoom()), x, y);
        return part == null || part.equals(shownPart) ? null : part;
    }

    private void cleanupPortraits() {
        if (portrait != null) {
            portrait.cleanup();
        }
        if (shownModulePortrait != null) {
            shownModulePortrait.cleanup();
        }
    }

    private void followRefitScreenShip() {
        FleetMemberAPI refitMember = refitAdder == null ? null : refitAdder.getMember();
        if (refitMember == lastRefitMember) {
            return;
        }
        lastRefitMember = refitMember;
        if (refitMember != null && refitMember != member && refitAdder.getVariant() != null && !switchingShip && bay == null && !fade.closing()
                && HullItemsRefitButton.holdsHullItems(refitMember, refitAdder.getVariant())) {
            showShip(refitMember, refitAdder.getVariant());
        }
    }

    /*
     * @sps hull-items-screen.show-ship
     * @what Switch the open hull item editor to another ship or module and rebuild the active tab.
     * @params shownMember - Fleet member selected in refit.
     * @params shownVariant - Variant currently shown for that member.
     * @pre The refit screen and hull item editor must already be initialized.
     * @sideEffects Stops the tutorial and item placement, clears targeting and tooltips, releases portraits and rebuilds the layout and editors. May change the member ID to adopt a module or docked ship record.
     * @post Reopens the upgrades, patterns or storage tab if active. Reopened storage accepts any item.
     */
    private void showShip(FleetMemberAPI shownMember, ShipVariantAPI shownVariant) {
        tutorial.stop();
        sectionsDisplay.hideTooltip();
        storage.stopPlacing();
        clearTarget();
        cleanupPortraits();
        layout = RefitScreenLayout.measure();
        loadShip(shownMember, shownVariant);
        startEditing();
        if (upgradesPanel != null) {
            swapOutUpgrades();
            openUpgrades(true);
        } else if (patternsPanel != null) {
            swapOutPatterns();
            openPatterns();
        } else if (storage.isOpen()) {
            swapOutStorage();
            openStorage(null, ItemStoragePanel.ANY_ITEM);
        }
    }

    @Override
    public void advance(float amount) {
        if (hostPanel == null) {
            return;
        }
        followRefitScreenShip();
        boolean contentWanted = fade.fullyOpen();
        contentLevel = Fade.step(contentLevel, contentWanted, amount / CONTENT_SECONDS);
        boolean finishedClosing = fade.advance(amount, contentLevel > 0f);
        if (contentWanted && !panelOpened) {
            panelOpened = true;
            sectionsDisplay.absorbUpgradesFromCargo();
            openUpgrades(false);
        }
        if (sectionsDisplay.refreshIfChanged() && upgradesPanel != null) {
            upgradesPanel.update(sectionsDisplay.panelView());
        }
        if (patternsPanel != null && patternEditor.refreshIfChanged()) {
            patternsPanel.update(patternEditor.view());
        }
        sectionsDisplay.showPattern(patternsPanel == null ? null : patternEditor.sectionLook());
        if (storage.isStale(sectionEditor.revision())) {
            storage.refresh(sectionEditor.revision());
        }
        bayDim = Fade.step(bayDim, bay != null, amount / OPEN_SECONDS);
        hoveredPart = fade.closing() ? null : switchablePartAt(mouseX, mouseY);
        overReservedBanner.update(amount, sectionEditor.takeRefusal(), sectionEditor.revision(), member, variant);
        sectionsDisplay.advance(amount, mouseX, mouseY, contentLevel >= 0.5f && !pointerOverPanel && bay == null && tutorial.pointerReaches(mouseX, mouseY)
                && !overReservedBanner.contains(mouseX, mouseY));
        advanceTutorial();
        tutorialButton.advance(layout, contentLevel > 0f && bay == null && levelNotice == null && !fade.closing(), fade.fullyOpen() && !tutorial.isRunning(),
                mouseX, mouseY);
        if (finishedClosing) {
            tutorial.stop();
            tutorialButton.dispose();
            sectionsDisplay.hideTooltip();
            cleanupPortraits();
            patternShipPortraits.cleanup();
            if (levelNotice != null) {
                levelNotice.dispose();
            }
            overReservedBanner.dispose();
            refitButton.closePanel();
        }
    }

    private void advanceTutorial() {
        if (tutorialSettleFrames > 0) {
            tutorialSettleFrames--;
        }
        if (tutorialTriggerChecked || contentLevel < 1f || upgradesPanel == null || bay != null || switchingShip || fade.closing()) {
            return;
        }
        tutorialTriggerChecked = true;
        Tutorial shown = new HullItemsTutorial(new TutorialScreen()).build();
        if (HullItemsTutorial.due() && tutorial.shouldShow(shown)) {
            startTutorial(shown);
        }
    }

    private void replayTutorial() {
        if (tutorial.isRunning() || switchingShip || fade.closing()) {
            return;
        }
        tutorialTriggerChecked = true;
        SkillTreeSounds.play("ui_button_pressed");
        startTutorial(new HullItemsTutorial(new TutorialScreen()).build());
    }

    private void startTutorial(Tutorial shown) {
        storage.stopPlacing();
        clearTarget();
        sectionsDisplay.hideTooltip();
        tutorialPanel = TutorialPanel.cover(hostPanel, tutorial);
        if (!tutorial.start(shown, this::tutorialEnded)) {
            removeTutorialPanel();
        }
    }

    private void tutorialEnded() {
        removeTutorialPanel();
        if (!fade.closing()) {
            switchTab(SocketPanelTab.HULL_UPGRADES);
        }
    }

    private void removeTutorialPanel() {
        if (tutorialPanel != null) {
            tutorialPanel.remove();
            tutorialPanel = null;
        }
    }

    private boolean tutorialFocusHeld() {
        return tutorialSettleFrames > 0 || !fade.fullyOpen() || bay != null;
    }

    private float frameRight() {
        return layout.frameX() + layout.frameWidth();
    }

    private float panelTop() {
        return Global.getSettings().getScreenHeight() - layout.frameTop() + HullItemsLayout.PANEL_MARGIN;
    }

    private float panelHeight() {
        return layout.frameHeight() - HullItemsLayout.PANEL_MARGIN * 2f;
    }

    private SocketPanelPlacement placement(boolean instantly) {
        return new SocketPanelPlacement(screenLayout.panelLeft(), panelTop(), screenLayout.panelWidth(), panelHeight(), instantly);
    }

    private SocketPanelPlacement storagePlacement() {
        return placement(true).withAdvancedSearchArea(screenLayout.advancedSearchArea(panelTop(), panelHeight()));
    }

    private void openUpgrades(boolean instantly) {
        upgradesPanel = HullUpgradePanel.open(hostPanel, placement(instantly), sectionsDisplay.panelView(), sectionsDisplay.panelListener(() -> {
            upgradesPanel = null;
            close();
        }), tabListener, SHOWN_TABS);
        if (!instantly) {
            SkillTreeSounds.panelOpened();
        }
    }

    private void openPatterns() {
        patternsPanel = HullPatternPanel.open(hostPanel, placement(true), patternEditor.view(), patternEditor.listener(() -> {
            patternsPanel = null;
            close();
        }), patternShipPortraits, tabListener, SHOWN_TABS);
    }

    private void openStorage(ItemKind kindFilter, Predicate<Item> targetFits) {
        ItemStoragePanel storagePanel = ItemStoragePanel.openSectionItems(hostPanel, storagePlacement(), storage.shipNames(), new ItemStoragePanel.Listener() {
            @Override
            public void selected(Item item) {
                chooseFromStorage(item);
            }

            @Override
            public void closed() {
                storage.forget();
                close();
            }

            @Override
            public void pressedInside() {
                sectionsDisplay.hideTooltip();
            }
        }, kindFilter, targetFits, tabListener, SHOWN_TABS);
        storagePanel.setModifyHandler(this::openBay);
        storage.opened(storagePanel, sectionEditor.revision());
    }

    private void openBay(Item benchItem) {
        if (!storage.isOpen() || bay != null || fade.closing()) {
            return;
        }
        swapOutStorage();
        SkillTreeSounds.panelOpened();
        bay = CraftingBench.openHullItemsOnly(hostPanel, CraftingBenchScreen.benchArea(Global.getSettings().getScreenWidth(),
                Global.getSettings().getScreenHeight(), false), storage.shipNames(), new CraftingBench.Listener() {
            @Override
            public void closed() {
                Item craftedItem = bay == null ? null : bay.craftedItem();
                bay = null;
                if (!fade.closing()) {
                    showStorage();
                    showCrafted(craftedItem);
                }
            }

            @Override
            public void pressedInside() {
                sectionsDisplay.hideTooltip();
            }
        });
        if (benchItem != null) {
            bay.load(benchItem);
        }
    }

    private void showCrafted(Item craftedItem) {
        if (craftedItem == null || !storage.isOpen() || !ItemStore.get().owned().contains(craftedItem)) {
            return;
        }
        storage.panel().spotlight(craftedItem);
        if (storage.target() == null && !SocketCustody.isInstalled(craftedItem)) {
            storage.startPlacing(craftedItem);
        }
    }

    private void switchTab(SocketPanelTab tab) {
        if (fade.closing() || bay != null) {
            return;
        }
        if (tab == SocketPanelTab.HULL_ITEMS && !storage.isOpen()) {
            showStorage();
        } else if (tab == SocketPanelTab.HULL_UPGRADES && upgradesPanel == null) {
            swapOutStorage();
            swapOutPatterns();
            openUpgrades(true);
        } else if (tab == SocketPanelTab.HULL_PATTERNS && patternsPanel == null) {
            storage.stopPlacing();
            clearTarget();
            swapOutStorage();
            swapOutUpgrades();
            openPatterns();
        }
    }

    private void swapOutStorage() {
        if (storage.isOpen()) {
            ItemStoragePanel swapped = storage.panel();
            storage.forget();
            swapped.swapOut();
        }
    }

    private void swapOutUpgrades() {
        if (upgradesPanel != null) {
            HullUpgradePanel swapped = upgradesPanel;
            upgradesPanel = null;
            swapped.swapOut();
        }
    }

    private void swapOutPatterns() {
        if (patternsPanel != null) {
            HullPatternPanel swapped = patternsPanel;
            patternsPanel = null;
            swapped.swapOut();
        }
    }

    private void showStorage() {
        showStorage(null, ItemStoragePanel.ANY_ITEM);
    }

    private void showStorage(ItemKind kindFilter, Predicate<Item> targetFits) {
        swapOutUpgrades();
        swapOutPatterns();
        if (!storage.isOpen()) {
            openStorage(kindFilter, targetFits);
        } else {
            storage.panel().restrictTo(kindFilter, targetFits);
        }
    }

    private float shipCentreX() {
        return layout.shipCentreX() + (screenLayout.settledShipX() - layout.shipCentreX()) * fade.smoothLevel();
    }

    private float shipZoom() {
        return layout.shipZoom() + (settledShipZoom - layout.shipZoom()) * fade.smoothLevel();
    }

    private void chooseFromStorage(Item item) {
        if (item == null) {
            storage.stopPlacing();
            return;
        }
        if (storage.target() != null) {
            if (storage.offered(item)) {
                transferInto(storage.target(), item);
            } else if (!sectionEditor.installInSection(storage.target(), item)) {
                SkillTreeSounds.refused();
            }
            return;
        }
        storage.startPlacing(item);
    }

    private void transferInto(ShipSection section, Item item) {
        HeldItem heldItem = storage.heldItem(item);
        HeldItemTransfer.Outcome outcome = SectionTransfer.intoSection(sectionEditor, section, item, heldItem, storage.dockedMarketId());
        String text = HeldItemText.outcome(outcome, item, heldItem);
        if (!outcome.result().moved()) {
            SkillTreeSounds.refused();
            if (text != null && storage.isOpen()) {
                storage.panel().showRefusal(text);
            }
            return;
        }
        storage.stopPlacing();
        storage.refresh(sectionEditor.revision());
        if (text != null && storage.isOpen()) {
            storage.panel().showNotice(text);
        }
    }

    private String placingHint(Item item) {
        ItemKind itemType = item.kind();
        String key = sectionEditor.isSectionUnlocked(ShipSection.of(itemType)) ? "ui.socketStorage.placingHintFramework"
                : "ui.socketStorage.placingHintFrameworkLocked";
        return Translation.msg(key).arg("name", item.name()).arg("type", itemType.displayName()).text();
    }

    private void clearTarget() {
        storage.setTarget(null);
        if (storage.isOpen()) {
            storage.panel().restrictTo(null, ItemStoragePanel.ANY_ITEM);
        }
    }

    private void close() {
        if (fade.closing()) {
            return;
        }
        fade.close();
        tutorial.stop();
        sectionsDisplay.hideTooltip();
        if (bay != null) {
            bay.close();
        }
        if (storage.isOpen()) {
            storage.panel().close();
        }
        if (upgradesPanel != null) {
            upgradesPanel.close();
        }
        if (patternsPanel != null) {
            patternsPanel.close();
        }
    }

    private void pressLeft(float x, float y) {
        if (bay != null) {
            if (!bay.contains(x, y)) {
                bay.close();
            }
            return;
        }
        if (tutorialButton.isClickable(x, y)) {
            replayTutorial();
            return;
        }
        if (!insideFrame(x, y)) {
            close();
            return;
        }
        if (overReservedBanner.contains(x, y)) {
            return;
        }
        ShipModuleParts.Part clickedPart = switchablePartAt(x, y);
        if (clickedPart != null) {
            switchPart(clickedPart);
            return;
        }
        int sectionIndex = sectionIndexAt(x, y);
        if (patternsPanel != null) {
            if (sectionIndex >= 0) {
                patternsPanel.socketClicked(sectionsDisplay.sections().get(sectionIndex).section());
            }
            return;
        }
        if (sectionIndex < 0) {
            storage.stopPlacing();
            clearTarget();
            return;
        }
        ShipSection section = sectionsDisplay.sections().get(sectionIndex).section();
        Item placingItem = storage.placingItem();
        if (placingItem != null && storage.offered(placingItem)) {
            transferInto(section, placingItem);
            return;
        }
        if (placingItem != null) {
            if (HullItem.fits(placingItem, section) && sectionEditor.installInSection(section, placingItem)) {
                storage.stopPlacing();
            } else {
                SkillTreeSounds.refused();
            }
            return;
        }
        showStorage(section.itemType(), sectionEditor.fitsShip());
        storage.setTarget(section);
        SkillTreeSounds.panelOpened();
    }

    private int sectionIndexAt(float x, float y) {
        boolean sectionsLive = contentLevel >= 0.5f && bay == null && (!storage.isOpen() || !storage.panel().isCraftingBenchOpen())
                && !overReservedBanner.contains(x, y);
        return sectionsLive ? sectionsDisplay.sectionAt(x, y) : -1;
    }

    private void pressRight(float x, float y) {
        int sectionIndex = patternsPanel == null ? sectionIndexAt(x, y) : -1;
        if (sectionIndex < 0) {
            return;
        }
        ShipSections.UnlockedSection unlocked = sectionsDisplay.sections().get(sectionIndex);
        if (unlocked.item() != null) {
            sectionEditor.removeFromSection(unlocked.section());
        }
    }

    private void escape() {
        if (bay != null) {
            bay.escape();
            return;
        }
        if (storage.isOpen() && storage.panel().escape()) {
            return;
        }
        if (upgradesPanel != null && upgradesPanel.escape()) {
            return;
        }
        if (patternsPanel != null && patternsPanel.escape()) {
            return;
        }
        if (storage.placingItem() != null) {
            storage.stopPlacing();
        } else if (storage.target() != null) {
            clearTarget();
            switchTab(SocketPanelTab.HULL_UPGRADES);
        } else if (storage.isOpen() || patternsPanel != null) {
            switchTab(SocketPanelTab.HULL_UPGRADES);
        } else {
            close();
        }
    }

    private boolean insideFrame(float x, float y) {
        return x >= layout.frameX() && x <= frameRight() && y >= layout.frameY() && y <= layout.frameTop();
    }

    private boolean panelContains(float x, float y) {
        return (bay != null && bay.contains(x, y))
                || (storage.isOpen() && (storage.panel().contains(x, y) || storage.panel().craftingBenchContains(x, y)
                || storage.panel().advancedSearchContains(x, y)))
                || (upgradesPanel != null && upgradesPanel.contains(x, y))
                || (patternsPanel != null && patternsPanel.contains(x, y));
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        for (InputEventAPI event : events) {
            if (event.isMouseEvent()) {
                mouseX = Global.getSettings().getMouseX();
                mouseY = Global.getSettings().getMouseY();
                pointerOverPanel = panelContains(mouseX, mouseY);
            }
            if (event.isConsumed()) {
                continue;
            }
            if (event.isMouseEvent() && bay == null && !fade.closing()) {
                boolean wasInFleetList = pointerInFleetList;
                pointerInFleetList = layout.insideFleetList(event.getX(), event.getY());
                if (pointerInFleetList) {
                    fleetListInput(event);
                    continue;
                }
                if (wasInFleetList && event.isMouseMoveEvent()) {
                    continue;
                }
            }
            if (event.isLMBUpEvent()) {
                fleetListClickSwallow.cancel();
            }
            if (event.isKeyDownEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
                if (!fade.closing()) {
                    escape();
                }
            } else if (event.isLMBDownEvent() && !fade.closing()) {
                pressLeft(event.getX(), event.getY());
            } else if (event.isRMBDownEvent() && !fade.closing()) {
                pressRight(event.getX(), event.getY());
            } else if (TooltipExpansion.isToggle(event) && !fade.closing()) {
                TooltipExpansion.toggle();
            }
            event.consume();
        }
    }

    private void fleetListInput(InputEventAPI event) {
        if (event.isLMBDownEvent()) {
            FleetMemberAPI clicked = RefitFleetList.memberAt(event.getX(), event.getY());
            if (clicked != null) {
                event.consume();
                fleetListClickSwallow.swallowNextRelease();
                sectionsDisplay.hideTooltip();
                switchShip(clicked);
            }
        } else if (event.isLMBUpEvent()) {
            fleetListClickSwallow.released(event);
        }
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (hostPanel == null) {
            return;
        }
        float frameAlpha = alphaMult * fade.smoothLevel();
        backdrop.drawFrame(layout, frameAlpha);
        backdrop.drawShipArea(layout, frameAlpha);
        if (portrait != null) {
            float shipX = shipCentreX();
            float shipZoom = shipZoom();
            InspectedShip ship = portrait.at(shipX, layout.shipCentreY(), shipZoom);
            if (moduleParts == null) {
                portrait.draw(shipX, layout.shipCentreY(), shipZoom, frameAlpha);
            } else {
                moduleParts.draw(ship, shownPart, shownModulePortrait, hoveredPart, frameAlpha);
            }
            sectionsDisplay.render(ship, sectionAnchors, shipExtent, alphaMult * Fade.smooth(contentLevel), screenLayout.sectionBounds(), storage.placingItem(), storage.target());
        }
        tutorialButton.render(mouseX, mouseY, alphaMult * Fade.smooth(contentLevel));
        if (bayDim > 0f) {
            GLDraw.fillQuad(0f, 0f, Global.getSettings().getScreenWidth(), Global.getSettings().getScreenHeight(), Color.BLACK,
                    BAY_BACKDROP_ALPHA * Fade.smooth(bayDim) * alphaMult);
        }
    }

    @Override
    public void render(float alphaMult) {
        if (hostPanel != null && levelNotice != null && bay == null) {
            levelNotice.draw(layout, alphaMult * Fade.smooth(contentLevel));
        }
        if (hostPanel != null && bay == null) {
            overReservedBanner.render(alphaMult * Fade.smooth(contentLevel));
        }
    }

    private float shipAreaLeft() {
        return screenLayout.panelLeft() + screenLayout.panelWidth() + HullItemsLayout.SECTION_BAND_MARGIN;
    }

    private final class OverReservedPlacement implements OverReservedBanner.Placement {

        @Override
        public float centreX() {
            return (shipAreaLeft() + frameRight()) / 2f;
        }

        @Override
        public float top() {
            return layout.frameY() + layout.frameHeight() - OVER_RESERVED_MARGIN;
        }

        @Override
        public float maxTextWidth() {
            return Math.min(OVER_RESERVED_MAX_TEXT_WIDTH, (frameRight() - shipAreaLeft()) * OVER_RESERVED_WIDTH_SHARE);
        }
    }

    private final class TutorialScreen implements HullItemsTutorialScreen {

        @Override
        public ScreenRect upgradesBounds() {
            return orNone(upgradesPanel == null ? null : upgradesPanel.screenBounds());
        }

        @Override
        public ScreenRect shipBounds() {
            float shipAreaLeft = shipAreaLeft();
            return new ScreenRect(shipAreaLeft, layout.frameY(), frameRight() - shipAreaLeft, layout.frameHeight());
        }

        @Override
        public ScreenRect storageBounds() {
            return orNone(storage.isOpen() ? storage.panel().screenBounds() : null);
        }

        @Override
        public ScreenRect craftingBenchButtonBounds() {
            return orNone(storage.isOpen() ? storage.panel().craftingBenchButtonBounds() : null);
        }

        @Override
        public ScreenRect patternsBounds() {
            return orNone(patternsPanel == null ? null : patternsPanel.screenBounds());
        }

        private static ScreenRect orNone(ScreenRect bounds) {
            return bounds == null ? ScreenRect.NONE : bounds;
        }

        @Override
        public void showTab(SocketPanelTab tab) {
            switchTab(tab);
            tutorialSettleFrames = TUTORIAL_SETTLE_FRAMES;
            if (tutorialPanel != null) {
                tutorialPanel.raise();
            }
        }
    }
}
