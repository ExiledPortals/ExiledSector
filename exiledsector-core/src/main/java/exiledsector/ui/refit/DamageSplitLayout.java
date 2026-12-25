package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.i18n.I18n;
import exiledsector.skills.skilleffect.damage.DamageMix;
import exiledsector.skills.skilleffect.damage.WeaponMixContext;
import exiledsector.skills.skilleffect.damage.WeaponMixes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class DamageSplitLayout implements TooltipDresser.Dressing {

    static final int LAYOUT_ATTEMPTS = 10;
    static final String GET_CONTENTS = "getContents";
    static final String WEAPON_COUNT_MARK = " \u00D7";

    private record MixedWeapon(WeaponSpecAPI spec, DamageMix mix, float fireRateMult) {
    }

    private final TooltipMakerAPI tooltip;
    private final MixedWeapon shownWeapon;
    private final FighterWingSpecAPI shownWing;
    private final Map<WeaponSpecAPI, MixedWeapon> wingWeapons = new HashMap<>();
    private StatGrid splitGrid;
    private Object watchedChild;
    private int attemptsLeft = LAYOUT_ATTEMPTS;

    private DamageSplitLayout(TooltipMakerAPI tooltip, MixedWeapon shownWeapon, FighterWingSpecAPI shownWing) {
        this.tooltip = tooltip;
        this.shownWeapon = shownWeapon;
        this.shownWing = shownWing;
    }

    static DamageSplitLayout attachTo(Object shownTooltip, Class<?> tooltipClass) throws Throwable {
        if (!tooltipClass.isInstance(shownTooltip) || !(shownTooltip instanceof TooltipMakerAPI tooltipMaker)) return null;
        DamageSplitLayout layout;
        WeaponSpecAPI spec = UiReflection.fieldOfType(shownTooltip, WeaponSpecAPI.class);
        if (spec != null) {
            MutableShipStatsAPI shipStats = refitShipStats();
            DamageMix mix = WeaponMixes.of(new WeaponMixContext(shipStats, spec, hoveredSlot(shownTooltip)));
            if (!DamageSplitText.changesDamage(spec, mix)) return null;
            layout = new DamageSplitLayout(tooltipMaker, new MixedWeapon(spec, mix, WeaponMixes.fireRateMult(shipStats, spec)), null);
        } else {
            FighterWingSpecAPI wing = UiReflection.fieldOfType(shownTooltip, FighterWingSpecAPI.class);
            if (wing == null) return null;
            layout = new DamageSplitLayout(tooltipMaker, null, wing);
        }
        layout.keepApplied();
        return layout;
    }

    @Override
    public Object tooltip() {
        return tooltip;
    }

    @Override
    public void keepShown(Object screenPanel) throws Throwable {
        keepApplied();
    }

    void keepApplied() throws Throwable {
        if (splitGrid != null) {
            if (splitGrid.isAttached()) return;
            splitGrid = null;
            attemptsLeft = LAYOUT_ATTEMPTS;
        }
        if (!(UiReflection.call(tooltip, GET_CONTENTS) instanceof UIComponentAPI contents)) return;
        Object lastChild = lastChild(contents);
        if (lastChild != watchedChild) {
            watchedChild = lastChild;
            attemptsLeft = LAYOUT_ATTEMPTS;
        }
        if (attemptsLeft <= 0) return;
        attemptsLeft--;
        MixedWeapon weapon = shownWeapon != null ? shownWeapon : wingWeaponIn(contents);
        if (weapon != null) {
            splitGrid = apply(contents, weapon);
        }
    }

    private MixedWeapon wingWeaponIn(UIComponentAPI contents) throws Throwable {
        List<?> children = UiReflection.children(contents);
        String pageTitle = !children.isEmpty() && children.get(0) instanceof LabelAPI titleLabel ? titleLabel.getText() : null;
        if (pageTitle != null) {
            for (String slotId : shownWing.getVariant().getFittedWeaponSlots()) {
                WeaponSpecAPI spec = shownWing.getVariant().getWeaponSpec(slotId);
                if (spec != null && pageTitle.startsWith(spec.getWeaponName() + WEAPON_COUNT_MARK)) {
                    MixedWeapon weapon = wingWeapons.computeIfAbsent(spec,
                            shownSpec -> new MixedWeapon(shownSpec, WeaponMixes.of(WeaponMixContext.onWing(shownWing, shownSpec)), 1f));
                    if (DamageSplitText.changesDamage(spec, weapon.mix())) return weapon;
                    break;
                }
            }
        }
        attemptsLeft = 0;
        return null;
    }

    private static Object lastChild(UIComponentAPI contents) throws Throwable {
        List<?> children = UiReflection.children(contents);
        return children.isEmpty() ? null : children.get(children.size() - 1);
    }

    private StatGrid apply(UIComponentAPI contents, MixedWeapon weapon) throws Throwable {
        WeaponSpecAPI spec = weapon.spec();
        DamageMix mix = weapon.mix();
        List<StatGrid> grids = StatGrid.findIn(contents);
        StatGrid damageGrid = null;
        StatGrid damageTypeGrid = null;
        for (StatGrid grid : grids) {
            if (damageGrid == null && (grid.indexOf(DamageSplitText.DAMAGE_ROW) != null || grid.indexOf(DamageSplitText.DPS_ROW) != null
                    || grid.indexOf(DamageSplitText.SUSTAINED_DPS_ROW) != null || grid.indexOf(DamageSplitText.SHORT_SUSTAINED_DPS_ROW) != null)) {
                damageGrid = grid;
            } else if (damageTypeGrid == null && grid.indexOf(DamageSplitText.DAMAGE_TYPE_ROW) != null) {
                damageTypeGrid = grid;
            }
        }
        if (damageGrid == null || !TooltipLayout.laidOut(contents, damageGrid.component())) return null;
        Map<String, String> shownValues = damageGrid.shownValues();
        Set<String> replacedRows = DamageSplitText.replacedRows(shownValues);
        int[] replacedRange = damageGrid.contiguousRange(replacedRows);
        if (replacedRange == null) return null;
        List<StatGrid.StatRow> splitRows = I18n.forGameText(() -> DamageSplitText.rows(spec, mix, weapon.fireRateMult(), shownValues));
        StatGrid.StatRow fluxTypeRow = I18n.forGameText(() -> DamageSplitText.fluxTypeRow(spec, mix));
        float heightChange = 0f;
        if (damageTypeGrid != null) {
            heightChange += TooltipLayout.grow(damageTypeGrid, replaceDamageType(damageTypeGrid, fluxTypeRow));
        }
        heightChange += TooltipLayout.grow(damageGrid, damageGrid.replace(replacedRange[0], replacedRange[1], splitRows));
        TooltipLayout.resize(tooltip, contents, heightChange);
        return damageGrid;
    }

    private static float replaceDamageType(StatGrid grid, StatGrid.StatRow fluxTypeRow) throws Throwable {
        int typeIndex = grid.indexOf(DamageSplitText.DAMAGE_TYPE_ROW);
        StatGrid.Row descriptionRow = grid.row(typeIndex + 1);
        int lastIndex = descriptionRow != null && descriptionRow.name().isEmpty() ? typeIndex + 1 : typeIndex;
        return grid.replace(typeIndex, lastIndex, List.of(fluxTypeRow));
    }

    private static MutableShipStatsAPI refitShipStats() throws Throwable {
        Object shipDisplay = RefitShipDisplay.currentShipDisplay();
        return shipDisplay != null && UiReflection.call(shipDisplay, "getShip") instanceof ShipAPI displayedShip ? displayedShip.getMutableStats() : null;
    }

    private static WeaponSlotAPI hoveredSlot(Object shownTooltip) throws Throwable {
        Object beforeShowing = UiReflection.call(shownTooltip, "getBeforeShowing");
        if (beforeShowing == null) return null;
        WeaponSlotAPI slot = UiReflection.fieldOfType(beforeShowing, WeaponSlotAPI.class);
        if (slot != null) return slot;
        for (UiReflection.DeclaredField field : UiReflection.instanceFields(beforeShowing.getClass())) {
            if (!field.type().isPrimitive()) {
                WeaponSlotAPI ownerSlot = UiReflection.fieldOfType(UiReflection.fieldNamed(beforeShowing, field.name(), Object.class), WeaponSlotAPI.class);
                if (ownerSlot != null) return ownerSlot;
            }
        }
        return null;
    }
}
