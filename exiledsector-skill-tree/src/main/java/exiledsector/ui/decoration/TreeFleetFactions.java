package exiledsector.ui.decoration;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.tags.SkillTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class TreeFleetFactions {

    static final String DATA_PATH = "data/config/exiledSector/tree_fleet_factions.csv";
    static final String STATION_HOME = SkillTags.AI_SUBSYSTEM_INTEGRATION;
    private static final String FACTION_COLUMN = "faction";
    private static final String VOLUME_COLUMN = "volume";
    private static final Logger LOG = Logger.getLogger(TreeFleetFactions.class);
    private static final CsvTable<Map<String, String>> VOLUME_BY_FACTION = new CsvTable<>(DATA_PATH, FACTION_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private TreeFleetFactions() {
    }

    public static void load() {
        VOLUME_BY_FACTION.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        VOLUME_BY_FACTION.register(rows);
    }

    private static Map<String, String> parseTable(JSONArray rows) throws JSONException {
        Map<String, String> loaded = new HashMap<>();
        CsvRows.forEachIdRow(rows, FACTION_COLUMN, (faction, row) -> {
            String volume = ModCsv.text(row, VOLUME_COLUMN);
            if (!isHome(volume)) {
                LOG.warn("Ignoring faction " + faction + " in " + DATA_PATH + ": '" + volume + "' is not a faction volume");
                return;
            }
            loaded.put(faction, volume);
        });
        return Map.copyOf(loaded);
    }

    private static boolean isHome(String volume) {
        return STATION_HOME.equals(volume) || SkillTags.isVolume(volume) && !SkillTags.CORE_VOLUME.equals(volume);
    }

    static boolean stationHasFleets() {
        return VOLUME_BY_FACTION.get().containsValue(STATION_HOME);
    }

    static List<String> volumes() {
        return SkillTags.VOLUME.stream()
                .filter(volume -> SkillTags.FACTION_VOLUMES.contains(volume) || VOLUME_BY_FACTION.get().containsValue(volume)).toList();
    }

    static List<String> factionsIn(String volume) {
        Stream<String> fleetOnly = VOLUME_BY_FACTION.get().entrySet().stream().filter(entry -> entry.getValue().equals(volume))
                .map(Map.Entry::getKey);
        return Stream.concat(NpcFactionVolumes.factionsIn(volume).stream(), fleetOnly).distinct().sorted().toList();
    }

    public static void clear() {
        VOLUME_BY_FACTION.clear();
    }
}
