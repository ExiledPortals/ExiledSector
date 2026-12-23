package exiledsector.ui.refit.filter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterStatTest {

    @Test
    void limitsAtTheEndsOfTheScaleExcludeNothing() {
        assertFalse(FilterStat.DPS.excludes(5000f, FilterStat.DPS.min(), FilterStat.DPS.max()));
    }

    @Test
    void aRaisedLowerLimitExcludesWhatFallsShort() {
        assertTrue(FilterStat.DPS.excludes(150f, 200f, FilterStat.DPS.max()));
        assertFalse(FilterStat.DPS.excludes(250f, 200f, FilterStat.DPS.max()));
    }

    @Test
    void efficiencyShowsOneDecimalAndBigValuesShorten() {
        assertEquals("1.5", FilterStat.EFFICIENCY.format(1.5f));
        assertEquals("12K", FilterStat.WING_RANGE.format(12000f));
        assertEquals("700", FilterStat.RANGE.format(700f));
    }

    @Test
    void ticksSpanTheScale() {
        assertEquals(15, FilterStat.RANGE.tickCount());
        assertEquals(1500f, FilterStat.RANGE.tickValue(15));
        assertEquals(5, FilterStat.WING_SIZE.tickCount());
    }
}
