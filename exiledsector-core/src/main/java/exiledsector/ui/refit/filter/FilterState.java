package exiledsector.ui.refit.filter;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

final class FilterState {

    private static final Map<PickerType, FilterState> BY_PICKER = new EnumMap<>(PickerType.class);

    private final PickerType pickerType;
    private final Set<DamageFilter> hiddenDamage = EnumSet.noneOf(DamageFilter.class);
    private final Map<WeaponTrait, TraitChoice> traitChoices = new EnumMap<>(WeaponTrait.class);
    private final Map<FilterStat, float[]> statBounds = new EnumMap<>(FilterStat.class);
    private String searchText = "";
    private FilterStat sliderStat;
    private SortKey sortKey;
    private boolean sortDescending;
    private int revision;

    FilterState(PickerType pickerType) {
        this.pickerType = pickerType;
        reset();
    }

    static FilterState of(PickerType pickerType) {
        return BY_PICKER.computeIfAbsent(pickerType, FilterState::new);
    }

    void reset() {
        hiddenDamage.clear();
        traitChoices.clear();
        statBounds.clear();
        for (FilterStat stat : pickerType.sliderStats()) {
            statBounds.put(stat, new float[]{stat.min(), stat.max()});
        }
        searchText = "";
        sliderStat = pickerType.sliderStats().get(0);
        SortKey defaultSort = PickerFilterSettings.defaultSort();
        sortKey = defaultSort;
        sortDescending = defaultSort.descendingFirst();
        revision++;
    }

    PickerType pickerType() {
        return pickerType;
    }

    int revision() {
        return revision;
    }

    boolean isDefault() {
        if (!hiddenDamage.isEmpty() || !traitChoices.isEmpty() || !searchText.isEmpty()) {
            return false;
        }
        for (Map.Entry<FilterStat, float[]> bounds : statBounds.entrySet()) {
            if (bounds.getValue()[0] > bounds.getKey().min() || bounds.getValue()[1] < bounds.getKey().max()) {
                return false;
            }
        }
        return true;
    }

    boolean shows(DamageFilter filter) {
        return !hiddenDamage.contains(filter);
    }

    void toggle(DamageFilter filter) {
        if (!hiddenDamage.remove(filter)) {
            hiddenDamage.add(filter);
        }
        revision++;
    }

    TraitChoice choice(WeaponTrait trait) {
        return traitChoices.getOrDefault(trait, TraitChoice.ANY);
    }

    void click(WeaponTrait trait, boolean withTraitSide) {
        TraitChoice next = choice(trait).afterClicking(withTraitSide);
        if (next == TraitChoice.ANY) {
            traitChoices.remove(trait);
        } else {
            traitChoices.put(trait, next);
        }
        revision++;
    }

    String searchText() {
        return searchText;
    }

    void search(String text) {
        if (!searchText.equals(text)) {
            searchText = text;
            revision++;
        }
    }

    FilterStat sliderStat() {
        return sliderStat;
    }

    void showNextSliderStat() {
        int next = (pickerType.sliderStats().indexOf(sliderStat) + 1) % pickerType.sliderStats().size();
        sliderStat = pickerType.sliderStats().get(next);
        revision++;
    }

    float lower(FilterStat stat) {
        return statBounds.get(stat)[0];
    }

    float upper(FilterStat stat) {
        return statBounds.get(stat)[1];
    }

    boolean limits(FilterStat stat) {
        return lower(stat) > stat.min() || upper(stat) < stat.max();
    }

    void bound(FilterStat stat, float lower, float upper) {
        float[] bounds = statBounds.get(stat);
        if (bounds[0] != lower || bounds[1] != upper) {
            bounds[0] = lower;
            bounds[1] = upper;
            revision++;
        }
    }

    SortKey sortKey() {
        return sortKey;
    }

    boolean sortDescending() {
        return sortDescending;
    }

    void sortBy(SortKey key) {
        if (sortKey == key) {
            sortDescending = !sortDescending;
        } else {
            sortKey = key;
            sortDescending = key.descendingFirst();
        }
        revision++;
    }

    boolean shows(PickerEntry entry, SearchMode searchMode) {
        if (!showsAnyDamage(entry)) {
            return false;
        }
        for (WeaponTrait trait : pickerType.traits()) {
            if (!choice(trait).shows(entry.has(trait))) {
                return false;
            }
        }
        for (FilterStat stat : pickerType.sliderStats()) {
            if (limits(stat) && stat.excludes(entry.stat(stat), lower(stat), upper(stat))) {
                return false;
            }
        }
        return !searchMode.filters() || NameMatch.matches(searchText, entry.name(), entry.designNames());
    }

    private boolean showsAnyDamage(PickerEntry entry) {
        Set<DamageFilter> dealt = entry.dealt();
        if (dealt.isEmpty() || hiddenDamage.isEmpty()) {
            return true;
        }
        for (DamageFilter filter : dealt) {
            if (shows(filter)) {
                return true;
            }
        }
        return false;
    }
}
