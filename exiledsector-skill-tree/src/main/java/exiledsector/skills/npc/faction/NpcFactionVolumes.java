package exiledsector.skills.npc.faction;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.tags.SkillTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NpcFactionVolumes {

    static final String DATA_PATH = "data/config/exiledSector/npc_faction_volumes.csv";
    private static final String FACTION_COLUMN = "faction";
    private static final String VOLUME_COLUMN = "volume";
    private static final Logger LOG = Logger.getLogger(NpcFactionVolumes.class);
    private static final CsvTable<Map<String, String>> VOLUME_BY_FACTION = new CsvTable<>(DATA_PATH, FACTION_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private NpcFactionVolumes() {
    }

    public static void load() {
        VOLUME_BY_FACTION.load();
    }

    /*
     * @sps npc-faction-volumes.parse
     * @what Resolve each faction ID to its assigned vanilla faction volume for NPC builds.
     * @params rows - CSV rows as JSON objects, or null for an empty table.
     * @sideEffects Logs a warning for each nonblank faction whose volume is unrecognized.
     * @returns An unmodifiable faction-to-volume map. Blank faction IDs and invalid volumes are skipped and the last valid row for each faction wins.
     * @throws JSONException - An array entry cannot be read as a JSON object.
     */
    private static Map<String, String> parseTable(JSONArray rows) throws JSONException {
        Map<String, String> loaded = new HashMap<>();
        CsvRows.forEachIdRow(rows, FACTION_COLUMN, (faction, row) -> {
            String volume = ModCsv.text(row, VOLUME_COLUMN);
            if (!SkillTags.FACTION_VOLUMES.contains(volume)) {
                LOG.warn("Ignoring faction " + faction + " in " + DATA_PATH + ": '" + volume
                        + "' is not a vanilla faction volume " + SkillTags.FACTION_VOLUMES);
                return;
            }
            loaded.put(faction, volume);
        });
        return Map.copyOf(loaded);
    }

    public static String volumeFor(String factionId) {
        return factionId == null ? null : VOLUME_BY_FACTION.get().get(factionId);
    }

    public static List<String> factionsIn(String volume) {
        return VOLUME_BY_FACTION.get().entrySet().stream().filter(entry -> entry.getValue().equals(volume)).map(Map.Entry::getKey)
                .sorted().toList();
    }
}
