package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.UiClip;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class UnlockedPickerTabs extends BaseCustomUIPanelPlugin {

    static final float TAB_WIDTH = 160f;
    static final float TAB_HEIGHT = 40f;
    static final float TAB_GAP = 5f;
    static final float EDGE_GAP = 4f;
    static final float FRAME_LINE_WIDTH = 1f;
    static final float LABEL_INSET = 22f;
    static final float MARKER_WIDTH = 8f;
    static final float MARKER_INSET = 4f;
    static final float SELECTED_FILL_ALPHA = 0.9f;
    static final float HOVERED_FILL_ALPHA = 0.45f;
    static final float IDLE_FILL_ALPHA = 0.75f;
    static final float DISABLED_TEXT_SCALE = 0.45f;
    static final String TAB_FONT = "graphics/fonts/orbitron20aa.fnt";
    static final String CLICK_SOUND = "ui_button_pressed";
    static final int STANDARD_TAB = 0;
    static final int UNLOCKED_TAB = 1;
    static final int NO_TAB = -1;

    private final UnlockedPicker picker;
    private final RowFrames rowFrames = new RowFrames();
    private final Color baseColor = Misc.getBasePlayerColor();
    private final Color darkColor = Misc.getDarkPlayerColor();
    private final Color brightColor = Misc.getBrightPlayerColor();
    private final Color disabledTextColor = Misc.scaleColorOnly(Misc.getBasePlayerColor(), DISABLED_TEXT_SCALE);
    private CustomPanelAPI tabsPanel;
    private PositionAPI placement;
    private LabelAPI standardLabel;
    private LabelAPI unlockedLabel;
    private int hoveredTab = NO_TAB;
    private int fittingCount;
    private boolean showingUnlocked;
    private Boolean pendingUnlocked;
    private Object prunedList;
    private float placedForLeft = Float.NaN;
    private boolean failed;

    private UnlockedPickerTabs(UnlockedPicker picker) {
        this.picker = picker;
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the toggle off instead of breaking the refit screen
    @SuppressWarnings("java:S1181")
    static UnlockedPickerTabs attach(PickerKind kind, UIPanelAPI dialog) {
        UnlockedPickerTabs tabs = new UnlockedPickerTabs(new UnlockedPicker(kind, dialog));
        try {
            tabs.fittingCount = kind.fittingCount(dialog);
            tabs.build();
            if (UnlockedPickerMode.unlockedChosen() && tabs.fittingCount > 0) {
                tabs.show(true);
            }
            tabs.syncTabs();
        } catch (Throwable e) {
            tabs.fail(e);
        }
        return tabs;
    }

    private void build() throws Throwable {
        float panelHeight = TAB_HEIGHT * 2f + TAB_GAP;
        tabsPanel = Global.getSettings().createCustom(TAB_WIDTH, panelHeight, this);
        TooltipMakerAPI element = tabsPanel.createUIElement(TAB_WIDTH, panelHeight, false);
        element.setParaFont(TAB_FONT);
        PickerKind kind = picker.kind();
        standardLabel = addTabLabel(element, kind.standardTabText(), STANDARD_TAB);
        unlockedLabel = addTabLabel(element, kind.unlockedTabText(fittingCount), UNLOCKED_TAB);
        element.setParaFontDefault();
        tabsPanel.addUIElement(element).inTL(0f, 0f);
        placement = picker.dialog().addComponent(tabsPanel);
        place();
    }

    private static LabelAPI addTabLabel(TooltipMakerAPI element, String text, int tabIndex) {
        LabelAPI label = element.addPara(text, 0f);
        label.setAlignment(Alignment.LMID);
        label.getPosition().setSize(TAB_WIDTH - LABEL_INSET, TAB_HEIGHT);
        label.getPosition().inTL(LABEL_INSET, tabTop(tabIndex));
        return label;
    }

    private static float tabTop(int tabIndex) {
        return tabIndex * (TAB_HEIGHT + TAB_GAP);
    }

    private void pressTab(int tabIndex) {
        boolean unlockedPressed = tabIndex == UNLOCKED_TAB;
        if (unlockedPressed && fittingCount <= 0) return;
        SoundPlayerAPI soundPlayer = Global.getSoundPlayer();
        if (soundPlayer != null) {
            soundPlayer.playUISound(CLICK_SOUND, 1f, 1f);
        }
        pendingUnlocked = unlockedPressed == showingUnlocked ? null : unlockedPressed;
        syncTabs();
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (failed || tabsPanel == null) return;
        PositionAPI panelPosition = tabsPanel.getPosition();
        for (InputEventAPI event : events) {
            if (event.isConsumed()) continue;
            if (event.isMouseMoveEvent()) {
                hoveredTab = panelPosition.containsEvent(event) ? tabAt(panelPosition, event.getY()) : NO_TAB;
            }
            if ((event.isLMBDownEvent() || event.isLMBUpEvent()) && panelPosition.containsEvent(event)) {
                int clickedTab = tabAt(panelPosition, event.getY());
                if (event.isLMBDownEvent() && clickedTab != NO_TAB) {
                    pressTab(clickedTab);
                }
                event.consume();
            }
        }
    }

    private static int tabAt(PositionAPI panelPosition, float screenY) {
        float fromTop = panelPosition.getY() + panelPosition.getHeight() - screenY;
        for (int tabIndex = STANDARD_TAB; tabIndex <= UNLOCKED_TAB; tabIndex++) {
            float top = tabTop(tabIndex);
            if (fromTop >= top && fromTop <= top + TAB_HEIGHT) return tabIndex;
        }
        return NO_TAB;
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the toggle off instead of breaking the refit screen
    @SuppressWarnings("java:S1181")
    @Override
    public void advance(float amount) {
        if (failed) return;
        try {
            if (pendingUnlocked != null) {
                boolean unlocked = pendingUnlocked;
                pendingUnlocked = null;
                show(unlocked);
                UnlockedPickerMode.choose(unlocked);
                syncTabs();
            }
            if (showingUnlocked) {
                Object list = picker.list();
                if (list != null && list != prunedList) {
                    pruneAndDress(list);
                }
            }
            if (picker.dialog().getPosition().getX() != placedForLeft) {
                place();
            }
        } catch (Throwable e) {
            fail(e);
        }
    }

    private void show(boolean unlocked) throws Throwable {
        CargoAPI cargo = PlayerFleet.cargoOrNull();
        if (cargo == null) return;
        if (unlocked) {
            picker.kind().lend(cargo);
            showingUnlocked = true;
            picker.rebuild();
            Object list = picker.list();
            if (list != null) {
                pruneAndDress(list);
            }
        } else {
            showingUnlocked = false;
            prunedList = null;
            rowFrames.clear();
            UnlockedItemLoan.takeBack(cargo);
            picker.rebuild();
        }
    }

    private void pruneAndDress(Object list) throws Throwable {
        prunedList = list;
        picker.pruneToUnlocked(list);
        rowFrames.clear();
        Map<String, ? extends UnlockedItem> itemsBySpecId = picker.kind().ownedBySpecId();
        for (Object row : UnlockedPicker.rows(list)) {
            String specId = picker.specIdOf(row);
            UnlockedItem item = specId == null ? null : itemsBySpecId.get(specId);
            if (item != null && row instanceof UIComponentAPI rowComponent) {
                picker.kind().dress(row, specId, item);
                rowFrames.add(rowComponent, item.rarity().color());
            }
        }
    }

    private void place() throws Throwable {
        PositionAPI dialogPosition = picker.dialog().getPosition();
        float dialogLeft = dialogPosition.getX();
        float leftOffset = -(EDGE_GAP + TAB_WIDTH);
        if (dialogLeft + leftOffset >= shipDisplayLeft()) {
            placement.inTL(leftOffset, 0f);
        } else {
            float rightOffset = dialogPosition.getWidth() + EDGE_GAP;
            float screenClampOffset = Global.getSettings().getScreenWidth() - TAB_WIDTH - dialogLeft;
            placement.inTL(Math.min(rightOffset, screenClampOffset), 0f);
        }
        placedForLeft = dialogLeft;
    }

    private static float shipDisplayLeft() throws Throwable {
        Object refitTab = RefitShipDisplay.currentRefitTab();
        Object shipDisplay = refitTab == null ? null : UiReflection.call(RefitShipDisplay.refitPanelOf(refitTab), RefitShipDisplay.GET_SHIP_DISPLAY);
        return shipDisplay instanceof UIComponentAPI displayComponent ? displayComponent.getPosition().getX() : 0f;
    }

    private void syncTabs() {
        boolean unlockedSelected = pendingUnlocked != null ? pendingUnlocked : showingUnlocked;
        standardLabel.setColor(tabTextColor(!unlockedSelected, true));
        unlockedLabel.setColor(tabTextColor(unlockedSelected, fittingCount > 0));
    }

    private Color tabTextColor(boolean selected, boolean enabled) {
        if (!enabled) return disabledTextColor;
        return selected ? brightColor : baseColor;
    }

    private boolean tabSelected(int tabIndex) {
        boolean unlockedSelected = pendingUnlocked != null ? pendingUnlocked : showingUnlocked;
        return (tabIndex == UNLOCKED_TAB) == unlockedSelected;
    }

    void fail(Throwable e) {
        failed = true;
        picker.kind().guard().disable(e);
        rowFrames.clear();
        CargoAPI cargo = PlayerFleet.cargoOrNull();
        if (cargo != null) {
            UnlockedItemLoan.takeBack(cargo);
        }
        boolean listWasPruned = showingUnlocked;
        showingUnlocked = false;
        prunedList = null;
        restoreVanillaPicker(listWasPruned);
    }

    // java:S1181: after a failure the picker is put back once more; if that fails too it is simply left as it is
    @SuppressWarnings("java:S1181")
    private void restoreVanillaPicker(boolean rebuildList) {
        try {
            if (placement != null && tabsPanel != null) {
                picker.dialog().removeComponent(tabsPanel);
            }
            if (rebuildList) {
                picker.rebuild();
            }
        } catch (Throwable ignored) {
            tabsPanel = null;
        }
    }

    @Override
    public void render(float alphaMult) {
        if (failed || tabsPanel == null) return;
        PositionAPI panelPosition = tabsPanel.getPosition();
        renderTab(panelPosition, STANDARD_TAB, true, alphaMult);
        renderTab(panelPosition, UNLOCKED_TAB, fittingCount > 0, alphaMult);
        if (showingUnlocked && prunedList instanceof UIComponentAPI listComponent) {
            rowFrames.render(listComponent.getPosition(), alphaMult);
        }
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (failed || tabsPanel == null) return;
        PositionAPI panelPosition = tabsPanel.getPosition();
        for (int tabIndex = STANDARD_TAB; tabIndex <= UNLOCKED_TAB; tabIndex++) {
            float fillAlpha = tabSelected(tabIndex) ? SELECTED_FILL_ALPHA : hoveredTab == tabIndex ? HOVERED_FILL_ALPHA : IDLE_FILL_ALPHA;
            Color fillColor = tabSelected(tabIndex) || hoveredTab == tabIndex ? darkColor : Color.BLACK;
            GLDraw.fillQuad(panelPosition.getX(), tabBottom(panelPosition, tabIndex), TAB_WIDTH, TAB_HEIGHT, fillColor, fillAlpha * alphaMult);
        }
    }

    private void renderTab(PositionAPI panelPosition, int tabIndex, boolean enabled, float alphaMult) {
        boolean selected = tabSelected(tabIndex);
        float left = panelPosition.getX();
        float bottom = tabBottom(panelPosition, tabIndex);
        Color frameColor = !enabled ? disabledTextColor : selected || hoveredTab == tabIndex ? brightColor : baseColor;
        GLDraw.strokeQuad(left + 0.5f, bottom + 0.5f, TAB_WIDTH - 1f, TAB_HEIGHT - 1f, frameColor, FRAME_LINE_WIDTH, alphaMult);
        if (selected) {
            try (GlScope scope = GlScope.flat()) {
                Misc.setColor(brightColor, alphaMult);
                GL11.glBegin(GL11.GL_TRIANGLES);
                GL11.glVertex2f(left + MARKER_INSET, bottom + MARKER_INSET);
                GL11.glVertex2f(left + MARKER_INSET + MARKER_WIDTH, bottom + TAB_HEIGHT / 2f);
                GL11.glVertex2f(left + MARKER_INSET, bottom + TAB_HEIGHT - MARKER_INSET);
                GL11.glEnd();
            }
        }
    }

    private static float tabBottom(PositionAPI panelPosition, int tabIndex) {
        return panelPosition.getY() + panelPosition.getHeight() - tabTop(tabIndex) - TAB_HEIGHT;
    }

    static final class RowFrames {

        private UIComponentAPI[] framedRows = new UIComponentAPI[8];
        private Color[] frameColors = new Color[8];
        private int frameCount;

        void clear() {
            for (int index = 0; index < frameCount; index++) {
                framedRows[index] = null;
                frameColors[index] = null;
            }
            frameCount = 0;
        }

        void add(UIComponentAPI row, Color frameColor) {
            if (frameCount == framedRows.length) {
                framedRows = Arrays.copyOf(framedRows, frameCount * 2);
                frameColors = Arrays.copyOf(frameColors, frameCount * 2);
            }
            framedRows[frameCount] = row;
            frameColors[frameCount] = frameColor;
            frameCount++;
        }

        int size() {
            return frameCount;
        }

        void render(PositionAPI listPosition, float alphaMult) {
            if (frameCount == 0) return;
            try (GlScope clip = UiClip.clipUi(listPosition.getX(), listPosition.getY(), listPosition.getWidth(), listPosition.getHeight());
                 GlScope scope = GlScope.flat().lineWidth(FRAME_LINE_WIDTH)) {
                for (int index = 0; index < frameCount; index++) {
                    PositionAPI rowPosition = framedRows[index].getPosition();
                    Misc.setColor(frameColors[index], alphaMult);
                    GL11.glBegin(GL11.GL_LINE_LOOP);
                    GL11.glVertex2f(rowPosition.getX() + 0.5f, rowPosition.getY() + 0.5f);
                    GL11.glVertex2f(rowPosition.getX() + rowPosition.getWidth() - 0.5f, rowPosition.getY() + 0.5f);
                    GL11.glVertex2f(rowPosition.getX() + rowPosition.getWidth() - 0.5f, rowPosition.getY() + rowPosition.getHeight() - 0.5f);
                    GL11.glVertex2f(rowPosition.getX() + 0.5f, rowPosition.getY() + rowPosition.getHeight() - 0.5f);
                    GL11.glEnd();
                }
            }
        }
    }
}
