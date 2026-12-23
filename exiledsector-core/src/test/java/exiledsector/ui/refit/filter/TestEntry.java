package exiledsector.ui.refit.filter;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TestEntry implements PickerEntry {

    private final String entryName;
    private final List<String> designNames;
    private final Set<DamageFilter> dealtDamage = EnumSet.noneOf(DamageFilter.class);
    private final Set<WeaponTrait> traits = EnumSet.noneOf(WeaponTrait.class);
    private final Map<FilterStat, Float> stats = new EnumMap<>(FilterStat.class);
    private final Map<SortKey, Float> sortValues = new EnumMap<>(SortKey.class);

    private TestEntry(String entryName, List<String> designNames) {
        this.entryName = entryName;
        this.designNames = designNames;
    }

    static TestEntry named(String entryName, String... designNames) {
        return new TestEntry(entryName, List.of(designNames));
    }

    TestEntry dealing(DamageFilter... filters) {
        dealtDamage.addAll(List.of(filters));
        return this;
    }

    TestEntry with(WeaponTrait trait) {
        traits.add(trait);
        return this;
    }

    TestEntry stat(FilterStat stat, float value) {
        stats.put(stat, value);
        return this;
    }

    TestEntry sortValue(SortKey key, float value) {
        sortValues.put(key, value);
        return this;
    }

    @Override
    public String name() {
        return entryName;
    }

    @Override
    public List<String> designNames() {
        return designNames;
    }

    @Override
    public Set<DamageFilter> dealt() {
        return dealtDamage;
    }

    @Override
    public boolean has(WeaponTrait trait) {
        return traits.contains(trait);
    }

    @Override
    public float stat(FilterStat stat) {
        return stats.getOrDefault(stat, 0f);
    }

    @Override
    public float sortValue(SortKey key) {
        return sortValues.getOrDefault(key, 0f);
    }
}
