package exiledsector.charts;

import exiledsector.items.starchart.StarChart;
import exiledsector.items.modifier.TierRange;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarChartSettingsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private void configure(StarChartSettings.WormholeEntries setting, Integer entries) {
        game.luna().set(setting.fieldId(), entries);
    }

    private static int defaultEntries(int groupIndex) {
        return StarChartSettings.ENTRIES.get(groupIndex).defaultEntries();
    }

    @Test
    void starChartsAreOnUnlessSwitchedOff() {
        StarChartSettings.reloadSettings();
        assertTrue(StarChartSettings.enabled());

        game.luna().set(StarChartSettings.ENABLED_FIELD_ID, false);
        StarChartSettings.reloadSettings();
        assertFalse(StarChartSettings.enabled());
    }

    @Test
    void eachTierGroupHasItsOwnEntriesDefaultingToItsGroupsDefault() {
        int low = defaultEntries(0);
        int mid = defaultEntries(1);
        int high = defaultEntries(2);
        assertEquals(low, StarChartSettings.wormholeEntries(1));
        assertEquals(low, StarChartSettings.wormholeEntries(5));
        assertEquals(mid, StarChartSettings.wormholeEntries(6));
        assertEquals(mid, StarChartSettings.wormholeEntries(10));
        assertEquals(high, StarChartSettings.wormholeEntries(11));
        assertEquals(high, StarChartSettings.wormholeEntries(StarChart.HIGHEST_TIER));
        assertEquals(low, StarChartSettings.wormholeEntries(TierRange.NO_TIER), "a tierless open counts as the lowest tier");
    }

    @Test
    void readsTheConfiguredEntriesOfTheChartsGroup() {
        configure(StarChartSettings.entriesFor(7), 4);

        assertEquals(4, StarChartSettings.wormholeEntries(7));
        assertEquals(defaultEntries(0), StarChartSettings.wormholeEntries(2));
    }

    @Test
    void keepsTheEntriesInsideTheSettingsRange() {
        StarChartSettings.WormholeEntries high = StarChartSettings.entriesFor(12);
        configure(high, 0);
        assertEquals(StarChartSettings.MIN_ENTRIES, StarChartSettings.wormholeEntries(12));

        configure(high, 99);
        assertEquals(StarChartSettings.MAX_ENTRIES, StarChartSettings.wormholeEntries(12));
    }

    @Test
    void readsTheFleetLimitWithinItsRangeAndDefaultsToItsDefault() {
        assertEquals(StarChartSettings.DEFAULT_FLEET_LIMIT, StarChartSettings.fleetLimit());

        game.luna().set(StarChartSettings.FLEET_LIMIT_FIELD_ID, 4);
        assertEquals(4, StarChartSettings.fleetLimit());

        game.luna().set(StarChartSettings.FLEET_LIMIT_FIELD_ID, 0);
        assertEquals(StarChartSettings.MIN_FLEET_LIMIT, StarChartSettings.fleetLimit());

        game.luna().set(StarChartSettings.FLEET_LIMIT_FIELD_ID, 99);
        assertEquals(StarChartSettings.MAX_FLEET_LIMIT, StarChartSettings.fleetLimit());
    }

    @Test
    void showsTheDebugToolsOnlyWhenTheirSwitchIsOn() {
        assertFalse(StarChartSettings.debugTools());

        game.luna().set(StarChartSettings.DEBUG_TOOLS_FIELD_ID, true);
        assertTrue(StarChartSettings.debugTools());
    }
}
