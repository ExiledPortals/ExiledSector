package exiledsector.skills.skilleffect;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class EffectAliases {

    public static final String DATA_FILE = "effect_aliases.csv";
    private static final String ALIAS_COLUMN = "alias";
    private static final String EFFECT_COLUMN = "effect";
    private static final Logger LOG = Logger.getLogger(EffectAliases.class);
    private static final CsvTable<AliasTable> ALIASES = new CsvTable<>(dataPath(), ALIAS_COLUMN, LOG, new AliasTable(Map.of(), Set.of()),
            (csv, rows) -> parseTable(rows));

    private record AliasTable(Map<String, String> currentNamesByAlias, Set<String> retiredNames) {
    }

    private EffectAliases() {
    }

    public static String dataPath() {
        return ExiledSector.configPath(DATA_FILE);
    }

    public static void load() {
        ALIASES.load();
    }

    private static AliasTable parseTable(JSONArray rows) throws JSONException {
        Map<String, String> loaded = new HashMap<>();
        Set<String> retired = new HashSet<>();
        ModCsv.forEach(rows, (index, row) -> {
            String alias = ModCsv.text(row, ALIAS_COLUMN);
            String currentName = ModCsv.text(row, EFFECT_COLUMN);
            if (alias.isEmpty()) {
                return;
            }
            if (SkillEffectRegistry.contains(alias)) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Skipping row " + (index + 1) + " of " + dataPath() + ": " + alias + " is still a skill effect of its own");
            } else if (currentName.isEmpty()) {
                retired.add(alias);
            } else if (!SkillEffectRegistry.contains(currentName)) {
                LOG.error(ExiledSector.LOG_PREFIX + "Skipping row " + (index + 1) + " of " + dataPath() + ": " + currentName + " is not a skill effect");
            } else {
                loaded.put(alias, currentName);
            }
        });
        return new AliasTable(Map.copyOf(loaded), Set.copyOf(retired));
    }

    static String currentName(String alias) {
        return ALIASES.get().currentNamesByAlias().get(alias);
    }

    public static boolean isRetired(String effectName) {
        return ALIASES.get().retiredNames().contains(effectName);
    }
}
