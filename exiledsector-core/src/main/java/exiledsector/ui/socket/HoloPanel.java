package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.ui.ScreenRect;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.VanillaText;
import exiledsector.ui.util.FramedPanelPlugin;
import exiledsector.ui.util.HoloFrame;
import exiledsector.ui.util.Rects;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;

abstract class HoloPanel extends BaseCustomUIPanelPlugin {

    static final float PAD = 12f;
    static final float GAP = 6f;
    static final float LINE_PAD = 3f;
    static final float HEADER_HEIGHT = 28f;
    static final float HEADER_BUTTON_HEIGHT = 24f;
    static final float CLOSE_BUTTON_WIDTH = 70f;
    private static final float FEEDSTOCK_ICON_SIZE = 24f;
    static final float FEEDSTOCK_TEXT_TOP = 5f;
    private static final float FEEDSTOCK_TOOLTIP_WIDTH = 300f;
    private static final DomainContributions<String> DOMAIN_FEEDSTOCKS = new DomainContributions<>(ExiledSectorDomain::craftingBenchFeedstockIds);
    private static final float CONFIRM_BUTTON_HEIGHT = 26f;
    private static final float TAB_TEXT_PADDING = 24f;
    private static final float NARROW_TAB_TEXT_PADDING = 16f;
    static final List<String> TAB_FONTS = List.of(Fonts.ORBITRON_20AABOLD, Fonts.ORBITRON_20AA, Fonts.ORBITRON_12);
    static final float FEEDSTOCK_ROOM = 80f;

    private record TabButton(SocketPanelTab tab) {
    }

    private static final class ConfirmDialog {

        private final Runnable onClosed;

        private ConfirmDialog(Runnable onClosed) {
            this.onClosed = onClosed;
        }
    }

    private record ConfirmButton(ConfirmDialog dialog, Runnable action) {
    }

    protected final CustomPanelAPI hostPanel;
    protected final ItemHoverTooltip hoverTooltip;
    private final HoloFrame panelFrame;
    private final List<Runnable> queuedActions = new ArrayList<>();
    protected CustomPanelAPI panelRoot;
    protected PositionAPI panelPosition;
    protected float panelLeft;
    protected float panelTop;
    protected float panelWidth;
    protected float panelHeight;
    private CustomPanelAPI confirmPanel;
    private CustomPanelAPI confirmBlocker;
    private ConfirmDialog openDialog;
    private boolean closing;
    private Consumer<SocketPanelTab> tabListener;
    private Set<SocketPanelTab> shownTabs = EnumSet.allOf(SocketPanelTab.class);
    private ButtonAPI activeTabButton;

    HoloPanel(CustomPanelAPI hostPanel) {
        this.hostPanel = hostPanel;
        this.hoverTooltip = new ItemHoverTooltip(hostPanel);
        this.panelFrame = new HoloFrame(HoloFrame.Look.VANILLA_HOST);
    }

    final void attach(float left, float top, float width, float height, boolean instantly) {
        panelLeft = left;
        panelTop = top;
        panelWidth = width;
        panelHeight = height;
        panelRoot = Global.getSettings().createCustom(width, height, this);
        hostPanel.addComponent(panelRoot).inTL(left, top);
        I18n.forGameText(this::build);
        if (instantly) {
            panelFrame.openInstantly();
        } else {
            panelFrame.open();
        }
        refreshOpacity();
    }

    final void attach(SocketPanelPlacement placement) {
        attach(placement.panelLeft(), placement.panelTop(), placement.panelWidth(), placement.panelHeight(), placement.instantly());
    }

    protected abstract void build();

    final void reattach(float left, float top, float width, float height) {
        hostPanel.removeComponent(panelRoot);
        panelLeft = left;
        panelTop = top;
        panelWidth = width;
        panelHeight = height;
        panelRoot = Global.getSettings().createCustom(width, height, this);
        hostPanel.addComponent(panelRoot).inTL(left, top);
    }

    final void reshape(float left, float width) {
        panelLeft = left;
        panelWidth = width;
        if (panelRoot != null) {
            panelRoot.getPosition().setSize(width, panelHeight);
            panelRoot.getPosition().inTL(left, panelTop);
        }
    }

