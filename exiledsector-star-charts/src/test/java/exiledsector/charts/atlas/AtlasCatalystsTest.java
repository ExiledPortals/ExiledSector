package exiledsector.charts.atlas;

import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.hypershunt.CoronalHypershunt;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasCatalystsTest {

    private static final String FACILITY_SURVEY = "exiledSector_facility_survey";
    private static final String HYPERSHUNT_SURVEY = "exiledSector_hypershunt_survey";
    private static final String SHATTERED_TERMINUS = "exiledSector_shattered_terminus";
    private static final Runnable NO_SETUP = () -> {
    };

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        ChartTables.loadAnomalies();
    }

    @Test
    void aStarCatalystNeedsAStarAnomalyAndNeverDrops() throws Exception {
        JSONArray rows = new JSONArray()
                .put(new JSONObject().put("id", "test_not_star").put("anomaly", "spatial_breach").put("family", "terminus").put("effect", "star"))
                .put(new JSONObject().put("id", "test_star").put("anomaly", CoronalHypershunt.ANOMALY_ID).put("family", "survey").put("effect", "star")
                        .put("weight", 1));

        List<String> problems = AtlasCatalysts.register(rows);

        assertEquals(List.of("test_not_star skipped: anomaly 'spatial_breach' does not replace the star",
                "test_star weight = '1.0 (a star catalyst never drops)'"), problems);
        assertEquals(0f, AtlasCatalysts.byItemId("test_star").weight());
        assertNull(AtlasCatalysts.byItemId("test_not_star"));
    }

    static Stream<Arguments> rejectedRows() throws Exception {
        Runnable iconlessBreach = () -> ChartTables.useAnomalies(List.of(
                new ChartAnomalies.Definition("spatial_breach", 1f, 1, 15, "", "", true, Set.of(), false, List.of(), Set.of(), 0f)));
        return Stream.of(
                Arguments.of("unknown family", NO_SETUP,
                        new JSONArray().put(new JSONObject().put("id", "test_catalyst").put("anomaly", "spatial_breach").put("family", "relic")),
                        List.of("test_catalyst skipped: family 'relic' is not terminus, survey or orders")),
                Arguments.of("anomaly without an icon", iconlessBreach,
                        new JSONArray().put(new JSONObject().put("id", "test_catalyst").put("anomaly", "spatial_breach").put("family", "terminus")),
                        List.of("test_catalyst skipped: anomaly 'spatial_breach' has no icon")),
                Arguments.of("unknown effect", NO_SETUP,
                        new JSONArray()
                                .put(new JSONObject().put("id", "test_unknown").put("anomaly", "spatial_breach").put("family", "terminus").put("effect", "teleport"))
                                .put(new JSONObject().put("id", "test_retired").put("family", "orders").put("effect", "redeploy").put("icon", "graphics/test.png")),
                        List.of("test_unknown skipped: effect 'teleport' is not anomaly or star",
                                "test_retired skipped: effect 'redeploy' is not anomaly or star")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedRows")
    void aBadRowIsSkippedAndReported(String name, Runnable setup, JSONArray rows, List<String> expectedProblems) throws Exception {
        setup.run();

        assertEquals(expectedProblems, AtlasCatalysts.register(rows));
        assertTrue(AtlasCatalysts.all().isEmpty());
    }
}
