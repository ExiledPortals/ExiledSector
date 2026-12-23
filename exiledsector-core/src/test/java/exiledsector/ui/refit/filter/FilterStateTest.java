package exiledsector.ui.refit.filter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterStateTest {

    private final FilterState weapons = new FilterState(PickerType.WEAPONS);

    @Test
    void everythingShowsUntilAFilterIsSet() {
        TestEntry autocannon = TestEntry.named("Light Autocannon").dealing(DamageFilter.KINETIC);

        assertTrue(weapons.isDefault());
        assertTrue(weapons.shows(autocannon, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void aWeaponHidesOnlyWhenEveryDamageTypeItDealsIsHidden() {
        TestEntry ionCannon = TestEntry.named("Ion Cannon").dealing(DamageFilter.ENERGY, DamageFilter.EMP);

        weapons.toggle(DamageFilter.ENERGY);
        assertTrue(weapons.shows(ionCannon, SearchMode.SORT_AND_FILTER));

        weapons.toggle(DamageFilter.EMP);
        assertFalse(weapons.shows(ionCannon, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void leavingOnlyEmpShownListsTheEmpWeapons() {
        TestEntry ionCannon = TestEntry.named("Ion Cannon").dealing(DamageFilter.ENERGY, DamageFilter.EMP);
        TestEntry pulseLaser = TestEntry.named("Pulse Laser").dealing(DamageFilter.ENERGY);
        for (DamageFilter filter : DamageFilter.values()) {
            if (filter != DamageFilter.EMP) {
                weapons.toggle(filter);
            }
        }

        assertTrue(weapons.shows(ionCannon, SearchMode.SORT_AND_FILTER));
        assertFalse(weapons.shows(pulseLaser, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void aTraitChoiceKeepsOnlyOneSide() {
        TestEntry tachyonLance = TestEntry.named("Tachyon Lance").with(WeaponTrait.BEAM);
        TestEntry heavyMauler = TestEntry.named("Heavy Mauler");

        weapons.click(WeaponTrait.BEAM, false);

        assertTrue(weapons.shows(tachyonLance, SearchMode.SORT_AND_FILTER));
        assertFalse(weapons.shows(heavyMauler, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void theTopOfAStatScaleIsNoLimit() {
        TestEntry longRange = TestEntry.named("Gauss Cannon").stat(FilterStat.RANGE, 2000f);
        TestEntry shortRange = TestEntry.named("Light Needler").stat(FilterStat.RANGE, 500f);

        weapons.bound(FilterStat.RANGE, 600f, FilterStat.RANGE.max());

        assertTrue(weapons.shows(longRange, SearchMode.SORT_AND_FILTER));
        assertFalse(weapons.shows(shortRange, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void aLoweredTopHidesWhatGoesPastIt() {
        TestEntry longRange = TestEntry.named("Gauss Cannon").stat(FilterStat.RANGE, 2000f);

        weapons.bound(FilterStat.RANGE, FilterStat.RANGE.min(), 1400f);

        assertFalse(weapons.shows(longRange, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void theSearchHidesOnlyWhenItFilters() {
        TestEntry autocannon = TestEntry.named("Light Autocannon", "Low Tech");
        weapons.search("needler");

        assertFalse(weapons.shows(autocannon, SearchMode.FILTER));
        assertTrue(weapons.shows(autocannon, SearchMode.SORT));
    }

    @Test
    void theSearchMatchesTheMaker() {
        TestEntry autocannon = TestEntry.named("Light Autocannon", "Low Tech");
        weapons.search("low tech");

        assertTrue(weapons.shows(autocannon, SearchMode.FILTER));
    }

    @Test
    void everyChangeMovesTheRevisionAndResetClearsIt() {
        int before = weapons.revision();
        weapons.toggle(DamageFilter.KINETIC);
        weapons.sortBy(SortKey.NAME);
        assertNotEquals(before, weapons.revision());

        weapons.reset();

        assertTrue(weapons.isDefault());
        assertEquals(SortKey.OP, weapons.sortKey());
        assertTrue(weapons.sortDescending());
    }

    @Test
    void clickingTheActiveSortKeyReversesIt() {
        weapons.sortBy(SortKey.NAME);
        assertFalse(weapons.sortDescending());

        weapons.sortBy(SortKey.NAME);

        assertTrue(weapons.sortDescending());
    }

    @Test
    void theSliderCyclesThroughThePickersStats() {
        FilterState wings = new FilterState(PickerType.FIGHTERS);

        assertEquals(FilterStat.WING_RANGE, wings.sliderStat());
        wings.showNextSliderStat();
        wings.showNextSliderStat();
        wings.showNextSliderStat();

        assertEquals(FilterStat.WING_RANGE, wings.sliderStat());
    }
}