    final void moveTo(float left, float top) {
        panelLeft = left;
        panelTop = top;
        if (panelRoot != null) {
            hoverTooltip.hide();
            panelRoot.getPosition().inTL(left, top);
        }
    }

    protected float innerWidth() {
        return panelWidth - PAD * 2f;
    }

    protected SocketPanelTab tab() {
        return null;
    }

    protected void rebuildHeader() {
    }

    protected float headerToolsWidth() {
        return 0f;
    }

    public final void setTabListener(Consumer<SocketPanelTab> listener) {
        if (listener == tabListener) {
            return;
        }
        tabListener = listener;
        if (panelRoot != null) {
            queue(this::rebuildHeader);
        }
    }

    public final void setShownTabs(Set<SocketPanelTab> tabs) {
        Set<SocketPanelTab> wanted = tabs == null || tabs.isEmpty() ? EnumSet.allOf(SocketPanelTab.class) : EnumSet.copyOf(tabs);
        if (wanted.equals(shownTabs)) {
            return;
        }
        shownTabs = wanted;
        if (panelRoot != null && tabListener != null) {
            queue(this::rebuildHeader);
        }
    }

    public final void swapOut() {
        if (panelRoot == null || closing) {
            return;
        }
        closing = true;
        hoverTooltip.hide();
        removeConfirm();
        onSwappedOut();
        hostPanel.removeComponent(panelRoot);
        panelRoot = null;
    }

    protected void onSwappedOut() {
    }

    protected abstract UIComponentAPI[] chromeComponents();

    protected abstract UIComponentAPI[] contentComponents();

    protected abstract void onClose();

    protected void onScrollInside() {
        queue(hoverTooltip::hide);
    }

    protected void onPressInside() {
    }

    protected void advanceAlways(float amount) {
    }

    protected void advanceOpen(float amount) {
        hoverTooltip.refreshIfExpansionChanged();
    }

    public final void close() {
        if (panelRoot == null || closing) {
            return;
        }
        closing = true;
        panelFrame.close();
        refreshOpacity();
        onClose();
    }

    public final boolean isVisible() {
        return panelRoot != null;
    }

    final boolean isClosing() {
        return closing;
    }

    public boolean contains(float x, float y) {
        return panelRoot != null && !closing && Rects.contains(panelPosition, x, y);
    }

    public ScreenRect screenBounds() {
        if (panelRoot == null || closing || panelPosition == null) {
            return null;
        }
        return ScreenRect.of(panelPosition);
    }

    final void queue(Runnable action) {
        queuedActions.add(action);
    }

    final IconTileCell.Hooks tooltipTile(Object tooltipKey, Consumer<PositionAPI> showTooltip, Runnable click) {
        return new IconTileCell.Hooks(() -> queue(click), tilePosition -> queueHoverTooltip(() -> showTooltip.accept(tilePosition)),
                () -> queueHoverLeave(tooltipKey));
    }

    final void queueHoverTooltip(Runnable showTooltip) {
        queue(() -> {
            if (closing || isConfirmOpen()) {
                hoverTooltip.hide();
            } else {
                showTooltip.run();
            }
        });
    }

    final void queueHoverLeave(Object tooltipKey) {
        queue(() -> hoverTooltip.hideIfShowing(tooltipKey));
    }

    final void refreshOpacity() {
        float chromeOpacity = panelFrame.chromeAlpha();
        for (UIComponentAPI component : chromeComponents()) {
            if (component != null) {
                component.setOpacity(chromeOpacity);
            }
        }
        float contentOpacity = panelFrame.contentAlpha();
        for (UIComponentAPI component : contentComponents()) {
            if (component != null) {
                component.setOpacity(contentOpacity);
            }
        }
        if (confirmPanel != null) {
            confirmPanel.setOpacity(contentOpacity);
            confirmBlocker.setOpacity(contentOpacity);
        }
    }

    final float contentAlpha() {
        return panelFrame.contentAlpha();
    }

    @Override
    public void positionChanged(PositionAPI panelPosition) {
        this.panelPosition = panelPosition;
    }

