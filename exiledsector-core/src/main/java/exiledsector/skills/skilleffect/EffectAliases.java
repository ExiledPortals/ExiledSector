package exiledsector.skills.skilleffect;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.Map;

public final class EffectAliases {

    public static final String DATA_FILE = "effect_aliases.csv";
    private static final String ALIAS_COLUMN = "alias";
    private static final String EFFECT_COLUMN = "effect";
    private static final Logger LOG = Logger.getLogger(EffectAliases.class);
    private static final CsvTable<Map<String, String>> CURRENT_NAMES_BY_ALIAS = new CsvTable<>(dataPath(), ALIAS_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private EffectAliases() {
    }

    public static String dataPath() {
        return ExiledSector.configPath(DATA_FILE);
    }

    public static void load() {
        CURRENT_NAMES_BY_ALIAS.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        CURRENT_NAMES_BY_ALIAS.register(rows);
    }

    private static Map<String, String> parseTable(JSONArray rows) throws JSONException {
        Map<String, String> loaded = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            String alias = ModCsv.text(row, ALIAS_COLUMN);
            String currentName = ModCsv.text(row, EFFECT_COLUMN);
            if (alias.isEmpty() || currentName.isEmpty()) {
                return;
            }
            if (!SkillEffectRegistry.contains(currentName)) {
                LOG.error("Skipping row " + (index + 1) + " of " + dataPath() + ": " + currentName + " is not a skill effect");
            } else if (SkillEffectRegistry.contains(alias)) {
                LOG.warn("Skipping row " + (index + 1) + " of " + dataPath() + ": " + alias + " is still a skill effect of its own");
            } else {
                loaded.put(alias, currentName);
            }
        });
        return Map.copyOf(loaded);
    }

    public static void clear() {
        CURRENT_NAMES_BY_ALIAS.clear();
    }

    static String currentName(String alias) {
        return CURRENT_NAMES_BY_ALIAS.get().get(alias);
    }
}
