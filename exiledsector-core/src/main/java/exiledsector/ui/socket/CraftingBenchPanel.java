package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.IndefiniteArticle;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.GrowableMaterial;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.Item;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemUnlock;
import exiledsector.items.UseVerdict;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.ui.ScreenRect;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.SkillTreeSounds;
import exiledsector.ui.TooltipExpansion;
import exiledsector.ui.TooltipTextSize;
import exiledsector.ui.VanillaText;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.CargoIconLooks;
import exiledsector.ui.decoration.StarfieldRenderer;
import exiledsector.ui.util.GLDraw;
import com.fs.starfarer.api.input.InputEventAPI;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class CraftingBenchPanel extends HoloPanel {

    public interface Listener {

        void changed(Item loaded);

        void closed();

        void pressedInside();

        default boolean offersItemPicker() {
            return false;
        }

        default void requestItem() {
        }

        default BenchModeSupport.OpenTarget openTarget() {
            return null;
        }

        default void targetOpened(String message) {
        }

        default void debugActionApplied() {
        }

        default void trayOpened() {
        }

        default boolean showsNotice(String text, boolean warning) {
            return false;
        }

        default void reshaped(float panelLeft) {
        }

        default void opened() {
        }

        default boolean offersTutorial() {
            return false;
        }

        default void replayTutorial() {
        }
    }

    private interface TileLeft {

        float in(BenchSpread spread);
    }

    private enum TileGroup {ORBIT, COLUMN, TRAY}

    private record TileSpot(PositionAPI tile, PositionAPI count, TileLeft left, float top, float size, TileGroup group) {
    }

    static final float TOOLTIP_WIDTH = 340f;
    private static final float COUNT_INSET = 4f;
    private static final float PLATE_ALPHA = 0.62f;
    private static final float CONTRACT_SECONDS = 0.3f;
    private static final float VIGNETTE_SHARE = 0.06f;
    private static final float PICK_BUTTON_WIDTH = 120f;
    private static final float LARGE_TEXT_TOOLTIP_WIDTH = 530f;
    private static final Color PLATE_COLOR = Color.BLACK;
    private static final String FALLBACK_ICON = ItemDefinition.FALLBACK_ICON;

    private enum Control {CLOSE, PICK, TUTORIAL}

    private static final float CONFIRM_WIDTH = 460f;
    private static final int SKIP_HINT_SHOWINGS = 3;
    private static final AtomicInteger SKIP_HINTS_SHOWN = new AtomicInteger();

    private final Listener craftingBenchListener;
    private final BenchMode benchMode;
    private final CraftingBenchFlair socketFlair = new CraftingBenchFlair();
    private final BenchItemBurst itemBurst = new BenchItemBurst();
    private String burstMessage;
    private final StarfieldRenderer starfield = new StarfieldRenderer(new SkillTreePanelStyle());
    private final Random craftingRandom = new Random();
    private CraftingBenchGeometry geometry;
    private UIComponentAPI headerElement;
    private boolean detailsShowRollRanges;
    private UIComponentAPI recipesElement;
    private UIComponentAPI detailsElement;
    private UIComponentAPI noticeElement;
    private Item loadedItem;
    private CargoIconLook loadedLook;
    private final ActiveInhibitors activeInhibitors = new ActiveInhibitors();
    private final InhibitorOrbit inhibitorOrbit = new InhibitorOrbit();
    private final CraftingBenchTrayDock trayDock = new CraftingBenchTrayDock(this, new TrayContext());
    private final CraftingBenchOpenFlow openFlow = new CraftingBenchOpenFlow(this);
    private BenchMaterialsPanel materialsPanel;
    private String noticeText;
    private float headerNoticeLeft;
    private float headerNoticeRight;
    private boolean noticeIsWarning;
    private final List<TileSpot> tileSpots = new ArrayList<>();
    private float contractProgress;
    private boolean contractWanted;
    private boolean openReported;
    private Runnable contractSettled;

    private CraftingBenchPanel(CustomPanelAPI hostPanel, Listener craftingBenchListener, BenchMode benchMode) {
        super(hostPanel);
        this.craftingBenchListener = craftingBenchListener;
        this.benchMode = benchMode;
    }

    public static CraftingBenchPanel openEmbedded(CustomPanelAPI hostPanel, BenchMode mode, BenchLayout layout, Listener craftingBenchListener) {
        CraftingBenchPanel craftingBenchPanel = new CraftingBenchPanel(hostPanel, craftingBenchListener, mode);
        craftingBenchPanel.geometry = CraftingBenchGeometry.embedded(mode, layout, craftingBenchPanel.headerBottom());
        craftingBenchPanel.refreshSpreadContents();
        BenchLayout.Rect panel = layout.panel();
        craftingBenchPanel.attach(panel.left(), panel.top(), panel.width(), panel.height(), false);
        return craftingBenchPanel;
    }

    public static CraftingBenchPanel open(CustomPanelAPI hostPanel, SocketPanelPlacement area, boolean centred, Listener craftingBenchListener) {
        return open(hostPanel, area, centred, BenchMode.HULL_ITEMS, craftingBenchListener);
    }

    public static CraftingBenchPanel openDocked(CustomPanelAPI hostPanel, SocketPanelPlacement area, BenchMode mode, VanillaLook look,
                                                FreeArea trayPane, Listener craftingBenchListener) {
        CraftingBenchPanel craftingBenchPanel = new CraftingBenchPanel(hostPanel, craftingBenchListener, mode);
        craftingBenchPanel.hideCloseButton();
        craftingBenchPanel.useVanillaLook(look);
        craftingBenchPanel.geometry = CraftingBenchGeometry.docked(mode, area, trayPane, craftingBenchPanel.headerBottom());
        craftingBenchPanel.refreshSpreadContents();
        craftingBenchPanel.attach(area);
        return craftingBenchPanel;
    }

    public static CraftingBenchPanel open(CustomPanelAPI hostPanel, SocketPanelPlacement area, boolean centred, BenchMode mode,
                                            Listener craftingBenchListener) {
        return new CraftingBenchPanel(hostPanel, craftingBenchListener, mode).attachIn(area, centred);
    }

    private CraftingBenchPanel attachIn(SocketPanelPlacement area, boolean centred) {
        float sceneScale = CraftingBenchGeometry.scaleFor(area.panelWidth(), area.panelHeight());
        geometry = CraftingBenchGeometry.floating(benchMode, sceneScale, headerBottom());
        refreshSpreadContents();
        float width = CraftingBenchGeometry.sizeFor(sceneScale, BenchScene.ART_WIDTH);
        float height = CraftingBenchGeometry.sizeFor(sceneScale, BenchScene.ART_HEIGHT);
        float left = centred ? area.panelLeft() + (area.panelWidth() - width) / 2f : area.panelLeft();
        float top = centred ? area.panelTop() + (area.panelHeight() - height) / 2f : area.panelTop();
        attach(left, top, width, height, area.instantly());
        return this;
    }

    CraftingBenchGeometry geometry() {
        return geometry;
    }

    Listener listener() {
        return craftingBenchListener;
    }

    Random craftingRandom() {
        return craftingRandom;
    }

    static float itemTooltipWidth() {
        return TooltipTextSize.large() ? LARGE_TEXT_TOOLTIP_WIDTH : TOOLTIP_WIDTH;
    }

    ItemHoverTooltip.Placement tilePlacement() {
        return geometry.docked() ? ItemHoverTooltip.Placement.CURSOR : ItemHoverTooltip.Placement.BELOW;
    }

    private float socketScreenX() {
        return panelPosition.getX() + geometry.socketX();
    }

    private float socketScreenY() {
        return panelPosition.getY() + panelHeight - geometry.socketY();
    }

    private float detailsHeight() {
        return geometry.detailsHeight(openFlow.showsButton());
    }

    private float detailsArtHeight() {
        return geometry.detailsArtHeight(openFlow.showsButton());
    }

    public void runDebugAction() {
        queue(() -> {
            if (!openFlow.targetOpened() && !isConfirmOpen()) {
                openFlow.debugPressed();
            }
        });
    }

    public Item loaded() {
        return loadedItem;
    }

    public ScreenRect socketBounds() {
        if (!laidOut()) {
            return null;
        }
        float radius = geometry.slotRadius();
        return new ScreenRect(socketScreenX() - radius, socketScreenY() - radius, radius * 2f, radius * 2f);
    }

    public ScreenRect detailsBounds() {
        if (!laidOut() || geometry.embedded()) {
            return null;
        }
        float sceneScale = geometry.sceneScale();
        float platePad = CraftingBenchGeometry.PLATE_PAD;
        float plateWidth = BenchScene.DETAILS_WIDTH * sceneScale + platePad * 2f;
        float plateHeight = detailsArtHeight() * sceneScale + platePad * 2f;
        float plateLeft = panelPosition.getX() + geometry.detailsLeftX() - platePad;
        float plateBottom = panelPosition.getY() + panelHeight - geometry.artY(BenchScene.detailsTop(benchMode)) - detailsArtHeight() * sceneScale - platePad;
        return new ScreenRect(plateLeft, plateBottom, plateWidth, plateHeight);
    }

    public ScreenRect orbitBounds() {
        return tileBounds(spot -> spot.group() == TileGroup.ORBIT);
    }

    private boolean laidOut() {
        return panelPosition != null && panelRoot != null && !isClosing();
    }

    private ScreenRect tileBounds(Predicate<TileSpot> wanted) {
        if (!laidOut() || geometry.embedded()) {
            return null;
        }
        ScreenRect bounds = null;
        float recipesLeft = panelPosition.getX() + geometry.sceneLeft();
        float recipesTop = panelPosition.getY() + panelHeight - geometry.sceneTop();
        for (TileSpot spot : tileSpots) {
            if (wanted.test(spot)) {
                ScreenRect tile = new ScreenRect(recipesLeft + spot.left().in(geometry.spread()), recipesTop - spot.top() - spot.size(), spot.size(),
                        spot.size());
                bounds = bounds == null ? tile : bounds.union(tile);
            }
        }
        return bounds;
    }

    public void load(Item item) {
        load(item, settledItem -> {
        });
    }

    public void load(Item item, Consumer<Item> settled) {
        queue(() -> {
            if (item != loadedItem && (item == null || support().accepts(item)) && !itemBurst.started()) {
                closeConfirm();
                loadedItem = item;
                noticeText = null;
                socketFlair.restartLoad();
                rebuildContent();
            }
            settled.accept(loadedItem);
        });
    }

    void contract(boolean wanted, Runnable settled) {
        queue(() -> {
            closeConfirm();
            hoverTooltip.hide();
            if (wanted) {
                trayDock.close();
            }
            contractWanted = wanted;
            contractSettled = settled;
            if (contractProgress == contractTarget()) {
                settleContraction();
            }
        });
    }

    private void refreshSpreadContents() {
        geometry.refreshContents(support());
        respread();
    }

    private void respread() {
        geometry.respread(contractProgress, trayDock.progress(), trayDock.shownWidth());
    }

    private float contractTarget() {
        return contractWanted ? 1f : 0f;
    }

    boolean reshaping() {
        return contractProgress != contractTarget() || trayDock.reshaping();
    }

    private boolean traysUsable() {
        return !contractWanted && contractProgress == 0f;
    }

    boolean blocksTrays() {
        return openFlow.targetOpened() || isConfirmOpen() || isClosing() || !traysUsable();
    }

    void trayOpened() {
        craftingBenchListener.trayOpened();
    }

    private void advanceContraction(float amount) {
        float target = contractTarget();
        if (contractProgress == target) {
            return;
        }
        float step = amount / CONTRACT_SECONDS;
        contractProgress = contractWanted ? Math.min(target, contractProgress + step) : Math.max(target, contractProgress - step);
        I18n.forGameText(this::applySpread);
        if (contractProgress == target) {
            settleContraction();
        }
    }

    private void settleContraction() {
        Runnable settled = contractSettled;
        contractSettled = null;
        if (settled != null) {
            settled.run();
        }
    }

    void applySpread() {
        float previousArtWidth = geometry.spread().artWidth();
        respread();
        if (recipesElement != null) {
            recipesElement.getPosition().setSize(geometry.spread().artWidth(), BenchScene.ART_HEIGHT * geometry.sceneScale());
        }
        placeTiles();
        if (detailsElement != null) {
            detailsElement.getPosition().inTL(geometry.detailsLeft(), geometry.detailsTop());
        }
        openFlow.reposition();
        if (geometry.spread().artWidth() != previousArtWidth) {
            float width = geometry.fittedPanelWidth();
            reshape(panelLeft + panelWidth - width, width);
            buildHeader();
            rebuildNotice();
            craftingBenchListener.reshaped(panelLeft);
        }
        refreshOpacity();
    }

    public void refresh() {
        queue(() -> {
            ItemStore store = support().store();
            if (loadedItem != null && (store == null || !store.owned().contains(loadedItem))) {
                loadedItem = null;
                closeConfirm();
            }
            buildHeader();
            rebuildContent();
        });
    }

    @Override
    protected void onClose() {
        hoverTooltip.hide();
        trayDock.remove();
        closeMaterials();
        reportBurstMessage();
        craftingBenchListener.closed();
    }

    @Override
    protected void onSwappedOut() {
        closeMaterials();
    }

    private void closeMaterials() {
        if (materialsPanel != null) {
            materialsPanel.close();
            materialsPanel = null;
        }
    }

    @Override
    protected boolean drawsFrame() {
        return !geometry.embedded();
    }

    @Override
    protected void onPressInside() {
        craftingBenchListener.pressedInside();
    }

    @Override
    protected UIComponentAPI[] chromeComponents() {
        return new UIComponentAPI[]{headerElement};
    }

    @Override
    protected UIComponentAPI[] contentComponents() {
        return new UIComponentAPI[]{recipesElement, detailsElement, noticeElement, openFlow.element(), trayDock.listComponent(),
                trayDock.filterComponent()};
    }

    @Override
    public void renderBelow(float alphaMult) {
        super.renderBelow(alphaMult);
        if (panelPosition == null) {
            return;
        }
        float contentAlpha = contentAlpha() * alphaMult;
        if (contentAlpha <= 0f) {
            return;
        }
        if (geometry.embedded()) {
            renderEmbedded(contentAlpha);
            return;
        }
        if (geometry.docked()) {
            float bodyLeft = panelPosition.getX() + 1f;
            float bodyBottom = panelPosition.getY() + 1f;
            float bodyWidth = panelWidth - 2f;
            float bodyHeight = panelHeight - VANILLA_TAB_HEIGHT - 2f;
            GLDraw.fillQuad(bodyLeft, bodyBottom, bodyWidth, bodyHeight, PLATE_COLOR, contentAlpha);
            starfield.renderWindow(bodyLeft, bodyBottom, bodyWidth, bodyHeight, 0f, bodyWidth, contentAlpha);
            GLDraw.innerGlow(bodyLeft, bodyBottom, bodyWidth, bodyHeight, Math.min(bodyWidth, bodyHeight) * VIGNETTE_SHARE, PLATE_COLOR, contentAlpha);
            drawDetailsPlate(contentAlpha);
            trayDock.drawPlate(contentAlpha);
            renderSocket(contentAlpha);
            return;
        }
        float sceneScale = geometry.sceneScale();
        BenchSpread spread = geometry.spread();
        float artLeft = panelPosition.getX() + CraftingBenchGeometry.FRAME_INSET;
        float artBottom = panelPosition.getY() + CraftingBenchGeometry.FRAME_INSET;
        float artWidth = spread.artWidth();
        float fullArtWidth = BenchScene.ART_WIDTH * sceneScale;
        float artHeight = BenchScene.ART_HEIGHT * sceneScale;
        float artShift = spread.artShift();
        if (benchMode.drawsStarfield()) {
            GLDraw.fillQuad(artLeft, artBottom, artWidth, artHeight, PLATE_COLOR, contentAlpha);
            starfield.renderWindow(artLeft + artShift, artBottom, fullArtWidth, artHeight, -artShift, artWidth, contentAlpha);
        } else {
            BenchScene.drawArt(benchMode, artLeft, artBottom, sceneScale, BenchScene.visibleArtLeft(artShift, artWidth, sceneScale), artWidth,
                    contentAlpha);
        }
        float vignette = Math.min(fullArtWidth, artHeight) * VIGNETTE_SHARE;
        GLDraw.innerGlow(artLeft, artBottom, artWidth, artHeight, vignette, PLATE_COLOR, contentAlpha);
        drawDetailsPlate(contentAlpha);
        trayDock.drawPlate(contentAlpha);
        renderSocket(contentAlpha);
    }

    private void drawDetailsPlate(float alpha) {
        float platePad = CraftingBenchGeometry.PLATE_PAD;
        GLDraw.fillQuad(panelPosition.getX() + geometry.detailsLeft() - platePad,
                panelPosition.getY() + panelHeight - geometry.detailsTop() - detailsHeight() - platePad, geometry.detailsWidth() + platePad * 2f,
                detailsHeight() + platePad * 2f, PLATE_COLOR, PLATE_ALPHA * alpha);
    }

    private void renderSocket(float alpha) {
        Color subjectColor = loadedItem == null ? null : loadedItem.frameColor();
        float slotRadius = geometry.slotRadius();
        socketFlair.render(socketScreenX(), socketScreenY(), slotRadius, SkillTreePanelStyle.GLOW_COLOR, subjectColor,
                loadedItem == null ? null : loadedItem.iconPath(), loadedLook, alpha);
        itemBurst.render(socketScreenX(), socketScreenY(), slotRadius, alpha);
        inhibitorOrbit.render(socketScreenX(), socketScreenY(), slotRadius, appliedInhibitors(), alpha);
    }

    private void renderEmbedded(float alpha) {
        float platePad = CraftingBenchGeometry.PLATE_PAD;
        BenchLayout.Rect details = geometry.embeddedLayout().details();
        GLDraw.fillQuad(panelPosition.getX() + details.left() - platePad, panelPosition.getY() + panelHeight - details.bottom() - platePad,
                details.width() + platePad * 2f, details.height() + platePad * 2f, PLATE_COLOR, PLATE_ALPHA * alpha);
        openFlow.renderEmbeddedFx(alpha);
        Color subjectColor = loadedItem == null ? null : loadedItem.frameColor();
        float slotRadius = geometry.slotRadius();
        socketFlair.render(socketScreenX(), socketScreenY(), slotRadius, SkillTreePanelStyle.GLOW_COLOR, subjectColor,
                loadedItem == null ? null : loadedItem.iconPath(), loadedLook, alpha);
        itemBurst.render(socketScreenX(), socketScreenY(), slotRadius, alpha);
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (!isClosing()) {
            for (InputEventAPI event : events) {
                if (!event.isConsumed() && TooltipExpansion.isToggle(event)) {
                    TooltipExpansion.toggle();
                    event.consume();
                }
            }
        }
        if (!isClosing() && panelPosition != null && craftingBenchListener.offersItemPicker()) {
            for (InputEventAPI event : events) {
                if (!event.isConsumed() && event.isLMBDownEvent() && insideSocket(event.getX(), event.getY())) {
                    event.consume();
                    queue(this::requestItem);
                }
            }
        }
        super.processInput(events);
    }

    private boolean insideSocket(float x, float y) {
        float dx = x - socketScreenX();
        float dy = y - socketScreenY();
        float radius = geometry.slotRadius() * BenchScene.SOCKET_CLICK_SHARE;
        return dx * dx + dy * dy <= radius * radius;
    }

    private void requestItem() {
        hoverTooltip.hide();
        craftingBenchListener.requestItem();
    }

    @Override
    protected void advanceOpen(float amount) {
        advanceContraction(amount);
        trayDock.advance(amount);
        super.advanceOpen(amount);
        if (!openReported && contentAlpha() >= 1f && !reshaping()) {
            openReported = true;
            hoverTooltip.hide();
            craftingBenchListener.opened();
        }
        if (detailsShowRollRanges != TooltipExpansion.isExpandedOrHeld()) {
            rebuildDetails();
            refreshOpacity();
        }
    }

    @Override
    protected void advanceAlways(float amount) {
        socketFlair.advance(amount, loadedItem != null);
        itemBurst.advance(amount);
        if (itemBurst.finished()) {
            reportBurstMessage();
        }
        starfield.advance(amount);
        openFlow.advance(amount);
        if (!activeInhibitors.isEmpty()) {
            inhibitorOrbit.advance(amount);
        }
    }

    @Override
    public void buttonPressed(Object id) {
        queue(() -> handleButton(id));
    }

    private void handleButton(Object id) {
        if (id == Control.CLOSE && itemBurst.started()) {
            close();
            return;
        }
        if (openFlow.targetOpened() || isConfirmOpen()) {
            return;
        }
        if (id == Control.CLOSE) {
            close();
        } else if (id == Control.TUTORIAL && !reshaping()) {
            hoverTooltip.hide();
            craftingBenchListener.replayTutorial();
        } else if (id == Control.PICK) {
            requestItem();
        } else {
            openFlow.buttonPressed(id);
        }
    }

    public boolean isTyping() {
        return trayDock.isTyping();
    }

    public boolean escape() {
        if (!isConfirmOpen()) {
            return false;
        }
        queue(this::closeConfirm);
        return true;
    }

    @Override
    protected float confirmWidth() {
        return Math.min(CONFIRM_WIDTH, panelWidth - PAD * 2f);
    }

    private void tileClicked(CraftingMaterialFamily craftingItem, boolean skipConfirm) {
        hoverTooltip.hide();
        if (openFlow.targetOpened() || isConfirmOpen() || reshaping() || !usable(craftingItem)) {
            return;
        }
        if (skipConfirm) {
            applyUse(craftingItem);
        } else {
            openUseConfirm(craftingItem);
        }
    }

    private void tileRightClicked(GrowableMaterial material, boolean skipConfirm) {
        hoverTooltip.hide();
        if (openFlow.targetOpened() || isConfirmOpen() || reshaping() || !growable(material)) {
            return;
        }
        if (skipConfirm) {
            applyGrowth(material);
        } else {
            openGrowConfirm(material);
        }
    }

    private void openUseConfirm(CraftingMaterialFamily craftingItem) {
        Set<CraftingInhibitor> spentInhibitors = ItemCrafting.inhibitorsSpentBy(craftingItem, loadedItem, appliedInhibitors());
        String name = recipeName(craftingItem);
        openFittedConfirm(
                element -> writeCraftConfirm(element, Translation.msg("ui.craftingBench.confirm.useTitle").arg("name", name).arg("target", loadedItem.name()).text(),
                        null, spentInhibitors),
                "ui.craftingBench.confirm.use", "ui.craftingBench.confirm.cancel", () -> {
                    if (usable(craftingItem)) {
                        applyUse(craftingItem);
                    }
                });
    }

    private void openGrowConfirm(GrowableMaterial material) {
        openFittedConfirm(
                element -> writeCraftConfirm(element, Translation.msg("ui.craftingBench.confirm.growTitle").arg("name", recipeName(material)).text(),
                        StyledText.of(Translation.msg("ui.craftingBench.confirm.growBody").arg("cost", material.feedstockCost()).arg("feedstock", ItemCrafting.feedstock(playerMaterials())).text()),
                        Set.of()),
                "ui.craftingBench.confirm.grow", "ui.craftingBench.confirm.cancel", () -> {
                    if (growable(material)) {
                        applyGrowth(material);
                    }
                });
    }

    private void writeCraftConfirm(TooltipMakerAPI element, String title, StyledText body, Set<CraftingInhibitor> spentInhibitors) {
        VanillaText.plainPara(element, title, 0f, Misc.getBasePlayerColor());
        if (body != null) {
            VanillaText.addPara(element, body, LINE_PAD * 2f, Misc.getTextColor());
        }
        for (CraftingInhibitor inhibitor : spentInhibitors) {
            String inhibitorName = MaterialItems.displayName(inhibitor.itemId());
            VanillaText.plainPara(element, Translation.msg("ui.craftingBench.confirm.inhibitorSpent").arg("article", IndefiniteArticle.before(inhibitorName))
                    .arg("name", inhibitorName).text(), LINE_PAD * 2f, Misc.getHighlightColor());
        }
        if (SKIP_HINTS_SHOWN.get() < SKIP_HINT_SHOWINGS) {
            SKIP_HINTS_SHOWN.incrementAndGet();
            VanillaText.plainPara(element, Translation.text("ui.craftingBench.confirm.skipHint"), LINE_PAD * 2f, Misc.getGrayColor());
        }
    }

    private boolean growable(GrowableMaterial material) {
        if (!material.growable()) {
            showNotice(Translation.msg("ui.craftingBench.notice.notGrowable").arg("name", recipeName(material)).text());
            return false;
        }
        CraftingMaterials materials = playerMaterials();
        int ownedFeedstock = ItemCrafting.feedstock(materials);
        if (ownedFeedstock < material.feedstockCost()) {
            showNotice(Translation.msg("ui.craftingBench.notice.notEnoughFeedstock").arg("cost", material.feedstockCost()).arg("feedstock", ownedFeedstock)
                    .arg("name", recipeName(material)).text());
            return false;
        }
        return true;
    }

    private void applyGrowth(GrowableMaterial material) {
        if (!ItemCrafting.grow(material, playerMaterials())) {
            return;
        }
        noticeText = null;
        SkillTreeSounds.crafted();
        socketFlair.flash(SkillTreePanelStyle.GLOW_COLOR);
        afterChange();
    }

    private boolean usable(CraftingMaterialFamily craftingItem) {
        CraftingMaterials materials = playerMaterials();
        BenchModeSupport.Refusal refusal = support().refusal(craftingItem, loadedItem, support().store(), materials, allowedUniques(), appliedInhibitors());
        if (refusal.checksInhibitors() && droppedMissingInhibitors(materials)) {
            return false;
        }
        if (refusal.allowed()) {
            return true;
        }
        showNotice(refusalText(craftingItem, refusal.verdict()));
        return false;
    }

    private Set<CraftingInhibitor> appliedInhibitors() {
        return support().usesInhibitors() ? activeInhibitors.view() : Set.of();
    }

    private boolean droppedMissingInhibitors(CraftingMaterials materials) {
        if (!support().usesInhibitors()) {
            return false;
        }
        List<CraftingInhibitor> missingInhibitors = activeInhibitors.dropMissing(materials::count);
        if (missingInhibitors.isEmpty()) {
            return false;
        }
        showNotice(Translation.msg("ui.craftingBench.notice.inhibitorMissing").arg("name", MaterialItems.displayName(missingInhibitors.get(0).itemId())).text());
        return true;
    }

    private String refusalText(CraftingMaterialFamily craftingItem, UseVerdict verdict) {
        return verdict.text(MaterialItems.displayName(craftingItem.itemId()), loadedItem == null ? "" : loadedItem.name());
    }

    BenchModeSupport support() {
        return BenchModes.of(benchMode);
    }

    private void applyUse(CraftingMaterialFamily craftingItem) {
        Set<CraftingInhibitor> spentInhibitors = ItemCrafting.inhibitorsSpentBy(craftingItem, loadedItem, appliedInhibitors());
        BenchModeSupport.Use used = support().use(craftingItem, loadedItem, support().store(), playerMaterials(), craftingRandom,
                allowedUniques(), appliedInhibitors());
        if (used == null) {
            showNotice(refusalText(craftingItem, support().cannotUse()));
            return;
        }
        activeInhibitors.spend(spentInhibitors);
        loadedItem = used.selectedAfter();
        noticeText = null;
        SkillTreeSounds.socketed();
        socketFlair.flash(used.result().frameColor());
        afterChange();
    }

    private void showNotice(String text) {
        noticeText = text;
        noticeIsWarning = false;
        rebuildNotice();
        refreshOpacity();
    }

    void showWarning(String text) {
        noticeText = text;
        noticeIsWarning = true;
        rebuildNotice();
        refreshOpacity();
    }

    private void afterChange() {
        noticeIsWarning = false;
        buildHeader();
        rebuildContent();
        craftingBenchListener.changed(loadedItem);
    }

    private static Predicate<ItemDefinition> allowedUniques() {
        return ItemUnlock.craftableUniques(Global.getSector());
    }

    @Override
    protected void build() {
        buildHeader();
        rebuildContent();
    }

    private void buildHeader() {
        if (geometry.embedded()) {
            return;
        }
        TooltipMakerAPI element = startHeader(support().titleKey(), "ui.craftingBench.close", Control.CLOSE);
        if (looksVanilla()) {
            float countsWidth = addVanillaCraftingBenchCounts(element);
            headerNoticeLeft = PAD;
            headerNoticeRight = Math.max(headerNoticeLeft, panelWidth - countsWidth - PAD);
            headerElement = finishHeader(element, headerElement);
            return;
        }
        float feedstockRight = closeButtonRoom() + GAP;
        if (craftingBenchListener.offersTutorial()) {
            element.addButton(Translation.text("ui.tutorial.replayButton"), Control.TUTORIAL, HEADER_BUTTON_HEIGHT, HEADER_BUTTON_HEIGHT, 0f)
                    .getPosition().inTR(feedstockRight, 0f);
            element.addTooltipToPrevious(new GameTextTooltip(TOOLTIP_WIDTH, tooltip -> {
                VanillaText.plainPara(tooltip, Translation.text("ui.tutorial.replayTitle"), 0f, Misc.getBasePlayerColor());
                VanillaText.plainPara(tooltip, Translation.text("ui.tutorial.craftingBench.replayBody"), LINE_PAD * 2f, Misc.getGrayColor());
            }), TooltipMakerAPI.TooltipLocation.BELOW);
            feedstockRight += HEADER_BUTTON_HEIGHT + GAP * 2f;
        }
        if (craftingBenchListener.offersItemPicker()) {
            element.addButton(Translation.text("ui.craftingBench.pickItem"), Control.PICK, PICK_BUTTON_WIDTH, HEADER_BUTTON_HEIGHT, 0f)
                    .getPosition().inTR(feedstockRight, 0f);
            feedstockRight += PICK_BUTTON_WIDTH + GAP * 2f;
        }
        float countsReach = addCraftingBenchFeedstockCounts(element, feedstockRight);
        String titleKey = support().titleKey();
        float titleWidth = titleKey == null ? 0f : Global.getSettings().computeStringWidth(Translation.text(titleKey), Fonts.ORBITRON_20AABOLD);
        headerNoticeLeft = PAD + titleWidth + GAP * 2f;
        headerNoticeRight = Math.max(headerNoticeLeft, PAD + innerWidth() - countsReach);
        headerElement = finishHeader(element, headerElement);
    }

    private void rebuildContent() {
        rebuildTiles();
        trayDock.rebuild();
        rebuildDetails();
        rebuildNotice();
        openFlow.rebuild();
        refreshOpacity();
    }

    void showOpenedItem(Item itemAfter) {
        loadedItem = itemAfter;
        noticeText = null;
        afterChange();
    }

    void burstDestroyedItem(String message) {
        SkillTreeSounds.itemDestroyed();
        burstMessage = message;
        itemBurst.start(craftingRandom.nextLong());
        loadedItem = null;
        rebuildContent();
        craftingBenchListener.changed(null);
    }

    private void reportBurstMessage() {
        if (burstMessage == null) {
            return;
        }
        String message = burstMessage;
        burstMessage = null;
        craftingBenchListener.targetOpened(message);
    }

    private void rebuildTiles() {
        hoverTooltip.hide();
        trayDock.keepOnly(support().trays());
        refreshSpreadContents();
        if (geometry.embedded()) {
            rebuildMaterials();
            return;
        }
        float sceneScale = geometry.sceneScale();
        float artHeight = BenchScene.ART_HEIGHT * sceneScale;
        TooltipMakerAPI element = panelRoot.createUIElement(geometry.spread().artWidth(), artHeight, false);
        tileSpots.clear();
        CraftingMaterials materials = playerMaterials();
        BenchModeSupport support = support();
        List<CraftingMaterialFamily> shownCraftingItems = support.craftingItems();
        List<CraftingMaterialFamily> orbitCraftingItems = shownCraftingItems.stream().filter(support::inOrbit).toList();
        List<CraftingMaterialFamily> columnCraftingItems = shownCraftingItems.stream().filter(craftingItem -> !support.inOrbit(craftingItem)).toList();
        float tileSize = geometry.tileSize();
        OrbitShape shape = geometry.orbitShape();
        float socketY = shape.socketY() * sceneScale;
        for (int i = 0; i < orbitCraftingItems.size(); i++) {
            float angle = shape.tileAngle(i, orbitCraftingItems.size());
            float socketOffsetX = shape.radiusX() * sceneScale * (float) Math.cos(angle) - tileSize / 2f;
            float tileCentreY = socketY - shape.radiusY() * sceneScale * (float) Math.sin(angle);
            addTile(element, orbitCraftingItems.get(i), placed -> placed.socketX() + socketOffsetX, tileCentreY - tileSize / 2f, tileSize, materials, TileGroup.ORBIT);
        }
        float columnGap = BenchScene.COLUMN_GAP * sceneScale;
        for (int i = 0; i < columnCraftingItems.size(); i++) {
            float tileTop = CraftingBenchGeometry.columnTileTop(i, columnCraftingItems.size(), socketY, tileSize, columnGap, artHeight);
            addTile(element, columnCraftingItems.get(i), BenchSpread::columnLeft, tileTop, tileSize, materials, TileGroup.COLUMN);
        }
        List<BenchTray> offeredTrays = geometry.offersTrays() ? support.trays() : List.of();
        for (int i = 0; i < offeredTrays.size(); i++) {
            float tileTop = CraftingBenchGeometry.columnTileTop(i, offeredTrays.size(), socketY, tileSize, columnGap, artHeight);
            addTrayControl(element, offeredTrays.get(i), tileTop, tileSize);
        }
        recipesElement = replaceElement(recipesElement, element, geometry.sceneLeft(), geometry.sceneTop());
    }

    private void addTrayControl(TooltipMakerAPI element, BenchTray tray, float tileTop, float tileSize) {
        CraftingBenchTile control = CraftingBenchTile.entry(BenchTrayEntry.shownIcons(tray.iconPaths()), null, this::traysUsable,
                () -> trayDock.isOpen(tray), tileHandler(tray, anchor -> trayDock.showControlTooltip(tray, anchor), skipConfirm -> trayDock.toggle(tray),
                        skipConfirm -> {
                        }));
        PositionAPI tile = element.addCustom(Global.getSettings().createCustom(tileSize, tileSize, control), 0f).getPosition();
        tileSpots.add(new TileSpot(tile, null, BenchSpread::controlsLeft, tileTop, tileSize, TileGroup.TRAY));
        tile.inTL(geometry.spread().controlsLeft(), tileTop);
    }

    public void closeTrays() {
        queue(trayDock::close);
    }

    private void placeTiles() {
        for (TileSpot spot : tileSpots) {
            float tileLeft = spot.left().in(geometry.spread());
            spot.tile().inTL(tileLeft, spot.top());
            if (spot.count() != null) {
                placeCount(spot.count(), tileLeft, spot.top(), spot.size());
            }
        }
    }

    private void rebuildMaterials() {
        if (isClosing()) {
            return;
        }
        CraftingMaterials materials = playerMaterials();
        List<SectionedTileGrid.Tile> craftingItemTiles = new ArrayList<>();
        for (CraftingMaterialFamily craftingItem : support().craftingItems()) {
            craftingItemTiles.add(new SectionedTileGrid.Tile(craftingItemTile(craftingItem, materials), materials.count(craftingItem.itemId())));
        }
        List<SectionedTileGrid.Section> sections = new ArrayList<>();
        sections.add(new SectionedTileGrid.Section(Translation.text("ui.craftingBench.materials.craftingItems"), Misc.getBasePlayerColor(), craftingItemTiles));
        if (materialsPanel == null) {
            materialsPanel = BenchMaterialsPanel.open(hostPanel, geometry.embeddedLayout().materials(), sections, () -> queue(hoverTooltip::hide));
        } else {
            materialsPanel.show(sections);
        }
    }

    private TileInput.Handler craftingItemHandler(CraftingMaterialFamily craftingItem) {
        return tileHandler(craftingItem, anchor -> showTooltip(craftingItem, anchor), skipConfirm -> tileClicked(craftingItem, skipConfirm),
                skipConfirm -> tileRightClicked(craftingItem, skipConfirm));
    }

    private void addSpot(TooltipMakerAPI element, CustomPanelAPI tilePanel, CraftingMaterialFamily craftingItem, TileLeft tileLeft, float tileTop,
                         float tileSize, CraftingMaterials materials, TileGroup group) {
        PositionAPI tile = element.addCustom(tilePanel, 0f).getPosition();
        PositionAPI count = addCount(element, craftingItem.itemId(), tileSize, materials, geometry.docked() ? Fonts.ORBITRON_20AA : Fonts.ORBITRON_12);
        tileSpots.add(new TileSpot(tile, count, tileLeft, tileTop, tileSize, group));
        float left = tileLeft.in(geometry.spread());
        tile.inTL(left, tileTop);
        placeCount(count, left, tileTop, tileSize);
    }

    private CraftingBenchTile craftingItemTile(CraftingMaterialFamily craftingItem, CraftingMaterials materials) {
        boolean owned = materials.count(craftingItem.itemId()) > 0;
        return CraftingBenchTile.usable(recipeIcons(craftingItem), recipeLook(craftingItem), () -> owned, craftingItemHandler(craftingItem));
    }

    private void toggleInhibitor(CraftingInhibitor inhibitor) {
        hoverTooltip.hide();
        if (openFlow.targetOpened() || isConfirmOpen()) {
            return;
        }
        String inhibitorName = MaterialItems.displayName(inhibitor.itemId());
        String noticeKey = switch (activeInhibitors.toggle(inhibitor, playerMaterials().count(inhibitor.itemId()))) {
            case OFF -> "ui.craftingBench.notice.inhibitorOff";
            case NONE_OWNED -> inhibitor.growable() ? "ui.craftingBench.notice.noneOwned" : "ui.craftingBench.notice.noneFound";
            case FULL -> "ui.craftingBench.notice.inhibitorsFull";
            case ON -> inhibitorOnKey(inhibitor);
        };
        String inhibitedTagName = inhibitor.inhibitsTag() ? ThemeTags.displayName(inhibitor.inhibitedTag()).toLowerCase(Locale.ROOT) : "";
        showNotice(Translation.msg(noticeKey).arg("name", inhibitorName).arg("count", activeInhibitors.maxActive()).arg("tag", inhibitedTagName).text());
    }

    static String inhibitorOnKey(CraftingInhibitor inhibitor) {
        return "ui.craftingBench.notice.inhibitorOn." + (inhibitor.inhibitsTag() ? "tag" : inhibitor.name().toLowerCase(Locale.ROOT));
    }

    TileInput.Handler tileHandler(Object tooltipKey, Consumer<PositionAPI> showTooltip, Consumer<Boolean> clicked, Consumer<Boolean> rightClicked) {
        return TileInput.Handler.of(tilePosition -> queueHoverTooltip(() -> showTooltip.accept(tilePosition)),
                () -> queueHoverLeave(tooltipKey), () -> {
            boolean skipConfirm = ctrlHeld();
            queue(() -> clicked.accept(skipConfirm));
            return true;
        }, () -> {
            boolean skipConfirm = ctrlHeld();
            queue(() -> rightClicked.accept(skipConfirm));
            return true;
        });
    }

    private static PositionAPI addCount(TooltipMakerAPI element, String itemId, float tileSize, CraftingMaterials materials, String font) {
        int ownedCount = materials.count(itemId);
        Color countColor = ownedCount > 0 ? Misc.getBrightPlayerColor() : Misc.getGrayColor();
        element.setParaFont(font);
        LabelAPI countLabel = VanillaText.plainPara(element, String.valueOf(ownedCount), 0f, countColor);
        countLabel.setAlignment(Alignment.RMID);
        PositionAPI count = countLabel.autoSizeToWidth(tileSize - COUNT_INSET * 2f);
        element.setParaFontDefault();
        return count;
    }

    private static void placeCount(PositionAPI count, float tileLeft, float tileTop, float tileSize) {
        count.inTL(tileLeft + COUNT_INSET, tileTop + tileSize - count.getHeight() - COUNT_INSET);
    }

    private void addTile(TooltipMakerAPI element, CraftingMaterialFamily craftingItem, TileLeft tileLeft, float tileTop, float tileSize,
                         CraftingMaterials materials, TileGroup group) {
        CustomPanelAPI tilePanel = Global.getSettings().createCustom(tileSize, tileSize, craftingItemTile(craftingItem, materials));
        addSpot(element, tilePanel, craftingItem, tileLeft, tileTop, tileSize, materials, group);
    }

    private void showTooltip(CraftingMaterialFamily craftingItem, PositionAPI anchor) {
        hoverTooltip.show(craftingItem, itemTooltipWidth(), (element, expanded) -> writeTooltip(element, craftingItem), anchor,
                tilePlacement(), PAD);
    }

    private void writeTooltip(TooltipMakerAPI element, CraftingMaterialFamily craftingItem) {
        TooltipTextSize.applyNameFont(element);
        VanillaText.plainPara(element, recipeName(craftingItem), 0f, Misc.getBrightPlayerColor());
        TooltipTextSize.applyBodyFont(element);
        VanillaText.addPara(element, support().craftingItemDescription(craftingItem), GAP, Misc.getTextColor());
        VanillaText.addLines(element, support().craftingItemLines(craftingItem), GAP, Misc.getTextColor());
        for (String line : tooltipHints(craftingItem)) {
            VanillaText.plainPara(element, line, GAP, Misc.getGrayColor());
        }
    }

    private List<String> tooltipHints(CraftingMaterialFamily craftingItem) {
        List<String> hints = new ArrayList<>();
        int ownedCount = playerMaterials().count(craftingItem.itemId());
        hints.add(Translation.msg("ui.craftingBench.tile.inStorage").arg("count", ownedCount).text());
        if (ownedCount == 0) {
            if (craftingItem.growable()) {
                hints.add(Translation.text("ui.craftingBench.tile.noneOwned"));
            }
        } else {
            BenchModeSupport.Refusal refusal = support().refusal(craftingItem, loadedItem, support().store(), playerMaterials(), allowedUniques(),
                    appliedInhibitors());
            hints.add(refusal.allowed()
                    ? Translation.msg(support().useHintKey()).arg("target", loadedItem.name()).text() : refusalText(craftingItem, refusal.verdict()));
        }
        hints.add(growHint(craftingItem));
        return hints;
    }

    static String growHint(GrowableMaterial material) {
        return material.growable()
                ? Translation.msg("ui.craftingBench.tile.grow").arg("cost", material.feedstockCost()).text()
                : Translation.text("ui.craftingBench.tile.notGrowable");
    }

    private static List<String> recipeIcons(CraftingMaterialFamily craftingItem) {
        String iconPath = MaterialItems.loadedIconPath(craftingItem.itemId());
        return List.of(iconPath == null ? FALLBACK_ICON : iconPath);
    }

    private static CargoIconLook recipeLook(CraftingMaterialFamily craftingItem) {
        return CargoIconLooks.forMaterial(craftingItem.itemId());
    }

    private static String recipeName(GrowableMaterial material) {
        return MaterialItems.displayName(material.itemId());
    }

    private void rebuildDetails() {
        loadedLook = CargoIconLooks.forItem(loadedItem);
        detailsShowRollRanges = TooltipExpansion.isExpandedOrHeld();
        BenchLayout embeddedLayout = geometry.embeddedLayout();
        float detailsWidth = embeddedLayout != null ? embeddedLayout.details().width() : geometry.detailsWidth();
        float detailsHeight = embeddedLayout != null ? embeddedLayout.details().height() : detailsHeight();
        TooltipMakerAPI element = panelRoot.createUIElement(detailsWidth, detailsHeight, true);
        CraftingBenchDetails.write(element, loadedItem, support(), embeddedLayout == null, detailsShowRollRanges, detailsWidth);
        float detailsLeft = embeddedLayout != null ? embeddedLayout.details().left() : geometry.detailsLeft();
        float detailsTop = embeddedLayout != null ? embeddedLayout.details().top() : geometry.detailsTop();
        detailsElement = placedComponent(replaceElement(detailsElement, element, detailsLeft, detailsTop));
    }

    void rebuildNotice() {
        BenchLayout.Rect notice = geometry.embedded() ? geometry.embeddedLayout().notice() : benchNotice();
        TooltipMakerAPI element = panelRoot.createUIElement(notice.width(), notice.height(), false);
        boolean hostShowsNotice = craftingBenchListener.showsNotice(noticeText, noticeIsWarning);
        if (noticeText != null && !hostShowsNotice) {
            Color noticeColor = noticeIsWarning ? Misc.getNegativeHighlightColor() : Misc.getPositiveHighlightColor();
            CraftingBenchDetails.centred(VanillaText.plainPara(element, noticeText, 0f, noticeColor));
        }
        noticeElement = replaceElement(noticeElement, element, notice.left(), notice.top());
    }

    private BenchLayout.Rect benchNotice() {
        if (looksVanilla()) {
            return new BenchLayout.Rect(headerNoticeLeft, 0f, headerNoticeRight - headerNoticeLeft, VANILLA_TAB_HEIGHT);
        }
        return new BenchLayout.Rect(headerNoticeLeft, PAD + FEEDSTOCK_TEXT_TOP, headerNoticeRight - headerNoticeLeft, HEADER_HEIGHT - FEEDSTOCK_TEXT_TOP);
    }

    private final class TrayContext implements BenchTrayContext {

        @Override
        public Item loaded() {
            return loadedItem;
        }

        @Override
        public CraftingMaterials materials() {
            return playerMaterials();
        }

        @Override
        public Set<CraftingInhibitor> activeInhibitors() {
            return activeInhibitors.view();
        }

        @Override
        public Random random() {
            return craftingRandom;
        }

        @Override
        public boolean busy() {
            return openFlow.targetOpened() || isConfirmOpen() || isClosing() || reshaping();
        }

        @Override
        public void useCraftingItem(CraftingMaterialFamily craftingItem, boolean skipConfirm) {
            tileClicked(craftingItem, skipConfirm);
        }

        @Override
        public void growMaterial(GrowableMaterial material, boolean skipConfirm) {
            tileRightClicked(material, skipConfirm);
        }

        @Override
        public void toggleInhibitor(CraftingInhibitor inhibitor) {
            CraftingBenchPanel.this.toggleInhibitor(inhibitor);
        }

        @Override
        public void writeCraftingItemTooltip(TooltipMakerAPI tooltip, CraftingMaterialFamily craftingItem) {
            writeTooltip(tooltip, craftingItem);
        }

        @Override
        public boolean droppedMissingInhibitors() {
            return CraftingBenchPanel.this.droppedMissingInhibitors(playerMaterials());
        }

        @Override
        public void confirmCraft(String title, StyledText body, Set<CraftingInhibitor> spentInhibitors, Runnable confirmed) {
            openFittedConfirm(
                    element -> writeCraftConfirm(element, title, body, spentInhibitors),
                    "ui.craftingBench.confirm.use", "ui.craftingBench.confirm.cancel", () -> {
                        if (loadedItem != null) {
                            confirmed.run();
                        }
                    });
        }

        @Override
        public void crafted(Item selectedAfter, Color flash, Set<CraftingInhibitor> spentInhibitors) {
            activeInhibitors.spend(spentInhibitors);
            loadedItem = selectedAfter;
            noticeText = null;
            SkillTreeSounds.socketed();
            socketFlair.flash(flash == null ? SkillTreePanelStyle.GLOW_COLOR : flash);
            afterChange();
        }

        @Override
        public void notice(String text) {
            showNotice(text);
        }
    }
}