    protected boolean drawsFrame() {
        return true;
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (panelPosition == null || !drawsFrame()) {
            return;
        }
        panelFrame.render(panelPosition.getX(), panelPosition.getY(), panelPosition.getWidth(), panelPosition.getHeight(),
                SkillTreePanelStyle.GLOW_COLOR, alphaMult, null);
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (closing) {
            return;
        }
        for (InputEventAPI event : events) {
            if (event.isConsumed()) {
                continue;
            }
            boolean inside = contains(event.getX(), event.getY());
            if (event.isMouseDownEvent() && inside) {
                onPressInside();
            }
            if (event.isMouseScrollEvent() && inside) {
                onScrollInside();
            }
            boolean press = event.isMouseDownEvent() || event.isMouseScrollEvent();
            if (!event.isConsumed() && press && inside) {
                event.consume();
            }
        }
    }

    @Override
    public void advance(float amount) {
        if (panelFrame.advance(amount)) {
            refreshOpacity();
        }
        advanceAlways(amount);
        if (closing) {
            if (panelFrame.isFullyClosed() && panelRoot != null) {
                hostPanel.removeComponent(panelRoot);
                panelRoot = null;
            }
            return;
        }
        if (!queuedActions.isEmpty()) {
            List<Runnable> actions = List.copyOf(queuedActions);
            queuedActions.clear();
            for (Runnable action : actions) {
                if (panelRoot != null && !closing) {
                    I18n.forGameText(action);
                }
            }
        }
        if (panelRoot != null) {
            advanceOpen(amount);
        }
    }

    final TooltipMakerAPI startHeader(String titleKey, String closeKey, Object closeId) {
        TooltipMakerAPI element = panelRoot.createUIElement(panelWidth - PAD * 2f, HEADER_HEIGHT, false);
        activeTabButton = null;
        if (tabListener == null) {
            if (titleKey != null) {
                element.setParaFont(Fonts.ORBITRON_20AABOLD);
                VanillaText.plainPara(element, Translation.text(titleKey), 0f, Misc.getBasePlayerColor());
            }
        } else {
            addTabs(element);
        }
        if (closeKey != null) {
            element.addButton(Translation.text(closeKey), closeId, CLOSE_BUTTON_WIDTH, HEADER_BUTTON_HEIGHT, 0f).getPosition().inTR(0f, 0f);
        }
        return element;
    }

    final UIComponentAPI finishHeader(TooltipMakerAPI element, UIComponentAPI previousHeader) {
        return replaceElement(previousHeader, element, PAD, PAD);
    }

    record TabRowFit(List<String> labels, int fontIndex) {
    }

    private void addTabs(TooltipMakerAPI element) {
        List<SocketPanelTab> rowTabs = new ArrayList<>();
        List<String> fullLabels = new ArrayList<>();
        List<String> shortLabels = new ArrayList<>();
        for (SocketPanelTab panelTab : SocketPanelTab.values()) {
            if (shownTabs.contains(panelTab) || panelTab == tab()) {
                rowTabs.add(panelTab);
                fullLabels.add(panelTab.label());
                shortLabels.add(panelTab.shortLabel());
            }
        }
        float tabRoom = panelWidth - PAD * 2f - CLOSE_BUTTON_WIDTH - GAP - headerToolsWidth();
        TabRowFit rowFit = fittingTabRow(fullLabels, shortLabels, tabRoom, (label, font) -> Global.getSettings().computeStringWidth(label, font));
        List<String> labels = rowFit.labels();
        int fontIndex = rowFit.fontIndex();
        String tabFont = TAB_FONTS.get(fontIndex);
        if (fontIndex > 0) {
            element.setAreaCheckboxFont(tabFont);
        }
        float tabLeft = 0f;
        for (int index = 0; index < rowTabs.size(); index++) {
            SocketPanelTab panelTab = rowTabs.get(index);
            String label = labels.get(index);
            float tabWidth = Global.getSettings().computeStringWidth(label, tabFont) + tabTextPadding(fontIndex);
            ButtonAPI tabButton = element.addAreaCheckbox(label, new TabButton(panelTab), Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(),
                    Misc.getBrightPlayerColor(), tabWidth, HEADER_BUTTON_HEIGHT, 0f);
            tabButton.setChecked(panelTab == tab());
            tabButton.getPosition().inTL(tabLeft, 0f);
            if (panelTab == tab()) {
                activeTabButton = tabButton;
            }
            tabLeft += tabWidth + GAP;
        }
        if (fontIndex > 0) {
            element.setAreaCheckboxFontDefault();
        }
    }

