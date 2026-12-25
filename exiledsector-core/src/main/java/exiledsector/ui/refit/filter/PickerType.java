package exiledsector.ui.refit.filter;

import exiledsector.ui.refit.RefitPicker;

import java.util.List;

enum PickerType {

    WEAPONS(RefitPicker.WEAPONS,
            List.of(SortKey.NAME, SortKey.OP, SortKey.RANGE, SortKey.DAMAGE, SortKey.DPS, SortKey.EFFICIENCY),
            List.of(FilterStat.RANGE, FilterStat.DPS, FilterStat.DAMAGE, FilterStat.EFFICIENCY), List.of(WeaponTrait.values())),
    FIGHTERS(RefitPicker.FIGHTERS,
            List.of(SortKey.NAME, SortKey.OP, SortKey.RANGE, SortKey.REFIT_TIME, SortKey.WING_SIZE),
            List.of(FilterStat.WING_RANGE, FilterStat.REFIT_TIME, FilterStat.WING_SIZE), List.of());

    private final RefitPicker picker;
    private final List<SortKey> sortKeys;
    private final List<FilterStat> sliderStats;
    private final List<WeaponTrait> traits;

    PickerType(RefitPicker picker, List<SortKey> sortKeys, List<FilterStat> sliderStats, List<WeaponTrait> traits) {
        this.picker = picker;
        this.sortKeys = sortKeys;
        this.sliderStats = sliderStats;
        this.traits = traits;
    }

    static PickerType of(RefitPicker picker) {
        for (PickerType pickerType : values()) {
            if (pickerType.picker == picker) {
                return pickerType;
            }
        }
        throw new IllegalArgumentException("No filters for the " + picker + " picker");
    }

    Class<?> pickerClass() throws ClassNotFoundException {
        return picker.dialogClass();
    }

    List<SortKey> sortKeys() {
        return sortKeys;
    }

    List<FilterStat> sliderStats() {
        return sliderStats;
    }

    List<WeaponTrait> traits() {
        return traits;
    }
}
