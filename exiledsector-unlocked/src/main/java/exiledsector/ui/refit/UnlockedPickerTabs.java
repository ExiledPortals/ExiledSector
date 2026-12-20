package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.ui.UiFonts;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import exiledsector.ui.util.UiClip;
import org.lazywizard.lazylib.ui.LazyFont;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class UnlockedPickerTabs extends BaseCustomUIPanelPlugin {

    static final float MAX_TAB_LENGTH = 140f;
    static final float TAB_THICKNESS = 18f;
    static final float TAB_GAP = 1f;
    static final float TAB_CUT = 6f;
    static final float TAB_ANGLE = 90f;
    static final float FRAME_LINE_WIDTH = 1f;
    static final float SELECTED_HIGHLIGHT = 0.65f;
    static final float HOVERED_HIGHLIGHT = 0.4f;
    static final float DISABLED_SHADE = 0.5f;
    static final float DISABLED_TEXT_ALPHA = 0.75f;
    static final float SCANLINE_WIDTH = 32f;
    static final float SCANLINE_HEIGHT = 2f;
    static final float SCANLINE_HALF_TEXEL = 0.5f;
    static final float GLOW_ALPHA_FLOOR = 50f;
    static final float GLOW_SHARE = 0.5f;
    static final float FULL_CHANNEL = 255f;
    static final String TAB_COLOUR_FACTION = Factions.HEGEMONY;
    static final String SCANLINE_CATEGORY = "ui";
    static final String SCANLINE_KEY = "scanline11";
    static final String CLICK_SOUND = "ui_button_pressed";
    static final int STANDARD_TAB = 0;
    static final int UNLOCKED_TAB = 1;
    static final int NO_TAB = -1;

    private record TabLook(Color fillColor, Color glowColor, float glowAlpha, Color textColor) {
    }

    private final UnlockedPicker picker;
    private final RowFrames rowFrames = new RowFrames();
    private final TextLabel[] tabLabels = new TextLabel[2];
    private TabLook idleLook;
    private TabLook hoveredLook;
    private TabLook selectedLook;
    private TabLook disabledLook;
    private SpriteAPI scanline;
    private CustomPanelAPI tabsPanel;
    private PositionAPI placement;
    private boolean tabsOnLeft;
    private float tabLength = MAX_TAB_LENGTH;
    private int hoveredTab = NO_TAB;
    private int fittingCount;
    private boolean showingUnlocked;
    private Boolean pendingUnlocked;
    private Object prunedList;
    private float placedForLeft = Float.NaN;
    private float placedForHeight = Float.NaN;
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
        } catch (Throwable e) {
            tabs.fail(e);
        }
        return tabs;
    }

    private void build() throws Throwable {
        buildLooks();
        scanline = Global.getSettings().getSprite(SCANLINE_CATEGORY, SCANLINE_KEY);
        scanline.setColor(Color.BLACK);
        scanline.setSize(SCANLINE_WIDTH, SCANLINE_HEIGHT);
        PickerKind kind = picker.kind();
        tabLabels[STANDARD_TAB] = new TextLabel(UiFonts.HINT, idleLook.textColor(), LazyFont.TextAnchor.CENTER).set(kind.standardTabText());
        tabLabels[UNLOCKED_TAB] = new TextLabel(UiFonts.HINT, idleLook.textColor(), LazyFont.TextAnchor.CENTER).set(kind.unlockedTabText(fittingCount));
        tabsPanel = Global.getSettings().createCustom(TAB_THICKNESS, MAX_TAB_LENGTH * 2f + TAB_GAP, this);
        placement = picker.dialog().addComponent(tabsPanel);
        place();
    }

    private void buildLooks() {
        SectorAPI sector = Global.getSector();
        FactionAPI tabFaction = sector == null ? null : sector.getFaction(TAB_COLOUR_FACTION);
        Color baseColor = tabFaction == null ? Misc.getBasePlayerColor() : tabFaction.getBaseUIColor();
        Color darkColor = tabFaction == null ? Misc.getDarkPlayerColor() : tabFaction.getDarkUIColor();
        idleLook = new TabLook(darkColor, null, 0f, baseColor);
        hoveredLook = highlighted(baseColor, darkColor, HOVERED_HIGHLIGHT);
        selectedLook = highlighted(baseColor, darkColor, SELECTED_HIGHLIGHT);
        disabledLook = new TabLook(Misc.interpolateColor(darkColor, Color.BLACK, DISABLED_SHADE), null, 0f,
                Misc.scaleAlpha(Misc.interpolateColor(baseColor, Color.BLACK, DISABLED_SHADE), DISABLED_TEXT_ALPHA));
    }

    private static TabLook highlighted(Color baseColor, Color darkColor, float highlight) {
        float glowAlpha = highlight * GLOW_SHARE * Math.min(1f, (darkColor.getAlpha() + GLOW_ALPHA_FLOOR) / FULL_CHANNEL);
        return new TabLook(darkColor, Misc.interpolateColor(baseColor, Color.WHITE, highlight * GLOW_SHARE), glowAlpha,
                Misc.interpolateColor(baseColor, Color.WHITE, highlight));
    }

    private void pressTab(int tabIndex) {
        boolean unlockedPressed = tabIndex == UNLOCKED_TAB;
        if (unlockedPressed && fittingCount <= 0) return;
        SoundPlayerAPI soundPlayer = Global.getSoundPlayer();
        if (soundPlayer != null) {
            soundPlayer.playUISound(CLICK_SOUND, 1f, 1f);
        }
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
                if (list != null && list != prunedList) {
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
        Object refitTab = RefitShipDisplay.currentRefitTab();
        Object shipDisplay = refitTab == null ? null : UiReflection.call(RefitShipDisplay.refitPanelOf(refitTab), RefitShipDisplay.GET_SHIP_DISPLAY);
        return shipDisplay instanceof UIComponentAPI displayComponent ? displayComponent.getPosition().getX() : 0f;
    }

    private boolean tabSelected(int tabIndex) {
        boolean unlockedSelected = pendingUnlocked != null ? pendingUnlocked : showingUnlocked;
        return (tabIndex == UNLOCKED_TAB) == unlockedSelected;
    }

    private TabLook lookOf(int tabIndex) {
        if (tabIndex == UNLOCKED_TAB && fittingCount <= 0) return disabledLook;
        if (tabSelected(tabIndex)) return selectedLook;
        return hoveredTab == tabIndex ? hoveredLook : idleLook;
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
        float centreX = panelPosition.getCenterX();
        float panelTop = panelPosition.getY() + panelPosition.getHeight();
        for (int tabIndex = STANDARD_TAB; tabIndex <= UNLOCKED_TAB; tabIndex++) {
            renderTab(tabIndex, centreX, panelTop - tabTop(tabIndex) - tabLength / 2f, alphaMult);
        }
        if (showingUnlocked && prunedList instanceof UIComponentAPI listComponent) {
            rowFrames.render(listComponent.getPosition(), alphaMult);
        }
    }

    private void renderTab(int tabIndex, float centreX, float centreY, float alphaMult) {
        TabLook look = lookOf(tabIndex);
        float left = -tabLength / 2f;
        float bottom = -TAB_THICKNESS / 2f;
        GL11.glPushMatrix();
        GL11.glTranslatef(Math.round(centreX), Math.round(centreY), 0f);
        GL11.glRotatef(TAB_ANGLE, 0f, 0f, 1f);
        try (GlScope scope = GlScope.save(GlScope.DRAW_ATTRIBS)) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glColorMask(false, false, false, true);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ZERO);
            GL11.glColor4f(0f, 0f, 0f, 0f);
            GL11.glRectf(left - 1f, bottom - 1f, left + tabLength + 1f, bottom + TAB_THICKNESS + 1f);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ZERO);
            GL11.glColor4f(0f, 0f, 0f, alphaMult);
            fillTabShape(left, bottom);
            scanline.setBlendFunc(GL11.GL_ZERO, GL11.GL_SRC_ALPHA);
            scanline.renderRegion(left, bottom + SCANLINE_HALF_TEXEL, 0f, 0f, tabLength / SCANLINE_WIDTH, TAB_THICKNESS / SCANLINE_HEIGHT);
            GL11.glColorMask(true, true, true, false);
            scanline.setBlendFunc(GL11.GL_DST_ALPHA, GL11.GL_ONE_MINUS_DST_ALPHA);
            scanline.renderRegion(left, bottom + SCANLINE_HALF_TEXEL, 0f, 0f, tabLength / SCANLINE_WIDTH, TAB_THICKNESS / SCANLINE_HEIGHT);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Misc.setColor(look.fillColor(), alphaMult);
            fillTabShape(left, bottom);
            if (look.glowColor() != null) {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                Misc.setColor(look.glowColor(), look.glowAlpha() * alphaMult);
                fillTabShape(left, bottom);
            }
            GL11.glColorMask(true, true, true, true);
        }
        TextLabel label = tabLabels[tabIndex];
        label.setColor(look.textColor());
        label.setAlpha(alphaMult);
        label.draw(0f, 0f);
        GL11.glPopMatrix();
    }

    private void fillTabShape(float left, float bottom) {
        float right = left + tabLength;
        float top = bottom + TAB_THICKNESS;
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        if (tabsOnLeft) {
            GL11.glVertex2f(left, bottom);
            GL11.glVertex2f(right, bottom);
            GL11.glVertex2f(left, top - TAB_CUT);
            GL11.glVertex2f(right, top - TAB_CUT);
            GL11.glVertex2f(left + TAB_CUT, top);
            GL11.glVertex2f(right - TAB_CUT, top);
        } else {
            GL11.glVertex2f(left + TAB_CUT, bottom);
            GL11.glVertex2f(right - TAB_CUT, bottom);
            GL11.glVertex2f(left, bottom + TAB_CUT);
            GL11.glVertex2f(right, bottom + TAB_CUT);
            GL11.glVertex2f(left, top);
            GL11.glVertex2f(right, top);
        }
        GL11.glEnd();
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
