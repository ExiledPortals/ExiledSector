package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import exiledsector.ExiledSector;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.HoloShapes;
import exiledsector.ui.util.UnitCircle;

import java.util.List;
import java.util.Map;

final class UnlockedWeaponSlotRings extends BaseCustomUIPanelPlugin {

    static final float REFRESH_SECONDS = 0.25f;
    static final float RING_RADIUS_SHARE = 0.4f;
    static final float RING_LINE_WIDTH = 1.5f;
    static final float RING_ALPHA = 0.9f;
    static final int RING_SEGMENTS = 32;
    private static final UnitCircle RING_CIRCLE = UnitCircle.of(RING_SEGMENTS);
    private static final InjectionGuard GUARD = new InjectionGuard(UnlockedWeaponSlotRings.class,
            ExiledSector.LOG_PREFIX + "The rarity rings around mounted DRM-unlocked weapons in the refit screen are off until the game restarts");

    private final Object shipDisplay;
    private CustomPanelAPI ringPanel;
    private final IntervalUtil refreshInterval = new IntervalUtil(REFRESH_SECONDS, REFRESH_SECONDS);
    private String slotButtonListFieldName;
    private boolean stale = true;
    private final ColouredComponents ringedButtons = new ColouredComponents();

    private UnlockedWeaponSlotRings(Object shipDisplay) {
        this.shipDisplay = shipDisplay;
    }

    // java:S1181: the ship display is a vanilla panel reached by reflection; any failure only turns the rings off
    @SuppressWarnings("java:S1181")
    static UnlockedWeaponSlotRings attachToCurrentShipDisplay(UnlockedWeaponSlotRings attached) {
        if (GUARD.failed()) return null;
        try {
            Object shipDisplay = RefitShipDisplay.currentShipDisplay();
            if (!(shipDisplay instanceof UIPanelAPI displayPanel)) return null;
            if (attached != null && attached.shipDisplay == shipDisplay && UiReflection.children(displayPanel).contains(attached.ringPanel)) {
                return attached;
            }
            List<CustomPanelAPI> existing = UiReflection.childPanelsWithPlugin(displayPanel, UnlockedWeaponSlotRings.class);
            if (!existing.isEmpty()) return (UnlockedWeaponSlotRings) existing.get(0).getPlugin();
            UnlockedWeaponSlotRings rings = new UnlockedWeaponSlotRings(shipDisplay);
            PositionAPI displayPosition = displayPanel.getPosition();
            CustomPanelAPI ringPanel = Global.getSettings().createCustom(displayPosition.getWidth(), displayPosition.getHeight(), rings);
            displayPanel.addComponent(ringPanel).inTL(0f, 0f);
            rings.ringPanel = ringPanel;
            return rings;
        } catch (Throwable e) {
            GUARD.disable(e);
            return null;
        }
    }

    void invalidate() {
        stale = true;
    }

    // java:S1181: the ship display is a vanilla panel reached by reflection; any failure only turns the rings off
    @SuppressWarnings("java:S1181")
    @Override
    public void advance(float amount) {
        if (GUARD.failed()) return;
        refreshInterval.advance(amount);
        if (!stale && !refreshInterval.intervalElapsed()) return;
        stale = false;
        try {
            refresh();
        } catch (Throwable e) {
            ringedButtons.clear();
            GUARD.disable(e);
        }
    }

    private void refresh() throws Throwable {
        ringedButtons.clear();
        WeaponPickerKind weaponKind = WeaponPickerKind.INSTANCE;
        if (!weaponKind.familyOn() || !(UiReflection.call(shipDisplay, RefitShipDisplay.GET_CURRENT_VARIANT) instanceof ShipVariantAPI variant)) {
            return;
        }
        Map<String, UnlockedWeapon> weaponsBySpecId = null;
        for (Object button : slotButtons()) {
            WeaponSlotAPI slot = slotOf(button);
            String weaponId = slot == null ? null : variant.getWeaponId(slot.getId());
            if (!weaponKind.isUnlockedId(weaponId) || !(button instanceof UIComponentAPI buttonComponent)) continue;
            if (weaponsBySpecId == null) {
                weaponsBySpecId = weaponKind.ownedBySpecId();
            }
            UnlockedWeapon weapon = weaponsBySpecId.get(weaponId);
            if (weapon != null) {
                ringedButtons.add(buttonComponent, weapon.rarity().color());
            }
        }
    }

    private List<?> slotButtons() throws Throwable {
        if (slotButtonListFieldName == null) {
            for (UiReflection.DeclaredField field : UiReflection.instanceFields(shipDisplay.getClass())) {
                if (List.class.isAssignableFrom(field.type()) && holdsSlotButtons(UiReflection.fieldNamed(shipDisplay, field.name(), List.class))) {
                    slotButtonListFieldName = field.name();
                    break;
                }
            }
            if (slotButtonListFieldName == null) return List.of();
        }
        List<?> buttons = UiReflection.fieldNamed(shipDisplay, slotButtonListFieldName, List.class);
        return buttons == null ? List.of() : buttons;
    }

    private static boolean holdsSlotButtons(List<?> candidates) throws Throwable {
        return candidates != null && !candidates.isEmpty() && slotOf(candidates.get(0)) != null;
    }

    private static WeaponSlotAPI slotOf(Object button) throws Throwable {
        return button instanceof ButtonAPI ? UiReflection.fieldOfType(UiReflection.call(button, "getRenderer"), WeaponSlotAPI.class) : null;
    }

    @Override
    public void render(float alphaMult) {
        if (ringedButtons.count() == 0) return;
        try (GlScope scope = GlScope.flat()) {
            for (int index = 0; index < ringedButtons.count(); index++) {
                PositionAPI buttonPosition = ringedButtons.component(index).getPosition();
                float radius = Math.min(buttonPosition.getWidth(), buttonPosition.getHeight()) * RING_RADIUS_SHARE;
                HoloShapes.circle(buttonPosition.getCenterX(), buttonPosition.getCenterY(), radius, RING_CIRCLE, ringedButtons.colour(index),
                        RING_LINE_WIDTH, alphaMult * RING_ALPHA);
            }
        }
    }
}
