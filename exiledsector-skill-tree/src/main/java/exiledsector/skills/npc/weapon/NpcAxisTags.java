package exiledsector.skills.npc.weapon;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvRows.WeightedEntry;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.tags.ThemeTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class NpcAxisTags {

    public static final String DATA_PATH = ExiledSector.configPath("npc_axis_tags.csv");
    public static final String AXIS_COLUMN = "axis";
    private static final String TAGS_COLUMN = "tags";
    private static final float BARE_TAG_WEIGHT = 1f;
    private static final Logger LOG = Logger.getLogger(NpcAxisTags.class);
    private static final CsvTable<Map<NpcWeaponAxis, Map<String, Float>>> TAGS_BY_AXIS = new CsvTable<>(DATA_PATH, AXIS_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private NpcAxisTags() {
    }

    public static void load() {
        TAGS_BY_AXIS.load();
    }

    private static Map<NpcWeaponAxis, Map<String, Float>> parseTable(JSONArray rows) throws JSONException {
        Map<NpcWeaponAxis, Map<String, Float>> tagsByAxis = new EnumMap<>(NpcWeaponAxis.class);
        CsvRows.forEachIdRow(rows, AXIS_COLUMN, (axisId, row) -> {
            NpcWeaponAxis axis = NpcWeaponAxis.byId(axisId);
            if (axis == null) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring axis '" + axisId + "' in " + DATA_PATH + ": expected one of " + NpcWeaponAxis.ids());
                return;
            }
            Map<String, Float> weightByTag = parseTags(axisId, ModCsv.text(row, TAGS_COLUMN));
            if (weightByTag.isEmpty()) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring axis " + axisId + " in " + DATA_PATH + ": it names no valid tags");
                return;
            }
            tagsByAxis.put(axis, Collections.unmodifiableMap(weightByTag));
        });
        return Collections.unmodifiableMap(tagsByAxis);
    }

    private static Map<String, Float> parseTags(String axisId, String tagsText) {
        Map<String, Float> weightByTag = new LinkedHashMap<>();
        for (WeightedEntry entry : CsvRows.weightedEntries(tagsText, BARE_TAG_WEIGHT)) {
            float weight = entry.weight();
            if (!NpcFocus.isFocusTag(entry.key()) || Float.isNaN(weight) || Float.isInfinite(weight) || weight <= 0f) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Ignoring tag '" + entry.text() + "' for axis " + axisId + " in " + DATA_PATH
                        + ": expected tag or tag:weight with a ship theme tag from " + ThemeTags.PATH + " or an NPC tag from "
                        + NpcNodeTags.VOCABULARY + " and a positive weight");
                continue;
            }
            weightByTag.put(entry.key(), weight);
        }
        return weightByTag;
    }

    public static Map<String, Float> tagsFor(NpcWeaponAxis axis) {
        return axis == null ? Map.of() : TAGS_BY_AXIS.get().getOrDefault(axis, Map.of());
    }

    public static Set<NpcWeaponAxis> axesServedBy(String tag) {
        Set<NpcWeaponAxis> axes = EnumSet.noneOf(NpcWeaponAxis.class);
        TAGS_BY_AXIS.get().forEach((axis, weightByTag) -> {
            if (weightByTag.containsKey(tag)) {
                axes.add(axis);
            }
        });
        return axes;
    }
}
