package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ModSounds;
import exiledsector.PlayerFleet;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.ui.UiFonts;
import exiledsector.ui.refit.VanillaTabPainter.TabState;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import exiledsector.ui.util.UiClip;
import org.lazywizard.lazylib.ui.LazyFont;
import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.Map;

import static exiledsector.ui.refit.VanillaTabPainter.TAB_THICKNESS;

final class UnlockedPickerTabs extends BaseCustomUIPanelPlugin {

    static final float MAX_TAB_LENGTH = 140f;
    static final float TAB_GAP = 1f;
    static final float FRAME_LINE_WIDTH = 1f;
    static final String CLICK_SOUND = "ui_button_pressed";
    static final int STANDARD_TAB = 0;
    static final int UNLOCKED_TAB = 1;
    static final int NO_TAB = -1;

    private final UnlockedPicker picker;
    private final ColouredComponents framedRows = new ColouredComponents();
    private final TextLabel[] tabLabels = new TextLabel[2];
    private VanillaTabPainter tabPainter;
    private CustomPanelAPI tabsPanel;
    private PositionAPI placement;
    private boolean tabsOnLeft;
    private float tabLength = MAX_TAB_LENGTH;
    private int hoveredTab = NO_TAB;
    private int fittingCount;
    private boolean showingUnlocked;
    private Boolean pendingUnlocked;
    private Object prunedList;
    private int prunedRowCount;
    private float placedForLeft = Float.NaN;
    private float placedForHeight = Float.NaN;
    private boolean failed;

