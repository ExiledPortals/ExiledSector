package exiledsector.data;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.ui.util.ColorUtil;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class CsvRows {

    public static final String LIST_SEPARATOR = ";";
    public static final String WEIGHT_SEPARATOR = ":";
    static final Set<String> YES = Set.of("yes", "true", "y", "1");
    static final Set<String> NO = Set.of("no", "false", "n", "0");
    static final int MAX_LOGGED_PROBLEMS = 20;
    private static final Pattern WHOLE_NUMBER = Pattern.compile("-?\\d{1,9}");
    private static final Pattern HEX_COLOUR = Pattern.compile("#?([0-9a-fA-F]{6}|[0-9a-fA-F]{8})");

    private final String path;
    private final List<String> problems = new ArrayList<>();

    public interface IdRowHandler {
        void accept(String id, JSONObject row) throws JSONException;
    }

    public interface IdRowParser<T> {
        T parse(String id, JSONObject row) throws JSONException;
    }

    public record WeightedEntry(String key, float weight, String text) {
    }

    public CsvRows(String path) {
        this.path = path;
    }

    public static void forEachIdRow(JSONArray rows, String idColumn, IdRowHandler handler) throws JSONException {
        ModCsv.forEach(rows, (index, row) -> {
            String id = ModCsv.text(row, idColumn);
            if (!id.isEmpty()) {
                handler.accept(id, row);
            }
        });
    }

    public <T> Map<String, T> rowsById(JSONArray rows, String idColumn, IdRowParser<T> parser) throws JSONException {
        Map<String, T> parsedById = new LinkedHashMap<>();
        forEachIdRow(rows, idColumn, (id, row) -> {
            if (parsedById.containsKey(id)) {
                skipRow(id, "another row already has this " + idColumn + " id");
                return;
            }
            T parsed = parser.parse(id, row);
            if (parsed != null) {
                parsedById.put(id, parsed);
            }
        });
        return Collections.unmodifiableMap(parsedById);
    }

    public static void forEachRow(JSONArray rows, String path, Logger log, ModCsv.RowHandler parser) throws JSONException {
        ModCsv.forEach(rows, (index, row) -> {
            try {
                parser.accept(index, row);
            } catch (IllegalArgumentException e) {
                log.error(ExiledSector.LOG_PREFIX + "Skipping row " + (index + 1) + " of " + path + ": " + e.getMessage());
            }
        });
    }

    public static List<String> entries(String listText) {
        List<String> entries = new ArrayList<>();
        for (String entry : listText.split(LIST_SEPARATOR)) {
            if (!entry.isBlank()) {
                entries.add(entry.trim());
            }
        }
        return entries;
    }

    public static List<WeightedEntry> weightedEntries(String listText, float bareWeight) {
        List<WeightedEntry> weightedEntries = new ArrayList<>();
        for (String entry : entries(listText)) {
            int separator = entry.indexOf(WEIGHT_SEPARATOR);
            String key = separator < 0 ? entry : entry.substring(0, separator).trim();
            float weight = separator < 0 ? bareWeight : numberOrNaN(entry.substring(separator + 1).trim());
            weightedEntries.add(new WeightedEntry(key, weight, entry));
        }
        return weightedEntries;
    }

    public static float numberOrNaN(String numberText) {
        try {
            return Float.parseFloat(numberText);
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    public static boolean isValidChance(String chanceText) {
        float chance = numberOrNaN(chanceText);
        return chanceText.isEmpty() || chance >= 0f && !Float.isInfinite(chance);
    }

    public static String chanceProblem(String rowId, String chanceName, String chanceText) {
        return isValidChance(chanceText) ? null : rowId + " has the " + chanceName + " \"" + chanceText + "\"; expected a number of 0 or more";
    }

    public static boolean isTrueFalseOrBlank(String flagText) {
        return flagText.isEmpty() || "true".equalsIgnoreCase(flagText) || "false".equalsIgnoreCase(flagText);
    }

    public static String trueFalseOrBlankProblem(String rowId, String flagName, String flagText) {
        return isTrueFalseOrBlank(flagText) ? null : rowId + " has the " + flagName + " \"" + flagText + "\"; expected true, false or blank";
    }

    public static float chance(String chanceText, String rowId, String column, String path, Logger log) {
        if (chanceText.isEmpty()) {
            return 0f;
        }
        if (!isValidChance(chanceText)) {
            log.error(ExiledSector.LOG_PREFIX + rowId + " in " + path + " has the " + column + " \"" + chanceText + "\"; expected a number of 0 or more, so it is never used");
            return 0f;
        }
        return numberOrNaN(chanceText);
    }

    public int integer(JSONObject row, String column, int fallback, String rowLabel) {
        String text = ModCsv.text(row, column);
        if (text.isEmpty()) {
            return fallback;
        }
        try {
            return Math.round(Float.parseFloat(text));
        } catch (NumberFormatException e) {
            problem(rowLabel, column, text);
            return fallback;
        }
    }

    public int wholeNumber(JSONObject row, String column, int fallback, int min, int max, String rowLabel) {
        String text = ModCsv.text(row, column).trim();
        if (text.isEmpty()) {
            return fallback;
        }
        if (WHOLE_NUMBER.matcher(text).matches()) {
            int number = Integer.parseInt(text);
            if (number >= min && number <= max) {
                return number;
            }
        }
        problem(rowLabel, column, text + (max == Integer.MAX_VALUE ? " (needs a whole number of " + min + " or more)"
                : " (needs a whole number from " + min + " to " + max + ")"));
        return fallback;
    }

    public <T> T oneOf(JSONObject row, String column, String rowLabel, Map<String, T> valuesById) {
        String id = ModCsv.text(row, column).trim();
        return id.isEmpty() ? null : known(id, column, rowLabel, valuesById);
    }

    public <T> List<T> manyOf(JSONObject row, String column, String rowLabel, Map<String, T> valuesById) {
        List<T> values = new ArrayList<>();
        for (String id : entries(ModCsv.text(row, column))) {
            T value = known(id, column, rowLabel, valuesById);
            if (value != null && !values.contains(value)) {
                values.add(value);
            }
        }
        return values;
    }

    private <T> T known(String id, String column, String rowLabel, Map<String, T> valuesById) {
        T value = valuesById.get(id);
        if (value == null) {
            problem(rowLabel, column, id + " (needs one of " + String.join(", ", valuesById.keySet()) + ")");
        }
        return value;
    }

    public static Map<String, String> knownIds(Collection<String> ids) {
        Map<String, String> idsById = new LinkedHashMap<>();
        ids.forEach(id -> idsById.put(id, id));
        return idsById;
    }

    public float number(JSONObject row, String column, float fallback, String rowLabel) {
        String text = ModCsv.text(row, column);
        if (text.isEmpty()) {
            return fallback;
        }
        float parsed = numberOrNaN(text);
        if (Float.isNaN(parsed) || Float.isInfinite(parsed)) {
            problem(rowLabel, column, text);
            return fallback;
        }
        return parsed;
    }

    public float fraction(JSONObject row, String column, float fallback, String rowLabel) {
        float value = number(row, column, fallback, rowLabel);
        if (value < 0f || value > 1f) {
            problem(rowLabel, column, value + " (needs 0 to 1)");
        }
        return value;
    }

    public boolean flag(JSONObject row, String column, boolean fallback, String rowLabel) {
        Boolean value = optionalFlag(row, column, rowLabel);
        return value == null ? fallback : value;
    }

    public Boolean optionalFlag(JSONObject row, String column, String rowLabel) {
        String text = ModCsv.text(row, column).toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            return null;
        }
        if (YES.contains(text)) {
            return true;
        }
        if (NO.contains(text)) {
            return false;
        }
        problem(rowLabel, column, text);
        return null;
    }

    public Color colour(JSONObject row, String column, Color fallback, String rowLabel) {
        String text = ModCsv.text(row, column);
        if (text.isEmpty()) {
            return fallback;
        }
        if (!HEX_COLOUR.matcher(text).matches()) {
            problem(rowLabel, column, text);
            return fallback;
        }
        return ColorUtil.parseHexColor(text, fallback);
    }

    public Map<String, Float> weights(JSONObject row, String column, String rowLabel, Set<String> knownIds) {
        return weights(row, column, rowLabel, knownIds, false);
    }

    public Map<String, Float> weights(JSONObject row, String column, String rowLabel, Set<String> knownIds, boolean negativeAllowed) {
        Map<String, Float> weights = new LinkedHashMap<>();
        for (WeightedEntry entry : weightedEntries(ModCsv.text(row, column), 1f)) {
            String id = entry.key();
            float weight = entry.weight();
            if (id.isEmpty() || Float.isNaN(weight) || Float.isInfinite(weight) || weight < 0f && !negativeAllowed) {
                problem(rowLabel, column, entry.text());
            } else if (knownIds != null && !knownIds.contains(id)) {
                problem(rowLabel, column, entry.text() + " (unknown id)");
            } else {
                weights.put(id, weight);
            }
        }
        return weights;
    }

    public void problem(String rowLabel, String column, String text) {
        problems.add(rowLabel + " " + column + " = '" + text + "'");
    }

    public void skipRow(String rowLabel, String reason) {
        problems.add(rowLabel + " skipped: " + reason);
    }

    public List<String> problems() {
        return List.copyOf(problems);
    }

    public void report(Logger log) {
        if (problems.isEmpty()) {
            return;
        }
        List<String> shown = problems.size() > MAX_LOGGED_PROBLEMS ? problems.subList(0, MAX_LOGGED_PROBLEMS) : problems;
        log.warn(ExiledSector.LOG_PREFIX + path + " has " + problems.size() + " problem(s); those values fall back to defaults: " + String.join("; ", shown)
                + (problems.size() > MAX_LOGGED_PROBLEMS ? "; ..." : ""));
    }
}
