package exiledsector.ui.chart;

import exiledsector.MockSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.charts.atlas.AtlasNames;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.loot.ChartLootTotals;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemData;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.items.starchart.StarChart;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.ui.socket.AtlasAnomalyPanel.Entry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartInfoTextTest {

    private static final String RUN_ID = "infoRun";

    private MockSector mockSector;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        mockSector = new MockSector();
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
        StarChartFixtures.clear();
    }

    private static ChartRun run(List<String> anomalies) {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(7, "hegemony", "boss", ChartBossType.FLEET, 4, 6, anomalies));
        return run;
    }

    @Test
    void anomaliesAreListedInRunOrderUnderTheirAtlasNames() {
        ChartRun run = run(List.of("magnetic_storm", "black_hole"));

        List<String> titles = ChartInfoText.anomalies(run).stream().map(Entry::title).toList();

        assertEquals(List.of(AtlasNames.anomaly("magnetic_storm"), AtlasNames.anomaly("black_hole")), titles);
    }

    @Test
    void theKeyChangesForOtherAnomaliesOrOnceTheObjectiveIsDecided() {
        ChartRun run = run(List.of("magnetic_storm"));
        ChartInfoText.Key key = ChartInfoText.Key.of(run);

        assertTrue(key.matches(run));
        assertFalse(key.matches(run(List.of("black_hole"))));
        run.markObjectiveComplete();
        assertFalse(key.matches(run));
    }

    @Test
    void theKeyChangesOnceSettlingDustGathersAndTheRewardsMove() {
        ChartRun run = run(List.of("dense_nebula"));
        run.recordAtlasTreeLines(List.of(new AppliedEffect(ChartModifier.CHART_SETTLING_DUST_QUANTITY_PERCENT, 5f)));
        ChartInfoText.Key key = ChartInfoText.Key.of(run);

        assertTrue(key.matches(run));
        AnomalyState.of(run, "settling_dust").put("stacks", 1);
        assertFalse(key.matches(run));
        assertTrue(ChartInfoText.Key.of(run).matches(run));
    }

    @Test
    void theObjectiveNamesTheBossAndShowsItsDescriptionUntilItIsComplete() {
        ChartRun run = run(List.of());

        ChartInfoText.Objective objective = ChartInfoText.objective(run);

        assertEquals(Translation.gameText("chart.objective.boss.name"), objective.name());
        assertEquals(Translation.gameText("chart.objective.boss.fleet.description"), objective.body().plain());
        run.markObjectiveComplete();
        assertTrue(ChartInfoText.objective(run).body().plain().endsWith(Translation.gameText("chart.intel.complete")));
    }

    @Test
    void theObjectiveHasNoStatusUntilCompleteThenAGreenOne() {
        ChartRun run = run(List.of());
        String complete = Translation.gameText("chart.intel.complete");

        StyledText pending = ChartInfoText.objective(run).body();
        run.markObjectiveComplete();
        StyledText done = ChartInfoText.objective(run).body();

        assertEquals(List.of(), pending.spans());
        assertEquals(List.of(new StyledText.Span(done.plain().length() - complete.length(), done.plain().length(), Style.GOOD)), done.spans());
    }

    @Test
    void aRunWithoutABossHasNoObjective() {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(7, "hegemony", null, 4, 6));

        assertNull(ChartInfoText.objective(run));
    }

    @Test
    void theChartsNameRewardsAndModifiersComeFromTheRunsChart() {
        StarChart chart = StarChartFixtures.fullChart(StarChartFixtures.TEST_FIXED, 9L, 6);
        ChartRun run = run(List.of());
        run.recordChart(ItemData.of(chart).encode());

        ChartInfoText.Content content = ChartInfoText.of(run);

        List<StyledText> modifiers = new ArrayList<>(chart.implicitLines(false));
        modifiers.addAll(chart.effectLines());
        assertEquals(chart.displayName().title(), content.chartName().title());
        assertEquals(modifiers, content.modifierLines().stream().map(SlottedLine::text).toList());
        assertFalse(content.modifierLines().isEmpty());
        assertEquals(ChartLootTotals.lines(ChartRunEffects.contextOf(run)), content.rewardLines());
    }

    @Test
    void aRunWithoutAChartHasNoNameRewardsOrModifiers() {
        ChartInfoText.Content content = ChartInfoText.of(run(List.of()));

        assertNull(content.chartName());
        assertTrue(content.rewardLines().isEmpty());
        assertTrue(content.modifierLines().isEmpty());
    }
}