    static TabRowFit fittingTabRow(List<String> fullLabels, List<String> shortLabels, float tabRoom, BiFunction<String, String, Float> measure) {
        for (List<String> labels : List.of(fullLabels, shortLabels)) {
            for (int fontIndex = 0; fontIndex < TAB_FONTS.size(); fontIndex++) {
                if (tabRowWidth(labels, fontIndex, measure) <= tabRoom) {
                    return new TabRowFit(labels, fontIndex);
                }
            }
        }
        return new TabRowFit(shortLabels, TAB_FONTS.size() - 1);
    }

    private static float tabRowWidth(List<String> labels, int fontIndex, BiFunction<String, String, Float> measure) {
        float rowWidth = Math.max(0, labels.size() - 1) * GAP;
        for (String label : labels) {
            rowWidth += measure.apply(label, TAB_FONTS.get(fontIndex)) + tabTextPadding(fontIndex);
        }
        return rowWidth;
    }

    private static float tabTextPadding(int fontIndex) {
        return fontIndex == 0 ? TAB_TEXT_PADDING : NARROW_TAB_TEXT_PADDING;
    }

    final boolean tabPressed(Object id) {
        if (!(id instanceof TabButton tabButton)) {
            return false;
        }
        queue(() -> {
            if (tabButton.tab() == tab() || tabListener == null) {
                if (activeTabButton != null) {
                    activeTabButton.setChecked(true);
                }
                return;
            }
            tabListener.accept(tabButton.tab());
        });
        return true;
    }

    final TooltipMakerAPI replaceElement(UIComponentAPI previous, TooltipMakerAPI replacement, float left, float top) {
        if (previous != null) {
            panelRoot.removeComponent(previous);
        }
        panelRoot.addUIElement(replacement).inTL(left, top);
        return replacement;
    }

    final boolean isConfirmOpen() {
        return confirmPanel != null;
    }

    final void openConfirm(float confirmHeight, Consumer<TooltipMakerAPI> bodyWriter, String confirmKey, String cancelKey, Runnable onConfirm) {
        openConfirm(confirmHeight, bodyWriter, confirmKey, cancelKey, onConfirm, null);
    }

    final void openConfirm(float confirmHeight, Consumer<TooltipMakerAPI> bodyWriter, String confirmKey, String cancelKey, Runnable onConfirm,
                           Runnable onClosed) {
        if (confirmPanel != null) {
            return;
        }
        ConfirmDialog dialog = blockForConfirm(onClosed);
        float confirmWidth = confirmWidth();
        confirmPanel = Global.getSettings().createCustom(confirmWidth, confirmHeight, new FramedPanelPlugin(this::confirmButtonPressed));
        TooltipMakerAPI element = confirmPanel.createUIElement(confirmWidth - PAD * 2f, confirmHeight - PAD * 2f, false);
        bodyWriter.accept(element);
        float buttonWidth = (confirmWidth - PAD * 2f - GAP) / 2f;
        ButtonAPI confirmButton = element.addButton(Translation.text(confirmKey), new ConfirmButton(dialog, onConfirm), buttonWidth,
                CONFIRM_BUTTON_HEIGHT, 0f);
        confirmButton.setShortcut(Keyboard.KEY_RETURN, false);
        confirmButton.getPosition().inBR(0f, 0f);
        element.addButton(Translation.text(cancelKey), new ConfirmButton(dialog, null), buttonWidth, CONFIRM_BUTTON_HEIGHT, 0f)
                .getPosition().inBL(0f, 0f);
        mountConfirm(element, confirmWidth, confirmHeight);
    }