    private UnlockedPickerTabs(UnlockedPicker picker) {
        this.picker = picker;
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the toggle off instead of breaking the refit screen
    @SuppressWarnings("java:S1181")
    static UnlockedPickerTabs attach(PickerKind<?> kind, UIPanelAPI dialog) {
        UnlockedPickerTabs tabs = new UnlockedPickerTabs(new UnlockedPicker(kind, dialog));
        try {
            tabs.fittingCount = kind.fittingCount(dialog);
            tabs.build();
            if (UnlockedPickerMode.unlockedChosen() && tabs.fittingCount > 0) {
                tabs.show(true);
            }
        } catch (Throwable e) {
            tabs.fail(e);
        }
        return tabs;
    }

    private void build() throws Throwable {
        tabPainter = new VanillaTabPainter();
        PickerKind<?> kind = picker.kind();
        tabLabels[STANDARD_TAB] = new TextLabel(UiFonts.HINT, tabPainter.idleTextColor(), LazyFont.TextAnchor.CENTER).set(kind.standardTabText());
        tabLabels[UNLOCKED_TAB] = new TextLabel(UiFonts.HINT, tabPainter.idleTextColor(), LazyFont.TextAnchor.CENTER)
                .set(kind.unlockedTabText(fittingCount));
        tabsPanel = Global.getSettings().createCustom(TAB_THICKNESS, MAX_TAB_LENGTH * 2f + TAB_GAP, this);
        placement = picker.dialog().addComponent(tabsPanel);
        place();
    }

    private void pressTab(int tabIndex) {
        boolean unlockedPressed = tabIndex == UNLOCKED_TAB;
        if (unlockedPressed && fittingCount <= 0) return;
        ModSounds.playUi(CLICK_SOUND);
        pendingUnlocked = unlockedPressed == showingUnlocked ? null : unlockedPressed;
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

    private int tabAt(PositionAPI panelPosition, float screenY) {
        float fromTop = panelPosition.getY() + panelPosition.getHeight() - screenY;
        for (int tabIndex = STANDARD_TAB; tabIndex <= UNLOCKED_TAB; tabIndex++) {
            float top = tabTop(tabIndex);
            if (fromTop >= top && fromTop <= top + tabLength) return tabIndex;
        }
        return NO_TAB;
    }

    private float tabTop(int tabIndex) {
        return tabIndex * (tabLength + TAB_GAP);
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
            }
            if (showingUnlocked) {
                Object list = picker.list();
                if (list != null && (list != prunedList || UnlockedPicker.rows(list).size() != prunedRowCount)) {
                    pruneAndDress(list);
                }
            }
            PositionAPI dialogPosition = picker.dialog().getPosition();
            if (dialogPosition.getX() != placedForLeft || dialogPosition.getHeight() != placedForHeight) {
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
            framedRows.clear();
            UnlockedItemLoan.takeBack(cargo);
            picker.rebuild();
        }
    }

    private void pruneAndDress(Object list) throws Throwable {
        prunedList = list;
        picker.pruneToUnlocked(list);
        prunedRowCount = UnlockedPicker.rows(list).size();
        framedRows.clear();
        Map<String, ? extends UnlockedItem> itemsBySpecId = picker.kind().ownedBySpecId();
        for (Object row : UnlockedPicker.rows(list)) {
            String specId = picker.specIdOf(row);
            UnlockedItem item = specId == null ? null : itemsBySpecId.get(specId);
            if (item != null && row instanceof UIComponentAPI rowComponent) {
                picker.kind().dress(row, specId, item);
                framedRows.add(rowComponent, item.rarity().color());
            }
        }
    }

    private void place() throws Throwable {
        PositionAPI dialogPosition = picker.dialog().getPosition();
        float dialogLeft = dialogPosition.getX();
        tabLength = Math.min(MAX_TAB_LENGTH, 2f * (float) Math.floor((dialogPosition.getHeight() - TAB_GAP) / 4f));
        tabsPanel.getPosition().setSize(TAB_THICKNESS, tabLength * 2f + TAB_GAP);
        boolean leftFits = dialogLeft - TAB_THICKNESS >= shipDisplayLeft();
        boolean rightFits = dialogLeft + dialogPosition.getWidth() + TAB_THICKNESS <= Global.getSettings().getScreenWidth();
        tabsOnLeft = leftFits && (picker.kind().tabsOnLeft() || !rightFits);
        placement.inTL(tabsOnLeft ? -TAB_THICKNESS : dialogPosition.getWidth(), 0f);
        placedForLeft = dialogLeft;
        placedForHeight = dialogPosition.getHeight();
    }

    private static float shipDisplayLeft() throws Throwable {
        return RefitShipDisplay.currentShipDisplay() instanceof UIComponentAPI displayComponent ? displayComponent.getPosition().getX() : 0f;
    }

    private boolean tabSelected(int tabIndex) {
        boolean unlockedSelected = pendingUnlocked != null ? pendingUnlocked : showingUnlocked;
        return (tabIndex == UNLOCKED_TAB) == unlockedSelected;
    }

    private TabState stateOf(int tabIndex) {
        if (tabIndex == UNLOCKED_TAB && fittingCount <= 0) return TabState.DISABLED;
        if (tabSelected(tabIndex)) return TabState.SELECTED;
        return hoveredTab == tabIndex ? TabState.HOVERED : TabState.IDLE;
    }

    void fail(Throwable e) {
        failed = true;
        picker.kind().guard().disable(e);
        framedRows.clear();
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
        float centreX = panelPosition.getCenterX();
        float panelTop = panelPosition.getY() + panelPosition.getHeight();
        for (int tabIndex = STANDARD_TAB; tabIndex <= UNLOCKED_TAB; tabIndex++) {
            tabPainter.paint(stateOf(tabIndex), tabLabels[tabIndex], centreX, panelTop - tabTop(tabIndex) - tabLength / 2f, tabLength, tabsOnLeft,
                    alphaMult);
        }
        if (showingUnlocked && prunedList instanceof UIComponentAPI listComponent) {
            renderRowFrames(listComponent.getPosition(), alphaMult);
        }
    }

    private void renderRowFrames(PositionAPI listPosition, float alphaMult) {
        if (framedRows.count() == 0) return;
        try (GlScope clip = UiClip.clipUi(listPosition.getX(), listPosition.getY(), listPosition.getWidth(), listPosition.getHeight());
             GlScope scope = GlScope.flat().lineWidth(FRAME_LINE_WIDTH)) {
            for (int index = 0; index < framedRows.count(); index++) {
                PositionAPI rowPosition = framedRows.component(index).getPosition();
                Misc.setColor(framedRows.colour(index), alphaMult);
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
