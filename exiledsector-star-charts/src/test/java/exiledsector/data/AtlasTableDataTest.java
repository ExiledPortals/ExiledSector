package exiledsector.data;

import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.atlas.AtlasData;
import exiledsector.charts.atlas.TestAtlasData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasTableDataTest {

    private Map<String, Integer> problemsByTable;

    @BeforeEach
    void loadShippedTables() throws Exception {
        ChartTables.loadShipped();
        ChartTables.loadFeatures();
        ChartTables.loadAnomalies();
        problemsByTable = TestAtlasData.loadShipped();
    }

    @Test
    void everyAtlasTableLoadsWithoutProblems() {
        assertEquals(Map.of(), problemsByTable);
    }

    @Test
    void everyAnomalyBiomesEntryNamesAnAtlasRegion() {
        List<String> violations = new ArrayList<>();
        for (ChartAnomalies.Definition definition : ChartAnomalies.definitions()) {
            definition.biomes().stream().filter(biome -> !AtlasData.knowsRegion(biome)).forEach(biome -> violations.add(definition.id() + " names " + biome));
        }

        assertEquals(List.of(), violations);
    }
}
