package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.items.weapon.UnlockedWeaponFitting;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.UiClip;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class UnlockedWeaponPickerTabs extends BaseCustomUIPanelPlugin {

    static final float TAB_WIDTH = 120f;
    static final float TAB_HEIGHT = 25f;
    static final float TAB_GAP = 3f;
    static final float EDGE_GAP = 4f;
    static final float FRAME_LINE_WIDTH = 1f;
    static final String STANDARD_TAB_ID = "exiledSector_weaponPickerStandard";
    static final String UNLOCKED_TAB_ID = "exiledSector_weaponPickerUnlocked";
    private static final int UNIQUE_BASE_NAME_LABEL_INDEX = 1;

    private final UnlockedWeaponPicker picker;
    private final RowFrames rowFrames = new RowFrames();
    private CustomPanelAPI tabsPanel;
    private PositionAPI placement;
    private ButtonAPI standardTab;
    private ButtonAPI unlockedTab;
    private int fittingCount;
    private boolean showingUnlocked;
    private Boolean pendingUnlocked;
    private Object prunedList;
    private float placedForRight = Float.NaN;
    private boolean failed;

    private UnlockedWeaponPickerTabs(UnlockedWeaponPicker picker) {
        this.picker = picker;
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the toggle off instead of breaking the refit screen
    @SuppressWarnings("java:S1181")
    static UnlockedWeaponPickerTabs attach(UIPanelAPI dialog) {
        UnlockedWeaponPickerTabs tabs = new UnlockedWeaponPickerTabs(new UnlockedWeaponPicker(dialog));
        try {
            WeaponSlotAPI slot = tabs.picker.slot();
            tabs.fittingCount = slot == null ? 0 : UnlockedWeaponSpecs.countFitting(storedWeapons(), slot::weaponFits);
            tabs.build();
            if (UnlockedWeaponPickerMode.unlockedChosen() && tabs.fittingCount > 0) {
                tabs.show(true);
            }
            tabs.syncTabs();
        } catch (Throwable e) {
            tabs.fail(e);
        }
        return tabs;
    }

    private static List<UnlockedWeapon> storedWeapons() {
        return UnlockedItemLoan.stored(ItemStore.get(), PlayerFleet.members(), UnlockedWeaponFitting.INSTANCE);
    }

    private void build() {
        float panelHeight = TAB_HEIGHT * 2f + TAB_GAP;
        tabsPanel = Global.getSettings().createCustom(TAB_WIDTH, panelHeight, this);
        TooltipMakerAPI element = tabsPanel.createUIElement(TAB_WIDTH, panelHeight, false);
        Color base = Misc.getBasePlayerColor();
        Color dark = Misc.getDarkPlayerColor();
        Color bright = Misc.getBrightPlayerColor();
        standardTab = element.addAreaCheckbox(I18n.forGameText(() -> Translation.text("unlockedWeapon.refit.standard")), STANDARD_TAB_ID,
                base, dark, bright, TAB_WIDTH, TAB_HEIGHT, 0f);
        unlockedTab = element.addAreaCheckbox(I18n.forGameText(() -> Translation.msg("unlockedWeapon.refit.unlocked").arg("count", fittingCount).text()),
                UNLOCKED_TAB_ID, base, dark, bright, TAB_WIDTH, TAB_HEIGHT, TAB_GAP);
        tabsPanel.addUIElement(element).inTL(0f, 0f);
        placement = picker.dialog().addComponent(tabsPanel);
        place();
    }

    @Override
    public void buttonPressed(Object buttonId) {
        if (failed) return;
        boolean unlockedPressed = UNLOCKED_TAB_ID.equals(buttonId);
        if (STANDARD_TAB_ID.equals(buttonId) || unlockedPressed) {
            boolean unlockedWanted = unlockedPressed && fittingCount > 0;
            pendingUnlocked = unlockedWanted == showingUnlocked ? null : unlockedWanted;
            syncTabs();
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (failed || tabsPanel == null) return;
        PositionAPI panelPosition = tabsPanel.getPosition();
        for (InputEventAPI event : events) {
            if (!event.isConsumed() && (event.isLMBDownEvent() || event.isLMBUpEvent())
                    && panelPosition.containsEvent(event)
                    && !standardTab.getPosition().containsEvent(event) && !unlockedTab.getPosition().containsEvent(event)) {
                event.consume();
            }
        }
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
                UnlockedWeaponPickerMode.choose(unlocked);
                syncTabs();
            }
            if (showingUnlocked) {
                Object list = picker.list();
                if (list != null && list != prunedList) {
                    pruneAndDress(list);
                }
            }
            if (picker.dialog().getPosition().getX() + picker.dialog().getPosition().getWidth() != placedForRight) {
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
            UnlockedItemLoan.lend(cargo, UnlockedWeaponFitting.INSTANCE, storedWeapons());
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
        Map<String, UnlockedWeapon> weaponsBySpecId = UnlockedItemLoan.bySpecId(ItemStore.get().owned(), UnlockedWeapon.class);
        for (Object row : UnlockedWeaponPicker.rows(list)) {
            WeaponSpecAPI spec = UnlockedWeaponPicker.specOf(row);
            UnlockedWeapon weapon = spec == null ? null : weaponsBySpecId.get(spec.getWeaponId());
            if (weapon != null && row instanceof UIComponentAPI rowComponent) {
                dress(row, spec, weapon);
                rowFrames.add(rowComponent, weapon.rarity().color());
            }
        }
    }

    private static void dress(Object row, WeaponSpecAPI spec, UnlockedWeapon weapon) throws Throwable {
        UIPanelAPI content = UnlockedWeaponPicker.contentOf(row);
        if (content == null) return;
        List<?> contentChildren = UiReflection.children(content);
        Color rarityColor = weapon.rarity().color();
        for (Object child : contentChildren) {
            if (child instanceof LabelAPI nameLabel && spec.getWeaponName().equals(nameLabel.getText())) {
                int alpha = nameLabel.getColor() == null ? 255 : nameLabel.getColor().getAlpha();
                nameLabel.setColor(new Color(rarityColor.getRed(), rarityColor.getGreen(), rarityColor.getBlue(), alpha));
                break;
            }
        }
        WeaponSpecAPI baseSpec = UnlockedWeaponSpecs.baseSpec(weapon.baseWeaponId());
        if (weapon.rarity() == ItemRarity.UNIQUE && baseSpec != null && contentChildren.size() > UNIQUE_BASE_NAME_LABEL_INDEX
                && contentChildren.get(UNIQUE_BASE_NAME_LABEL_INDEX) instanceof LabelAPI baseNameLabel) {
            baseNameLabel.setText(baseSpec.getWeaponName());
        }
    }

    private void place() {
        PositionAPI dialogPosition = picker.dialog().getPosition();
        float dialogRight = dialogPosition.getX() + dialogPosition.getWidth();
        float outsideOffset = -(EDGE_GAP + TAB_WIDTH);
        float screenClampOffset = dialogRight - Global.getSettings().getScreenWidth();
        placement.inTR(Math.max(outsideOffset, screenClampOffset), 0f);
        placedForRight = dialogRight;
    }

    private void syncTabs() {
        boolean unlockedSelected = pendingUnlocked != null ? pendingUnlocked : showingUnlocked;
        standardTab.setChecked(!unlockedSelected);
        unlockedTab.setChecked(unlockedSelected);
        unlockedTab.setEnabled(fittingCount > 0);
    }

    void fail(Throwable e) {
        failed = true;
        UnlockedWeaponRefitWatcher.GUARD.disable(e);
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
        if (!failed && showingUnlocked && prunedList instanceof UIComponentAPI listComponent) {
            rowFrames.render(listComponent.getPosition(), alphaMult);
        }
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
