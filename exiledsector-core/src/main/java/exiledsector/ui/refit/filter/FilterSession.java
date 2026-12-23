package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ui.refit.PickerList;
import exiledsector.ui.refit.RefitShipDisplay;
import exiledsector.ui.refit.UiReflection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static exiledsector.ui.refit.UiReflection.call;

final class FilterSession {

    static final String FILTER_BAR_MARKER = "setChecked";
    static final int FILTER_BAR_MARKER_PARAMETERS = 2;
    static final float FILTER_BAR_GAP = 1f;
    static final float SCREEN_MARGIN = 40f;

    private final PickerType pickerType;
    private final UIPanelAPI dialog;
    private final FilterState state;
    private final SearchMode searchMode;
    private final PickerContext context;
    private final Map<String, WeaponEntry> weaponEntries = new HashMap<>();
    private final Map<String, WingEntry> wingEntries = new HashMap<>();
    private Object handledList;
    private int handledRevision;
    private FilterPanel filterPanel;
    private boolean searchFocused = true;

    FilterSession(PickerType pickerType, UIPanelAPI dialog) throws Throwable {
        this.pickerType = pickerType;
        this.dialog = dialog;
        this.state = FilterState.of(pickerType);
        this.searchMode = PickerFilterSettings.searchMode();
        this.context = new PickerContext(refitShip(), Global.getSector().getPlayerStats(), UiReflection.fieldOfType(dialog, WeaponSlotAPI.class));
        this.handledRevision = state.revision();
    }

    private static ShipAPI refitShip() throws Throwable {
        Object shipDisplay = RefitShipDisplay.currentShipDisplay();
        return call(shipDisplay, "getShip") instanceof ShipAPI displayedShip ? displayedShip : null;
    }

    UIPanelAPI dialog() {
        return dialog;
    }

    void advance() throws Throwable {
        if (state.revision() != handledRevision) {
            rebuild();
            return;
        }
        Object list = PickerList.of(dialog);
        if (list == null || list == handledList) {
            return;
        }
        keepPanelInput();
        afterBuild(list);
    }

    private void keepPanelInput() {
        if (filterPanel != null) {
            searchFocused = filterPanel.searchFocused();
            filterPanel.commitSearch();
        }
    }

    void rebuild() throws Throwable {
        keepPanelInput();
        handledRevision = state.revision();
        call(dialog, PickerList.REBUILD_PICKER);
        Object list = PickerList.of(dialog);
        if (list != null) {
            afterBuild(list);
        }
    }

    void close() {
        if (filterPanel != null) {
            filterPanel.dispose();
            filterPanel = null;
        }
    }

    private void afterBuild(Object list) throws Throwable {
        handledList = list;
        List<Object> removedRows = new ArrayList<>();
        for (Object row : PickerList.rows(list)) {
            PickerEntry entry = entryOf(row);
            if (entry != null && !state.shows(entry, searchMode)) {
                removedRows.add(row);
            }
        }
        PickerList.removeRows(dialog, pickerType.pickerClass(), list, removedRows);
        PickerList.reorder(list, PickerSort.sorted(PickerList.rows(list), this::entryOf, this::isFree, state, searchMode));
        if (!removedRows.isEmpty() && PickerList.rows(list).isEmpty()) {
            addNoMatchesLabel(list);
        }
        addFilterPanel(list);
    }

    private void addNoMatchesLabel(Object list) throws Throwable {
        if (call(dialog, PickerList.PICKER_INNER_PANEL) instanceof UIPanelAPI innerPanel && list instanceof UIComponentAPI listComponent) {
            PositionAPI listPosition = listComponent.getPosition();
            innerPanel.addComponent(NoMatchesLabel.create(listPosition.getWidth(), listPosition.getHeight())).inTL(0f, 0f);
        }
    }

    private void addFilterPanel(Object list) throws Throwable {
        if (!(call(dialog, PickerList.PICKER_INNER_PANEL) instanceof UIPanelAPI innerPanel)
                || !(UiReflection.childWithMethod(innerPanel, FILTER_BAR_MARKER, FILTER_BAR_MARKER_PARAMETERS) instanceof UIComponentAPI filterBar)) {
            throw new IllegalStateException("The picker's filter bar was not found");
        }
        List<UIComponentAPI> belowFilterBar = componentsFrom(innerPanel, list);
        close();
        filterPanel = FilterPanel.create(state, filterBar.getPosition().getWidth(), searchFocused);
        innerPanel.addComponent(filterPanel.panel()).belowLeft(filterBar, FILTER_BAR_GAP);
        for (UIComponentAPI component : belowFilterBar) {
            component.getPosition().belowLeft(filterPanel.panel(), 0f);
        }
        PickerList.growDialog(dialog, pickerType.pickerClass(), FilterPanel.heightFor(pickerType) + FILTER_BAR_GAP);
        float excessHeight = dialog.getPosition().getHeight() - (Global.getSettings().getScreenHeight() - 2f * SCREEN_MARGIN);
        PickerList.dropRowsToFit(dialog, pickerType.pickerClass(), list, excessHeight);
    }

    private static List<UIComponentAPI> componentsFrom(UIPanelAPI innerPanel, Object list) throws Throwable {
        List<UIComponentAPI> components = new ArrayList<>();
        boolean fromList = false;
        for (Object child : UiReflection.children(innerPanel)) {
            fromList |= child == list;
            if (fromList && child instanceof UIComponentAPI component) {
                components.add(component);
            }
        }
        return components;
    }

    // java:S1181: UiReflection calls declare Throwable; a row that can't be read is left where vanilla put it
    @SuppressWarnings("java:S1181")
    private Object availableOf(Object row) {
        try {
            if (pickerType == PickerType.WEAPONS) {
                UIPanelAPI content = PickerList.rowContent(row);
                return content == null ? null : call(content, PickerList.ROW_CONTENT_MARKER);
            }
            return call(row, "getCustomData");
        } catch (Throwable e) {
            return null;
        }
    }

    private PickerEntry entryOf(Object row) {
        Object available = availableOf(row);
        if (available instanceof AutofitPlugin.AvailableWeapon weapon && weapon.getSpec() != null) {
            return weaponEntry(weapon.getSpec());
        }
        if (available instanceof AutofitPlugin.AvailableFighter fighter && fighter.getWingSpec() != null) {
            return wingEntry(fighter.getWingSpec());
        }
        return null;
    }

    private boolean isFree(Object row) {
        Object available = availableOf(row);
        if (available instanceof AutofitPlugin.AvailableWeapon weapon) {
            return weapon.getPrice() <= 0f;
        }
        return available instanceof AutofitPlugin.AvailableFighter fighter && fighter.getPrice() <= 0f;
    }

    private WeaponEntry weaponEntry(WeaponSpecAPI spec) {
        return weaponEntries.computeIfAbsent(spec.getWeaponId(), weaponId -> new WeaponEntry(spec, context, this::effectiveRange));
    }

    private WingEntry wingEntry(FighterWingSpecAPI spec) {
        return wingEntries.computeIfAbsent(spec.getId(), wingId -> new WingEntry(spec, context.shipStats()));
    }

    private double effectiveRange(WeaponSpecAPI spec) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (context.ship() == null || engine == null) {
            return spec.getMaxRange();
        }
        try {
            return engine.createFakeWeapon(context.ship(), spec.getWeaponId()).getRange();
        } catch (RuntimeException e) {
            return spec.getMaxRange();
        }
    }
}
