package exiledsector.skills.npc.scoring;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvRows.WeightedEntry;
import exiledsector.data.CsvTable;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NpcFocus {

    static final String FACTION_PATH = "data/config/exiledSector/npc_faction_focus.csv";
    static final String SHIP_SYSTEM_PATH = "data/config/exiledSector/npc_ship_system_focus.csv";
    public static final String PERSONALITY_PATH = "data/config/exiledSector/npc_personality_focus.csv";
    private static final String FACTION_COLUMN = "faction";
    private static final String SHIP_SYSTEM_COLUMN = "system";
    private static final String PERSONALITY_COLUMN = "personality";
    private static final String FOCUS_COLUMN = "focus";
    private static final Logger LOG = Logger.getLogger(NpcFocus.class);
    private static final CsvTable<Map<String, Map<String, Float>>> BY_FACTION = focusTable(FACTION_PATH, FACTION_COLUMN);
    private static final CsvTable<Map<String, Map<String, Float>>> BY_SHIP_SYSTEM = focusTable(SHIP_SYSTEM_PATH, SHIP_SYSTEM_COLUMN);
    private static final CsvTable<Map<String, Map<String, Float>>> BY_PERSONALITY = focusTable(PERSONALITY_PATH, PERSONALITY_COLUMN);

    private NpcFocus() {
    }

    private static CsvTable<Map<String, Map<String, Float>>> focusTable(String path, String idColumn) {
        return new CsvTable<>(path, idColumn, LOG, Map.of(), (csv, rows) -> parse(rows, idColumn, path));
    }

    public static void load() {
        BY_FACTION.load();
        BY_SHIP_SYSTEM.load();
        BY_PERSONALITY.load();
    }

    public static void registerFactions(JSONArray rows) throws JSONException {
        BY_FACTION.register(rows);
    }

    public static void registerShipSystems(JSONArray rows) throws JSONException {
        BY_SHIP_SYSTEM.register(rows);
    }

    public static void registerPersonalities(JSONArray rows) throws JSONException {
        BY_PERSONALITY.register(rows);
    }

    public static void clear() {
        BY_FACTION.clear();
        BY_SHIP_SYSTEM.clear();
        BY_PERSONALITY.clear();
    }

    public static Map<String, Float> ofPersonality(String personalityId) {
        return lookup(BY_PERSONALITY.get(), personalityId);
    }

    public static List<Map<String, Float>> of(String factionId, String... shipSystemIds) {
        List<Map<String, Float>> focusSources = new ArrayList<>();
        addSource(focusSources, lookup(BY_FACTION.get(), factionId));
        for (String shipSystemId : shipSystemIds) {
            addSource(focusSources, lookup(BY_SHIP_SYSTEM.get(), shipSystemId));
        }
        return List.copyOf(focusSources);
    }

    private static void addSource(List<Map<String, Float>> focusSources, Map<String, Float> multipliersByTag) {
        if (!multipliersByTag.isEmpty()) {
            focusSources.add(multipliersByTag);
        }
    }

    private static Map<String, Float> lookup(Map<String, Map<String, Float>> focusById, String id) {
        return id == null ? Map.of() : focusById.getOrDefault(id, Map.of());
    }

    private static Map<String, Map<String, Float>> parse(JSONArray rows, String idColumn, String path) throws JSONException {
        Map<String, Map<String, Float>> focusById = new HashMap<>();
        CsvRows.forEachIdRow(rows, idColumn, (id, row) -> focusById.put(id, Map.copyOf(parseFocus(id, ModCsv.text(row, FOCUS_COLUMN), path))));
        return Map.copyOf(focusById);
    }

    static Map<String, Float> parseFocus(String id, String focusText, String path) {
        Map<String, Float> weightsByTag = new LinkedHashMap<>();
        for (WeightedEntry entry : CsvRows.weightedEntries(focusText, Float.NaN)) {
            float weight = entry.weight();
            if (!isFocusTag(entry.key()) || Float.isNaN(weight) || weight <= 0f) {
                LOG.warn("Ignoring focus '" + entry.text() + "' for " + id + " in " + path
                        + ": expected tag:weight with a ship theme tag from " + ThemeTags.PATH + " or an NPC tag from " + NpcNodeTags.VOCABULARY
                        + " and a positive weight");
                continue;
            }
            weightsByTag.put(entry.key(), weight);
        }
        return weightsByTag;
    }

    public static boolean isFocusTag(String tag) {
        return ThemeTags.allows(tag, ThemeTagScope.SHIP) || NpcNodeTags.isNpcTag(tag);
    }
}