    final void openFittedConfirm(Consumer<TooltipMakerAPI> bodyWriter, String confirmKey, String cancelKey, Runnable onConfirm) {
        if (confirmPanel != null) {
            return;
        }
        ConfirmDialog dialog = blockForConfirm(null);
        float confirmWidth = confirmWidth();
        float innerWidth = confirmWidth - PAD * 2f;
        confirmPanel = Global.getSettings().createCustom(confirmWidth, panelHeight, new FramedPanelPlugin(this::confirmButtonPressed));
        TooltipMakerAPI element = confirmPanel.createUIElement(innerWidth, panelHeight, false);
        bodyWriter.accept(element);
        float buttonTop = element.getHeightSoFar() + PAD;
        float buttonWidth = (innerWidth - GAP) / 2f;
        ButtonAPI confirmButton = element.addButton(Translation.text(confirmKey), new ConfirmButton(dialog, onConfirm), buttonWidth,
                CONFIRM_BUTTON_HEIGHT, 0f);
        confirmButton.setShortcut(Keyboard.KEY_RETURN, false);
        confirmButton.getPosition().inTL(buttonWidth + GAP, buttonTop);
        element.addButton(Translation.text(cancelKey), new ConfirmButton(dialog, null), buttonWidth, CONFIRM_BUTTON_HEIGHT, 0f)
                .getPosition().inTL(0f, buttonTop);
        float confirmHeight = Math.min(panelHeight, buttonTop + CONFIRM_BUTTON_HEIGHT + PAD * 2f);
        confirmPanel.getPosition().setSize(confirmWidth, confirmHeight);
        mountConfirm(element, confirmWidth, confirmHeight);
    }

    final void openChoiceConfirm(Consumer<TooltipMakerAPI> bodyWriter, List<String> choiceLabels, List<Runnable> choiceActions, String cancelKey) {
        if (confirmPanel != null) {
            return;
        }
        ConfirmDialog dialog = blockForConfirm(null);
        float confirmWidth = confirmWidth();
        float innerWidth = confirmWidth - PAD * 2f;
        confirmPanel = Global.getSettings().createCustom(confirmWidth, panelHeight, new FramedPanelPlugin(this::confirmButtonPressed));
        TooltipMakerAPI element = confirmPanel.createUIElement(innerWidth, panelHeight, false);
        bodyWriter.accept(element);
        float buttonTop = element.getHeightSoFar() + PAD;
        for (int choice = 0; choice < choiceLabels.size(); choice++) {
            element.addButton(choiceLabels.get(choice), new ConfirmButton(dialog, choiceActions.get(choice)), innerWidth, CONFIRM_BUTTON_HEIGHT, 0f)
                    .getPosition().inTL(0f, buttonTop);
            buttonTop += CONFIRM_BUTTON_HEIGHT + GAP;
        }
        element.addButton(Translation.text(cancelKey), new ConfirmButton(dialog, null), innerWidth, CONFIRM_BUTTON_HEIGHT, 0f)
                .getPosition().inTL(0f, buttonTop);
        float confirmHeight = Math.min(panelHeight, buttonTop + CONFIRM_BUTTON_HEIGHT + PAD * 2f);
        confirmPanel.getPosition().setSize(confirmWidth, confirmHeight);
        mountConfirm(element, confirmWidth, confirmHeight);
    }

    protected void onConfirmOpening() {
    }

    private ConfirmDialog blockForConfirm(Runnable onClosed) {
        onConfirmOpening();
        hoverTooltip.hide();
        confirmBlocker = Global.getSettings().createCustom(panelWidth, panelHeight, new InputBlocker());
        panelRoot.addComponent(confirmBlocker).inTL(0f, 0f);
        openDialog = new ConfirmDialog(onClosed);
        return openDialog;
    }

    private void confirmButtonPressed(Object id) {
        if (id instanceof ConfirmButton button) {
            queue(() -> confirmChosen(button));
        }
    }

    private void confirmChosen(ConfirmButton button) {
        if (button.dialog() != openDialog) {
            return;
        }
        closeConfirm();
        if (button.action() != null) {
            button.action().run();
        }
    }

