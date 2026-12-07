package exiledsector.charts.content;

import com.fs.starfarer.api.Global;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.content.ChartContentPlan.PlannedPoi;
import exiledsector.compat.IndustrialEvolutionCompat;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartPoiModRequirementTest {

    private static final String ARSENAL_ID = "arsenal_station";
    private static final String DERELICTS_FIELD_ID = "IndEvo_Enable_Derelicts";
    private static final String DERELICT_STATIONS_FIELD_ID = "IndEvo_enable_derelict_stations";
    private static final int HIGHEST_TIER = ChartTiers.HIGHEST_DROP_TIER;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        ChartTables.loadShipped();
        game.settings();
    }

    private void configure(boolean indEvoEnabled, Boolean derelicts, Boolean derelictStations) {
        if (indEvoEnabled) {
            game.enableMods(IndustrialEvolutionCompat.MOD_ID);
        }
        game.luna().set(IndustrialEvolutionCompat.MOD_ID, DERELICTS_FIELD_ID, derelicts);
        game.luna().set(IndustrialEvolutionCompat.MOD_ID, DERELICT_STATIONS_FIELD_ID, derelictStations);
    }

    private static ChartPoi arsenal() {
        return ChartPois.all().stream().filter(poi -> poi.id().equals(ARSENAL_ID)).findFirst().orElseThrow();
    }

    private static boolean eligible() {
        return ChartPois.lootAt(ChartPois.all(), HIGHEST_TIER).contains(arsenal());
    }

    private static boolean plannedInAnyOf(int seeds) {
        ChartTier stationsOnly = new ChartTier(HIGHEST_TIER, 100f, 2, 2, 0, 0, 50f, 100, 100, 0f, 0f, 70f, 0f, false, 0f);
        for (long seed = 0; seed < seeds; seed++) {
            List<PlannedPoi> planned = ChartContentPlanner.spendLoot(stationsOnly, ChartPois.all(), new Random(seed));
            if (planned.stream().anyMatch(poi -> poi.poi().id().equals(ARSENAL_ID))) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theArsenalRowNeedsIndustrialEvolution() {
        ChartPoi arsenal = arsenal();

        assertEquals(IndustrialEvolutionCompat.MOD_ID, arsenal.requiredMod());
        assertEquals("IndEvo_arsenalStation", arsenal.entityType());
        assertEquals("IndEvo_arsenalStation", arsenal.specForSalvage());
        assertEquals(ChartPoi.Kind.STATION, arsenal.kind());
        assertTrue(ChartPois.all().stream().filter(poi -> !poi.id().equals(ARSENAL_ID) && poi.biomes().isEmpty())
                .allMatch(poi -> poi.requiredMod().isEmpty()));
    }

    static Stream<Arguments> industrialEvolutionSettings() {
        return Stream.of(
                Arguments.of("without Industrial Evolution", false, true, true, false),
                Arguments.of("Industrial Evolution turns derelicts off", true, false, true, false),
                Arguments.of("Industrial Evolution turns derelict stations off", true, true, false, false),
                Arguments.of("both settings on", true, true, true, true),
                Arguments.of("unset settings count as on", true, null, null, true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("industrialEvolutionSettings")
    void theArsenalIsOnlyEligibleWithIndustrialEvolutionAndItsDerelictStations(String label, boolean indEvoEnabled, Boolean derelicts,
                                                                               Boolean derelictStations, boolean eligible) {
        configure(indEvoEnabled, derelicts, derelictStations);

        assertEquals(eligible, eligible());
    }

    @Test
    void theArsenalIsPlannedOnlyWhileItIsEligible() {
        configure(true, false, true);
        assertFalse(plannedInAnyOf(200));

        game.luna().set(IndustrialEvolutionCompat.MOD_ID, DERELICTS_FIELD_ID, true);
        assertTrue(plannedInAnyOf(200));
    }

    @Test
    void rowsWithoutARequiredModIgnoreTheModManager() {
        configure(false, false, false);

        List<ChartPoi> eligible = ChartPois.lootAt(ChartPois.all(), HIGHEST_TIER);
        assertEquals(ChartPois.all().stream().filter(poi -> poi.requiredMod().isEmpty() && poi.allowedAt(HIGHEST_TIER)).count(), eligible.size());
    }

    @Test
    void theArsenalIsSkippedWhenTheGameSettingsAreMissing() {
        game.global().when(Global::getSettings).thenReturn(null);

        assertFalse(eligible());
    }
}
