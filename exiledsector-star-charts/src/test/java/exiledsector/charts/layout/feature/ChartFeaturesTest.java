package exiledsector.charts.layout.feature;

import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ChartFeaturesTest {

    @Test
    void theShippedFeatureTableListsEveryBuiltFeature() throws Exception {
        ChartTables.loadFeatures();

        for (ChartFeature feature : ChartFeatures.BUILT_IN) {
            assertNotNull(ChartFeatures.byId(feature.id()), feature.id());
        }
    }

    @Test
    void aFeatureIsOnlyUsedWhileItHasARowAndRowsWithoutAClassAreSkipped() throws Exception {
        TestCsv.load("id", ChartFeatures.PATH, new JSONArray().put(new JSONObject().put("id", "crystal_spire")), ChartFeatures::load);

        assertNull(ChartFeatures.byId(RingedGiant.FEATURE_ID));
        TestCsv.load("id", ChartFeatures.PATH, new JSONArray().put(new JSONObject().put("id", RingedGiant.FEATURE_ID)), ChartFeatures::load);
        assertSame(RingedGiant.INSTANCE, ChartFeatures.byId(RingedGiant.FEATURE_ID));
    }
}
