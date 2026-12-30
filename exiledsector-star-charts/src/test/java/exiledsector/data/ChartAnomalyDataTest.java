package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.ChartAnomaly;
import exiledsector.charts.anomaly.StarRule;
import exiledsector.charts.atlas.AtlasCatalysts;
import exiledsector.items.RetiredItems;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChartAnomalyDataTest {

    private static final String SPECIAL_ITEMS_PATH = "data/campaign/special_items.csv";
    private static final String CATALYST_PLUGIN_SUFFIX = ".AtlasCatalystItemPlugin";
    private static final String SHATTERED_TERMINUS = "exiledSector_shattered_terminus";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadAnomalies() throws Exception {
        ChartTables.loadAnomalies();
    }

    private static Set<String> idsIn(String path) throws Exception {
        Set<String> ids = new HashSet<>();
        JSONArray rows = ProjectFiles.csvRows(path);
        for (int index = 0; index < rows.length(); index++) {
            ids.add(rows.getJSONObject(index).optString("id"));
        }
        return ids;
    }

    @Test
    void theAnomalyTableLoadsWithoutProblems() throws Exception {
        assertEquals(List.of(), ChartAnomalies.register(ProjectFiles.csvRows(ChartAnomalies.PATH)));
    }

    @Test
    void everyBuiltInAnomalyHasARowThatReplacesTheStarExactlyWhenItIsAStarAnomaly() {
        List<String> violations = new ArrayList<>();
        for (ChartAnomaly anomaly : ChartAnomalies.all()) {
            ChartAnomalies.Definition definition = ChartAnomalies.definition(anomaly.id());
            if (definition == null) {
                violations.add(anomaly.id() + " has no row");
            } else if (definition.replacesStar() != anomaly instanceof StarRule) {
                violations.add(anomaly.id() + (definition.replacesStar() ? " replaces the star but is no star anomaly" : " is a star anomaly that keeps the star"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theCatalystTableLoadsWithoutProblems() throws Exception {
        assertEquals(List.of(), AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH)));
    }

    @Test
    void everyCatalystHasASpecialItemRow() throws Exception {
        AtlasCatalysts.register(ProjectFiles.csvRows(AtlasCatalysts.PATH));
        Set<String> specialItemIds = idsIn(SPECIAL_ITEMS_PATH);
        List<String> violations = AtlasCatalysts.all().stream().map(AtlasCatalysts.Catalyst::itemId).filter(id -> !specialItemIds.contains(id)).toList();

        assertEquals(List.of(), violations);
    }

    @Test
    void everySpecialItemUsingTheCatalystPluginHasACatalystRowAndTheShatteredTerminusStaysRetired() throws Exception {
        Set<String> catalystIds = idsIn(AtlasCatalysts.PATH);
        List<String> violations = new ArrayList<>();
        boolean terminusRetired = false;
        JSONArray specialItems = ProjectFiles.csvRows(SPECIAL_ITEMS_PATH);
        for (int index = 0; index < specialItems.length(); index++) {
            JSONObject row = specialItems.getJSONObject(index);
            String id = row.optString("id");
            if (row.optString("plugin").endsWith(CATALYST_PLUGIN_SUFFIX) && !catalystIds.contains(id)) {
                violations.add(id + " uses the catalyst plugin but has no catalyst row");
            }
            if (SHATTERED_TERMINUS.equals(id)) {
                terminusRetired = Set.of(row.optString("tags").replace(" ", "").split(",")).contains(RetiredItems.RETIRED_ID_TAG);
            }
        }
        if (catalystIds.contains(SHATTERED_TERMINUS) || !terminusRetired) {
            violations.add(SHATTERED_TERMINUS + " should keep only a retired special item row");
        }

        assertEquals(List.of(), violations);
    }
}
