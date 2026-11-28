package exiledsector.loot;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BattleLootRates {

    public static final String DATA_PATH = ExiledSector.configPath("battle_loot.csv");
    public static final String CRAFTING_ITEM_RATE = "crafting_item";
    public static final String FEEDSTOCK_RATE = "feedstock";
    public static final float DIFFICULTY_CAP = 3f;
    static final String DROP_COLUMN = "drop";
    static final float DEPLOYMENT_POINTS_PER_RATE_STEP = 100f;
    private static final Logger LOG = Logger.getLogger(BattleLootRates.class);
    private static final CsvTable<Map<String, Rate>> RATES = new CsvTable<>(DATA_PATH, DROP_COLUMN, LOG, Map.of(), BattleLootRates::parseTable);

    public record Rate(String drop, float per100DeploymentPoints, LootCurve curve, float difficultyScaling) {

        public Rate {
            per100DeploymentPoints = Math.max(0f, per100DeploymentPoints);
            curve = curve == null ? LootCurve.LINEAR : curve;
            difficultyScaling = Math.max(0f, difficultyScaling);
        }

        public float difficulty(float difficultyMultiplier) {
            return scaledDifficulty(difficultyMultiplier, difficultyScaling);
        }

        public float expected(float lootDeploymentPoints, float battleDeploymentPoints) {
            return per100DeploymentPoints * Math.max(0f, lootDeploymentPoints) / DEPLOYMENT_POINTS_PER_RATE_STEP
                    * curve.factor(battleDeploymentPoints);
        }

        public float expectedAtDifficulty(float lootDeploymentPoints, float battleDeploymentPoints, float difficultyMultiplier) {
            return expected(lootDeploymentPoints, battleDeploymentPoints) * difficulty(difficultyMultiplier);
        }

        public float expectedFrom(FleetLoss loss, float battleDeploymentPoints, float levelScaledShare) {
            return expectedAtDifficulty(loss.deploymentPoints(), battleDeploymentPoints, loss.averageDifficulty())
                    * loss.rules().itemShare(levelScaledShare);
        }

        public float expectedFromAll(List<FleetLoss> losses, float levelScaledShare, FleetLoss.Factor factor) {
            float battleDeploymentPoints = FleetLoss.totalDeploymentPoints(losses);
            float expected = 0f;
            for (FleetLoss loss : losses) {
                expected += expectedFrom(loss, battleDeploymentPoints, levelScaledShare) * factor.of(loss);
            }
            return expected;
        }
    }

    private BattleLootRates() {
    }

    public static void load() {
        RATES.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        RATES.register(rows);
    }

    private static Map<String, Rate> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, Rate> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, DROP_COLUMN, (drop, row) -> {
            String curveText = ModCsv.text(row, "curve").toLowerCase(Locale.ROOT);
            LootCurve curve = curveText.isEmpty() ? LootCurve.LINEAR : LootCurve.byIdOrNull(curveText);
            if (curve == null) {
                csv.skipRow(drop, "unknown curve " + curveText + " (linear or diminishing)");
                return;
            }
            loaded.put(drop, new Rate(drop, csv.number(row, "per_100_dp", 0f, drop), curve,
                    csv.number(row, "difficulty_scaling", 1f, drop)));
        });
        return Collections.unmodifiableMap(loaded);
    }

    public static void clear() {
        RATES.clear();
    }

    public static Rate rate(String drop) {
        return RATES.get().get(drop);
    }

    public static float difficulty(float difficultyMultiplier) {
        return Float.isFinite(difficultyMultiplier) ? Math.max(1f, Math.min(DIFFICULTY_CAP, difficultyMultiplier)) : 1f;
    }

    public static float scaledDifficulty(float difficultyMultiplier, float difficultyScaling) {
        return 1f + (difficulty(difficultyMultiplier) - 1f) * Math.max(0f, difficultyScaling);
    }
}
