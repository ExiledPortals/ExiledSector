package exiledsector.ui.refit.filter;

import java.util.List;

enum PickerType {

    WEAPONS("com.fs.starfarer.coreui.refit.WeaponPickerDialog",
            List.of(SortKey.NAME, SortKey.OP, SortKey.RANGE, SortKey.DAMAGE, SortKey.DPS, SortKey.EFFICIENCY),
            List.of(FilterStat.RANGE, FilterStat.DPS, FilterStat.DAMAGE, FilterStat.EFFICIENCY), List.of(WeaponTrait.values())),
    FIGHTERS("com.fs.starfarer.coreui.refit.FighterPickerDialog",
            List.of(SortKey.NAME, SortKey.OP, SortKey.RANGE, SortKey.REFIT_TIME, SortKey.WING_SIZE),
            List.of(FilterStat.WING_RANGE, FilterStat.REFIT_TIME, FilterStat.WING_SIZE), List.of());

    private final String pickerClassName;
    private final List<SortKey> sortKeys;
    private final List<FilterStat> sliderStats;
    private final List<WeaponTrait> traits;
    private Class<?> pickerClass;

    PickerType(String pickerClassName, List<SortKey> sortKeys, List<FilterStat> sliderStats, List<WeaponTrait> traits) {
        this.pickerClassName = pickerClassName;
        this.sortKeys = sortKeys;
        this.sliderStats = sliderStats;
        this.traits = traits;
    }

    Class<?> pickerClass() throws ClassNotFoundException {
        if (pickerClass == null) {
            pickerClass = Class.forName(pickerClassName, false, PickerType.class.getClassLoader());
        }
        return pickerClass;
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
