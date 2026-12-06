package exiledsector.charts;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.content.ChartPois;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.layout.feature.ChartFeatures;
import exiledsector.data.CsvRows;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.StringJoiner;

public final class ChartTables {

    private ChartTables() {
    }

    public static JSONArray csvRows(String dataPath) throws Exception {
        return ProjectFiles.csvRows(dataPath);
    }

    public static void loadFeatures() throws Exception {
        TestCsv.load("id", ChartFeatures.PATH, csvRows(ChartFeatures.PATH), ChartFeatures::load);
    }

    public static void loadShipped() throws Exception {
        ChartTiers.register(csvRows(ChartTiers.PATH));
        ChartPois.register(csvRows(ChartPois.PATH));
        ChartFactions.register(csvRows(ChartFactions.PATH));
    }

    public static void loadAnomalies() throws Exception {
        ChartAnomalies.register(csvRows(ChartAnomalies.PATH));
    }

    public static void useAnomalies(List<ChartAnomalies.Definition> definitions) {
        try {
            JSONArray rows = new JSONArray();
            for (ChartAnomalies.Definition definition : definitions) {
                rows.put(anomalyRow(definition));
            }
            ChartAnomalies.register(rows);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JSONObject anomalyRow(ChartAnomalies.Definition definition) throws JSONException {
        StringJoiner effects = new StringJoiner(CsvRows.LIST_SEPARATOR);
        definition.effects().forEach(applied -> effects.add(applied.effect().name() + CsvRows.WEIGHT_SEPARATOR + applied.value()));
        return new JSONObject().put("id", definition.id()).put("weight", String.valueOf(definition.weight()))
                .put("min_tier", String.valueOf(definition.minTier())).put("max_tier", String.valueOf(definition.maxTier()))
                .put("requires_mod", definition.requiredMod()).put("icon", definition.icon()).put("insertable", definition.insertable() ? "yes" : "no")
                .put("excludes", String.join(CsvRows.LIST_SEPARATOR, definition.excludes())).put("effects", effects.toString())
                .put("biomes", String.join(CsvRows.LIST_SEPARATOR, definition.biomes()))
                .put("opening_chance", String.valueOf(definition.openingChance()));
    }
}
