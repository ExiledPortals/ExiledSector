package exiledsector.charts.atlas;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import exiledsector.testkit.TestGame;
import org.apache.log4j.AppenderSkeleton;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;
import org.apache.log4j.spi.LoggingEvent;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TestAtlasData {

    static final List<String> TABLE_PATHS = List.of(AtlasData.LAYOUTS_PATH, AtlasData.DECORATIONS_PATH, AtlasData.ABYSS_PALETTES_PATH,
            AtlasData.REGIONS_PATH, AtlasData.ANOMALY_CHANCES_PATH, AtlasData.SPECIALS_PATH, AtlasData.NODE_EFFECTS_PATH);
    private static final Pattern PROBLEM_REPORT = Pattern.compile("] (\\S+) has (\\d+) problem");

    @FunctionalInterface
    public interface SettingsSetup {
        void apply(SettingsAPI settings) throws Exception;
    }

    private TestAtlasData() {
    }

    public static Map<String, Integer> loadShipped() throws Exception {
        Map<String, JSONArray> shipped = new HashMap<>();
        for (String path : TABLE_PATHS) {
            shipped.put(path, ChartTables.csvRows(path));
        }
        return load(shipped);
    }

    public static void loadShippedInto(SettingsAPI settings) throws Exception {
        for (String path : TABLE_PATHS) {
            TestCsv.serve(settings, AtlasData.ID_COLUMN, path, ChartTables.csvRows(path));
        }
        AtlasData.load();
    }

    public static void loadNodeEffects(JSONArray rows) throws Exception {
        load(Map.of(AtlasData.NODE_EFFECTS_PATH, rows));
    }

    public static void useCatalysts(AtlasCatalysts.Catalyst... catalysts) {
        JSONArray rows = new JSONArray();
        try {
            for (AtlasCatalysts.Catalyst catalyst : catalysts) {
                rows.put(new JSONObject().put(AtlasCatalysts.ID_COLUMN, catalyst.itemId()).put("anomaly", catalyst.anomalyId())
                        .put("family", catalyst.family().name().toLowerCase(Locale.ROOT)).put("weight", String.valueOf(catalyst.weight()))
                        .put("min_tier", String.valueOf(catalyst.minTier())).put("effect", catalyst.effect().name().toLowerCase(Locale.ROOT))
                        .put("icon", catalyst.icon()));
            }
            AtlasCatalysts.register(rows);
        } catch (JSONException unreachable) {
            throw new IllegalStateException(unreachable);
        }
    }

    public static Map<String, Integer> load(Map<String, JSONArray> served) throws Exception {
        return load(served, settings -> {
        });
    }

    public static Map<String, Integer> load(Map<String, JSONArray> served, SettingsSetup setup) throws Exception {
        Map<String, Integer> problems = new HashMap<>();
        AppenderSkeleton appender = new AppenderSkeleton() {
            @Override
            protected void append(LoggingEvent event) {
                Matcher report = PROBLEM_REPORT.matcher(String.valueOf(event.getMessage()));
                if (report.find()) {
                    problems.put(report.group(1), Integer.parseInt(report.group(2)));
                }
            }

            @Override
            public void close() {
            }

            @Override
            public boolean requiresLayout() {
                return false;
            }
        };
        Logger logger = Logger.getLogger(AtlasData.class);
        logger.setLevel(Level.WARN);
        logger.addAppender(appender);
        try (TestGame game = TestGame.open()) {
            for (String path : TABLE_PATHS) {
                TestCsv.serve(game.settings(), AtlasData.ID_COLUMN, path, served.getOrDefault(path, new JSONArray()));
            }
            setup.apply(game.settings());
            AtlasData.load();
        } finally {
            logger.removeAppender(appender);
            logger.setLevel(null);
        }
        return problems;
    }
}
