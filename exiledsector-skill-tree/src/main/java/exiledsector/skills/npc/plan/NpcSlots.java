package exiledsector.skills.npc.plan;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NpcSlots {

    public static final String DATA_PATH = ExiledSector.configPath("npc_slots.csv");
    public static final String SLOT_COLUMN = "slot";
    static final String BUILDS_COLUMN = "builds";
    static final String TREE_FOCUS_COLUMN = "tree_focus";
    static final String OFFICER_SKILLS_COLUMN = "officer_skills";
    static final String BUILDAROUND_COLUMN = "buildaround";
    static final String MIN_SPEED_COLUMN = "min_speed";
    private static final Logger LOG = Logger.getLogger(NpcSlots.class);
    private static final CsvTable<Map<String, NpcSlot>> SLOTS = new CsvTable<>(DATA_PATH, SLOT_COLUMN, LOG, Map.of(), NpcSlots::parseTable);

    private NpcSlots() {
    }

    public static void load() {
        SLOTS.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return SLOTS.register(rows);
    }

    public static NpcSlot byId(String slotId) {
        return slotId == null ? null : SLOTS.get().get(slotId);
    }

    private static Map<String, NpcSlot> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, NpcSlot> slotsById = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, SLOT_COLUMN, (slotId, row) -> {
            if (slotsById.containsKey(slotId)) {
                csv.skipRow(slotId, "another row already defines this slot");
                return;
            }
            NpcSlot slot = parseSlot(csv, slotId, row);
            if (slot != null) {
                slotsById.put(slotId, slot);
            }
        });
        return Map.copyOf(slotsById);
    }

    private static NpcSlot parseSlot(CsvRows csv, String slotId, JSONObject row) {
        List<NpcShipBuild> shipBuilds = shipBuilds(csv, slotId, ModCsv.text(row, BUILDS_COLUMN));
        if (shipBuilds.isEmpty()) {
            csv.skipRow(slotId, "it names no known Ship Build from " + NpcShipBuilds.DATA_PATH);
            return null;
        }
        List<NpcWeightedBuildaround> buildarounds = new ArrayList<>();
        for (Map.Entry<String, Float> weightedId : csv.weights(row, BUILDAROUND_COLUMN, slotId, null).entrySet()) {
            NpcBuildaround buildaround = NpcBuildarounds.byId(weightedId.getKey());
            if (buildaround == null) {
                csv.skipRow(slotId, "its buildaround '" + weightedId.getKey() + "' is not in " + NpcBuildarounds.DATA_PATH);
                return null;
            }
            buildarounds.add(new NpcWeightedBuildaround(buildaround, weightedId.getValue()));
        }
        return new NpcSlot(slotId, shipBuilds, NpcShipBuilds.treeFocus(csv, row, slotId, TREE_FOCUS_COLUMN),
                NpcShipBuilds.officerSkills(csv, row, slotId, OFFICER_SKILLS_COLUMN), buildarounds, minSpeed(csv, slotId, ModCsv.text(row, MIN_SPEED_COLUMN)));
    }

    private static List<NpcShipBuild> shipBuilds(CsvRows csv, String slotId, String buildsText) {
        List<NpcShipBuild> shipBuilds = new ArrayList<>();
        for (String buildId : CsvRows.entries(buildsText)) {
            NpcShipBuild shipBuild = NpcShipBuilds.byId(buildId);
            if (shipBuild == null) {
                csv.problem(slotId, BUILDS_COLUMN, buildId + " (not a Ship Build in " + NpcShipBuilds.DATA_PATH + ")");
            } else if (!shipBuilds.contains(shipBuild)) {
                shipBuilds.add(shipBuild);
            }
        }
        return shipBuilds;
    }

    private static float minSpeed(CsvRows csv, String slotId, String minSpeedText) {
        if (minSpeedText.isBlank()) {
            return 0f;
        }
        float minSpeed = CsvRows.numberOrNaN(minSpeedText.trim());
        if (Float.isNaN(minSpeed) || minSpeed < 0f) {
            csv.problem(slotId, MIN_SPEED_COLUMN, minSpeedText + " (needs a top speed of 0 or more)");
            return 0f;
        }
        return minSpeed;
    }
}
