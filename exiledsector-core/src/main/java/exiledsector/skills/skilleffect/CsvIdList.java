package exiledsector.skills.skilleffect;

import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CsvIdList {

    private static final Logger LOG = Logger.getLogger(CsvIdList.class);
    private static final List<CsvIdList> ALL = new ArrayList<>();

    public static final CsvIdList LIONS_GAZE_EFFECT_BLOCKLIST =
            register("split_beam_effect_blocklist.csv", "plugin");
    public static final CsvIdList REFRACTION_WEAPON_BLOCKLIST =
            register("energy_chain_blocklist.csv", "weapon");
    public static final CsvIdList BALLISTIC_PIERCE_WEAPONS =
            register("ballistic_pierce_blocklist.csv", "weapon");
    public static final CsvIdList DRONE_MARKER_HULLMODS =
            register("drone_marker_hullmods.csv", "hullmod");
    public static final CsvIdList LOGISTICS_DMODS =
            register("logistics_dmods.csv", "hullmod");

    private final String idColumn;
    private final CsvTable<Set<String>> ids;

    private CsvIdList(String csvFile, String idColumn) {
        this.idColumn = idColumn;
        this.ids = new CsvTable<>(ExiledSector.configPath(csvFile), idColumn, LOG, Set.of(), (csv, rows) -> parseIds(rows));
    }

    private static CsvIdList register(String csvFile, String idColumn) {
        CsvIdList blocklist = new CsvIdList(csvFile, idColumn);
        ALL.add(blocklist);
        return blocklist;
    }

    public static void loadAll() {
        for (CsvIdList blocklist : ALL) {
            blocklist.ids.load();
        }
    }

    private Set<String> parseIds(JSONArray rows) throws JSONException {
        Set<String> loaded = new HashSet<>();
        CsvRows.forEachIdRow(rows, idColumn, (id, row) -> loaded.add(id));
        return Set.copyOf(loaded);
    }

    public boolean contains(String id) {
        return id != null && ids.get().contains(id);
    }
}