    private void mountConfirm(TooltipMakerAPI element, float confirmWidth, float confirmHeight) {
        confirmPanel.addUIElement(element).inTL(PAD, PAD);
        panelRoot.addComponent(confirmPanel).inTL((panelWidth - confirmWidth) / 2f, (panelHeight - confirmHeight) / 2f);
        refreshOpacity();
    }

    protected float confirmWidth() {
        return panelWidth - PAD * 2f;
    }

    static boolean ctrlHeld() {
        return Keyboard.isCreated() && (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL));
    }

    final void closeConfirm() {
        ConfirmDialog closedDialog = removeConfirm();
        if (closedDialog != null && closedDialog.onClosed != null) {
            closedDialog.onClosed.run();
        }
    }

    private ConfirmDialog removeConfirm() {
        if (confirmPanel == null) {
            return null;
        }
        panelRoot.removeComponent(confirmPanel);
        panelRoot.removeComponent(confirmBlocker);
        confirmPanel = null;
        confirmBlocker = null;
        ConfirmDialog closedDialog = openDialog;
        openDialog = null;
        return closedDialog;
    }

    static UIComponentAPI placedComponent(TooltipMakerAPI element) {
        if (element == null) {
            return null;
        }
        return element.getExternalScroller() != null ? element.getExternalScroller() : element;
    }

    static CraftingMaterials playerMaterials() {
        return CraftingMaterials.forPlayer(PlayerFleet.cargoOrNull());
    }

    static float addFeedstockCount(TooltipMakerAPI element, float countRight) {
        String feedstockName = MaterialItems.displayName(ItemDisassembly.FEEDSTOCK_ITEM_ID);
        return addMaterialCount(element, ItemDisassembly.FEEDSTOCK_ITEM_ID, countRight,
                tooltip -> VanillaText.plainPara(tooltip, Translation.msg("ui.socketStorage.feedstock.tooltip").arg("name", feedstockName).text(),
                        0f, Misc.getTextColor()));
    }

    static float addCraftingBenchFeedstockCounts(TooltipMakerAPI element, float countRight) {
        float nextRight = addFeedstockCount(element, countRight);
        for (String feedstockId : DOMAIN_FEEDSTOCKS.all()) {
            String feedstockName = MaterialItems.displayName(feedstockId);
            StyledText description = Translation.dataStyled(MaterialItems.descriptionKey(feedstockId), null);
            nextRight = addMaterialCount(element, feedstockId, nextRight, tooltip -> {
                VanillaText.plainPara(tooltip, Translation.msg("ui.craftingBench.heldFeedstock.tooltip").arg("name", feedstockName).text(),
                        0f, Misc.getTextColor());
                if (description != null) {
                    VanillaText.addPara(tooltip, description, LINE_PAD * 2f, Misc.getTextColor());
                }
            });
        }
        return nextRight;
    }

    private static float addMaterialCount(TooltipMakerAPI element, String itemId, float countRight, Consumer<TooltipMakerAPI> tooltipBody) {
        String iconPath = MaterialItems.loadedIconPath(itemId);
        String countText = String.valueOf(playerMaterials().count(itemId));
        float countWidth = Global.getSettings().computeStringWidth(countText, Fonts.ORBITRON_12) + LINE_PAD;
        element.setParaFont(Fonts.ORBITRON_12);
        LabelAPI countLabel = VanillaText.plainPara(element, countText, 0f, Misc.getTextColor());
        countLabel.autoSizeToWidth(countWidth).inTR(countRight, FEEDSTOCK_TEXT_TOP);
        float pairWidth = countWidth;
        if (iconPath != null) {
            element.addCustom(Global.getSettings().createCustom(FEEDSTOCK_ICON_SIZE, FEEDSTOCK_ICON_SIZE, CargoLookIcon.forMaterial(itemId, iconPath)), 0f);
            element.getPrev().getPosition().inTR(countRight + countWidth + LINE_PAD, 0f);
            pairWidth += LINE_PAD + FEEDSTOCK_ICON_SIZE;
        }
        element.addTooltipToPrevious(new GameTextTooltip(FEEDSTOCK_TOOLTIP_WIDTH, tooltipBody), TooltipMakerAPI.TooltipLocation.BELOW);
        return countRight + pairWidth + GAP * 2f;
    }
}
