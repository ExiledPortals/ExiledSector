package exiledsector.ui.refit.filter;

import java.util.List;
import java.util.Set;

interface PickerEntry {

    String name();

    List<String> designNames();

    Set<DamageFilter> dealt();

    boolean has(WeaponTrait trait);

    float stat(FilterStat stat);

    float sortValue(SortKey key);
}
