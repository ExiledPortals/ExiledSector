package exiledsector.skills.npc.elite;

import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.data.CsvRows;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TestEliteAuras {

    public static final String DISCIPLINE = "unique_discipline";
    public static final String CLARITY = "unique_clarity";
    public static final String HASTE = "unique_haste";
    public static final String VITALITY = "unique_vitality";
    public static final String NETWORKED_FIRE_CONTROL = "unique_networked_fire_control";
    public static final String PRISMATIC_CASCADE_EMITTER = "unique_prismatic_cascade_emitter";
    public static final String COHESION_FIELD_EMITTER = "unique_cohesion_field_emitter";
    private static final String MODIFIER_REFERENCE = "@";
    private static final String AURA_TAG = "aura";
    private static final String MAGNITUDE_SEPARATOR = ":";

    private TestEliteAuras() {
    }

    public static void register() throws Exception {
        Map<String, JSONObject> hullItemById = rowsById("hull_items.csv");
        Map<String, JSONObject> modifierById = rowsById("item_modifiers.csv");
        List<ItemDefinition> definitions = new ArrayList<>();
        for (String hullItemId : tableHullItemIds()) {
            JSONObject hullItem = hullItemById.get(hullItemId);
            List<PoolEntry> auraLines = new ArrayList<>();
            for (String line : CsvRows.entries(hullItem == null ? "" : hullItem.optString("lines"))) {
                JSONObject modifier = line.startsWith(MODIFIER_REFERENCE) ? modifierById.get(line.substring(MODIFIER_REFERENCE.length())) : null;
                if (modifier != null && CsvRows.entries(modifier.optString("tags")).contains(AURA_TAG)) {
                    auraLines.addAll(poolEntriesOf(modifier.optString("lines")));
                }
            }
            definitions.add(TestItemDefinition.definition(hullItemId).name(hullItemId).unique().uniqueModifiers(auraLines).build());
        }
        ItemDefinitions.register(definitions);
        AuraReservations.register(ProjectFiles.csvRows(AuraReservations.dataPath()));
    }

    private static List<PoolEntry> poolEntriesOf(String modifierLines) {
        List<PoolEntry> entries = new ArrayList<>();
        for (String effectLine : CsvRows.entries(modifierLines)) {
            String[] effectAndRange = effectLine.split(MAGNITUDE_SEPARATOR);
            entries.add(PoolEntry.of(ModifierSlot.UNIQUE, effectAndRange[0], Float.parseFloat(effectAndRange[1]), Float.parseFloat(effectAndRange[2]), 1f));
        }
        return entries;
    }

    private static Set<String> tableHullItemIds() throws Exception {
        Set<String> hullItemIds = new LinkedHashSet<>();
        JSONArray rows = ProjectFiles.csvRows(NpcEliteAuraTable.DATA_PATH);
        for (int index = 0; index < rows.length(); index++) {
            for (CsvRows.WeightedEntry entry : CsvRows.weightedEntries(rows.getJSONObject(index).optString("auras"), 1f)) {
                hullItemIds.add(entry.key());
            }
        }
        return hullItemIds;
    }

    private static Map<String, JSONObject> rowsById(String fileName) throws Exception {
        Map<String, JSONObject> rowById = new HashMap<>();
        JSONArray rows = ProjectFiles.csvRows(ExiledSector.configPath(fileName));
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            rowById.put(row.optString("id"), row);
        }
        return rowById;
    }
}
