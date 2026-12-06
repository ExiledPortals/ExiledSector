package exiledsector.charts.anomaly;

import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.anomaly.convoy.SupplyConvoy;
import exiledsector.charts.anomaly.debris.AnomalousDebris;
import exiledsector.charts.anomaly.excavation.ExcavationSites;
import exiledsector.charts.anomaly.facility.PreCollapseFacility;
import exiledsector.charts.atlas.AtlasRunNode;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.loot.DropType;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ChartAnomaliesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    public static final class PlacesNothing implements ContentPlacer {

        public final List<AnomalyContentSite> sites = new ArrayList<>();

        @Override
        public String id() {
            return SpatialBreach.ANOMALY_ID;
        }

        @Override
        public void generate(AnomalyContentSite site) {
            sites.add(site);
        }
    }

    private static ChartAnomalies.Definition definition(String id, int minTier, int maxTier, String requiredMod, Set<String> excludes) {
        ChartAnomaly anomaly = ChartAnomalies.byId(id);
        return new ChartAnomalies.Definition(id, 1f, minTier, maxTier, requiredMod, "", true, excludes, anomaly instanceof StarRule, List.of(), Set.of(), 0f);
    }

    public static ChartAnomalies.Definition definition(String id) {
        return definition(id, 1, 15, "", Set.of());
    }

    private static void useTestAnomaly(String requiredMod) {
        ChartTables.useAnomalies(List.of(definition(SpatialBreach.ANOMALY_ID, 1, 15, requiredMod, Set.of())));
    }

    @Test
    void theShippedTableParsesWithoutProblemsAndListsEveryAnomaly() throws Exception {
        assertEquals(List.of(), ChartAnomalies.register(ChartTables.csvRows(ChartAnomalies.PATH)));

        for (ChartAnomaly anomaly : ChartAnomalies.BUILT_IN) {
            ChartAnomalies.Definition definition = ChartAnomalies.definition(anomaly.id());
            assertNotNull(definition, anomaly.id());
            assertEquals(anomaly instanceof StarRule, definition.replacesStar(), anomaly.id());
        }
        assertTrue(ChartAnomalies.definition(SpatialBreach.ANOMALY_ID).insertable());
        assertFalse(ChartAnomalies.definition("black_hole").insertable());
        assertEquals(1, ChartAnomalies.definition(MagneticStorm.ANOMALY_ID).effects().size());
        assertTrue(ChartAnomalies.definition(DenseNebula.ANOMALY_ID).effects().isEmpty());
        assertEquals(List.of(), ChartAnomalies.definition(StellarFlares.ANOMALY_ID).effects());
    }

    @Test
    void anAnomalysEffectsSkipUnknownLines() throws Exception {
        List<String> problems = ChartAnomalies.register(new JSONArray().put(new JSONObject().put("id", MagneticStorm.ANOMALY_ID)
                .put("effects", "CHART_CRAFTING_ITEM_PERCENT:20; CHART_BREACH_CHANCE:100; NOT_AN_EFFECT:5")));

        assertEquals(2, problems.size());
        assertEquals(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 20f)),
                ChartAnomalies.definition(MagneticStorm.ANOMALY_ID).effects());
    }

    @Test
    void theRunsAnomaliesAddTheirEffectsToTheContextOnTopOfTheChart() {
        ChartTables.useAnomalies(List.of(
                new ChartAnomalies.Definition(MagneticStorm.ANOMALY_ID, 1f, 1, 15, "", "", false, Set.of(), false,
                        List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 50f)), Set.of(), 0f),
                new ChartAnomalies.Definition(SpatialBreach.ANOMALY_ID, 1f, 1, 15, "", "", false, Set.of(), false,
                        List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_FEEDSTOCK_PERCENT, 30f)), Set.of(), 0f),
                definition(AnomalousDebris.ANOMALY_ID)));
        ChartGenContext chart = ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 20f)))
                .withAnomalies(List.of(AnomalousDebris.ANOMALY_ID));

        ChartGenContext context = chart.withAnomalyEffects(List.of(MagneticStorm.ANOMALY_ID, SpatialBreach.ANOMALY_ID, AnomalousDebris.ANOMALY_ID));

        assertEquals(70f, context.dropPercent(DropType.CRAFTING_ITEM), 0.001f);
        assertEquals(30f, context.dropPercent(DropType.FEEDSTOCK), 0.001f);
        assertEquals(List.of(AnomalousDebris.ANOMALY_ID), context.forcedAnomalies());
        assertSame(chart, chart.withAnomalyEffects(List.of(AnomalousDebris.ANOMALY_ID)));
        assertSame(chart, chart.withAnomalyEffects(null));
    }

    @Test
    void unknownRowsAreSkippedAndBadInsertableOrExcludesAreReported() throws Exception {
        List<String> problems = ChartAnomalies.register(new JSONArray()
                .put(new JSONObject().put("id", "ion_storm"))
                .put(new JSONObject().put("id", "black_hole").put("insertable", "yes"))
                .put(new JSONObject().put("id", "spatial_breach").put("insertable", "yes").put("excludes", "magnetic_storm; ion_storm; spatial_breach")));

        assertEquals(4, problems.size());
        assertNull(ChartAnomalies.definition("ion_storm"));
        assertFalse(ChartAnomalies.definition("black_hole").insertable());
        assertEquals(Set.of("magnetic_storm"), ChartAnomalies.definition("spatial_breach").excludes());
    }

    @Test
    void anomaliesThatReplaceTheStarOrArePlacedPerBiomeNeverRollWhenAChartOpens() throws Exception {
        List<String> problems = ChartAnomalies.register(new JSONArray()
                .put(new JSONObject().put("id", "black_hole").put("opening_chance", "0.08"))
                .put(new JSONObject().put("id", "remnant_nexus_station").put("biomes", "remnant_expanse").put("opening_chance", "0.08"))
                .put(new JSONObject().put("id", SpatialBreach.ANOMALY_ID).put("opening_chance", "0.08"))
                .put(new JSONObject().put("id", AnomalousDebris.ANOMALY_ID)));

        assertEquals(2, problems.size());
        assertFalse(ChartAnomalies.definition("black_hole").rollsOnOpening());
        assertFalse(ChartAnomalies.definition("remnant_nexus_station").rollsOnOpening());
        assertEquals(0.08f, ChartAnomalies.definition(SpatialBreach.ANOMALY_ID).openingChance(), 1e-6f);
        assertFalse(ChartAnomalies.definition(AnomalousDebris.ANOMALY_ID).rollsOnOpening());
    }

    @Test
    void starAnomaliesConflictWithEachOtherAndExcludesWorkBothWays() {
        ChartTables.useAnomalies(List.of(definition("black_hole"), definition("dense_nebula"),
                definition(SpatialBreach.ANOMALY_ID, 1, 15, "", Set.of(MagneticStorm.ANOMALY_ID)), definition(MagneticStorm.ANOMALY_ID), definition(AnomalousDebris.ANOMALY_ID)));

        assertTrue(ChartAnomalies.conflicts("black_hole", "dense_nebula"));
        assertTrue(ChartAnomalies.conflicts(SpatialBreach.ANOMALY_ID, MagneticStorm.ANOMALY_ID));
        assertTrue(ChartAnomalies.conflicts(MagneticStorm.ANOMALY_ID, SpatialBreach.ANOMALY_ID));
        assertFalse(ChartAnomalies.conflicts(SpatialBreach.ANOMALY_ID, AnomalousDebris.ANOMALY_ID));
        assertFalse(ChartAnomalies.conflicts("black_hole", AnomalousDebris.ANOMALY_ID));
        assertFalse(ChartAnomalies.accepts(List.of("black_hole"), "dense_nebula"));
        assertFalse(ChartAnomalies.accepts(List.of("black_hole"), "black_hole"));
        assertTrue(ChartAnomalies.accepts(List.of("black_hole"), AnomalousDebris.ANOMALY_ID));
    }

    @Test
    void withoutAtlasAnomaliesNothingIsPlannedWhateverTheChartCarries() {
        useTestAnomaly("");
        ChartGenContext chart = ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_BREACH_GROWTH_PERCENT, 50f),
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, 20f)));

        assertEquals(List.of(), ChartAnomalies.planned(chart));
        assertEquals(List.of(), ChartAnomalies.planned(ChartGenContext.none()));
        assertEquals(List.of(), ChartAnomalies.planned(null));
        assertEquals(List.of(SpatialBreach.ANOMALY_ID), ChartAnomalies.planned(chart.withAnomalies(List.of(SpatialBreach.ANOMALY_ID))));
    }

    @Test
    void anAnomalyWithNoTableRowOrWithoutItsModIsNeverPlanned() {
        assertEquals(List.of(), ChartAnomalies.planned(ChartGenContext.none().withAnomalies(List.of(SpatialBreach.ANOMALY_ID))));

        useTestAnomaly("some_missing_mod");
        assertEquals(List.of(), ChartAnomalies.planned(ChartGenContext.none().withAnomalies(List.of(SpatialBreach.ANOMALY_ID))));
    }

    @Test
    void forcedAnomaliesKeepTheirOrderIgnoreTheTierRangeAndDropConflicts() {
        ChartTables.useAnomalies(List.of(definition("black_hole", 10, 15, "", Set.of()), definition("dense_nebula"),
                definition(MagneticStorm.ANOMALY_ID, 1, 15, "", Set.of(AnomalousDebris.ANOMALY_ID)), definition(AnomalousDebris.ANOMALY_ID)));
        ChartGenContext context = ChartGenContext.none().withAnomalies(List.of("black_hole", "dense_nebula", MagneticStorm.ANOMALY_ID, AnomalousDebris.ANOMALY_ID));

        assertEquals(List.of("black_hole", MagneticStorm.ANOMALY_ID), ChartAnomalies.planned(context));
        assertSame(StarAnomalies.BLACK_HOLE, ChartAnomalies.starOf(ChartAnomalies.planned(context)));
    }

    @Test
    void theAtlasNodesAnomaliesArriveAsForcedAnomalies() {
        ChartTables.useAnomalies(List.of(definition(SpatialBreach.ANOMALY_ID), definition(AnomalousDebris.ANOMALY_ID)));
        AtlasRunNode node = new AtlasRunNode(7L, "pirates", List.of(), List.of(AnomalousDebris.ANOMALY_ID, SpatialBreach.ANOMALY_ID));

        ChartGenContext context = ChartGenContext.none().withAtlasNode(node);

        assertEquals(List.of(AnomalousDebris.ANOMALY_ID, SpatialBreach.ANOMALY_ID), context.forcedAnomalies());
        assertEquals(List.of(AnomalousDebris.ANOMALY_ID, SpatialBreach.ANOMALY_ID), ChartAnomalies.planned(context));
    }

    @Test
    void breachTuningLinesReachTheContext() {
        ChartGenContext context = ChartGenContext.of(List.of(
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_BREACH_GROWTH_PERCENT, 40f),
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_BREACH_CACHE_PERCENT, 50f),
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_BREACH_CACHE_ITEM_PERCENT, 25f)));

        assertEquals(1.4f, context.anomalyMult(SpatialBreach.GROWTH_KEY), 0.001f);
        assertEquals(1.5f, context.anomalyMult(SpatialBreach.CACHE_KEY), 0.001f);
        assertEquals(1.25f, context.anomalyMult(SpatialBreach.CACHE_ITEM_KEY), 0.001f);
        assertEquals(1f, ChartGenContext.none().anomalyMult(SpatialBreach.GROWTH_KEY));
    }

    @Test
    void sharedPlanetsHandOnInRegistryOrderFromExcavationToConvoyToFacility() {
        List<ChartAnomaly> order = ChartAnomalies.all();
        assertTrue(order.indexOf(ExcavationSites.INSTANCE) < order.indexOf(SupplyConvoy.INSTANCE));
        assertTrue(order.indexOf(SupplyConvoy.INSTANCE) < order.indexOf(PreCollapseFacility.INSTANCE));
    }
}
