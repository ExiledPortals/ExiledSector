package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.i18n.I18n;
import exiledsector.skills.skilleffect.DamageMix;
import exiledsector.skills.skilleffect.WeaponMixContext;
import exiledsector.skills.skilleffect.WeaponMixes;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class DamageSplitLayout {

    static final int LAYOUT_ATTEMPTS = 10;
    static final String GET_CONTENTS = "getContents";

    private final TooltipMakerAPI tooltip;
    private final WeaponSpecAPI spec;
    private final DamageMix mix;
    private StatGrid splitGrid;
    private int attemptsLeft = LAYOUT_ATTEMPTS;

    private DamageSplitLayout(TooltipMakerAPI tooltip, WeaponSpecAPI spec, DamageMix mix) {
        this.tooltip = tooltip;
        this.spec = spec;
        this.mix = mix;
    }

    static DamageSplitLayout attachTo(Object shownTooltip, Class<?> tooltipClass) throws Throwable {
        if (!tooltipClass.isInstance(shownTooltip) || !(shownTooltip instanceof TooltipMakerAPI tooltipMaker)) return null;
        WeaponSpecAPI spec = UiReflection.fieldOfType(shownTooltip, WeaponSpecAPI.class);
        if (spec == null) return null;
        DamageMix mix = WeaponMixes.of(new WeaponMixContext(refitShipStats(), spec, hoveredSlot(shownTooltip)));
        if (!DamageSplitText.changesDamage(spec, mix)) return null;
        DamageSplitLayout layout = new DamageSplitLayout(tooltipMaker, spec, mix);
        layout.keepApplied();
        return layout;
    }

    Object tooltip() {
        return tooltip;
    }

    void keepApplied() throws Throwable {
        if (splitGrid != null) {
            if (splitGrid.isAttached()) return;
            splitGrid = null;
            attemptsLeft = LAYOUT_ATTEMPTS;
        }
        if (attemptsLeft <= 0) return;
        attemptsLeft--;
        if (UiReflection.call(tooltip, GET_CONTENTS) instanceof UIComponentAPI contents) {
            splitGrid = apply(contents);
        }
    }

    private StatGrid apply(UIComponentAPI contents) throws Throwable {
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
        List<StatGrid.StatRow> splitRows = I18n.forGameText(() -> DamageSplitText.rows(spec, mix, shownValues));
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
