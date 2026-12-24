package exiledsector.skills.npc.weapon;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class NpcAxisColumns {

    static final String NOTE_COLUMN = "note";
    private static final String GAME_COLUMN_PREFIX = "fs_";

    private NpcAxisColumns() {
    }

    static Map<NpcWeaponAxis, Float> scores(JSONObject row, String rowId, String path, Logger log) {
        Map<NpcWeaponAxis, Float> scoreByAxis = new EnumMap<>(NpcWeaponAxis.class);
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            String scoreText = ModCsv.text(row, axis.id());
            if (scoreText.isEmpty()) {
                continue;
            }
            float score = CsvRows.numberOrNaN(scoreText);
            if (Float.isNaN(score) || score < 0f || score > 1f) {
                log.warn(ExiledSector.LOG_PREFIX + "Ignoring " + axis.id() + " '" + scoreText + "' for " + rowId + " in " + path + ": expected a number from 0 to 1");
                continue;
            }
            scoreByAxis.put(axis, score);
        }
        return scoreByAxis;
    }

    static void warnAboutUnknownColumns(JSONArray rows, Set<String> otherColumns, String path, Logger log) throws JSONException {
        Set<String> unknownColumns = new TreeSet<>();
        ModCsv.forEach(rows, (index, row) -> {
            Iterator<?> columns = row.keys();
            while (columns.hasNext()) {
                String column = String.valueOf(columns.next());
                if (!isKnownColumn(column, otherColumns)) {
                    unknownColumns.add(column);
                }
            }
        });
        for (String column : unknownColumns) {
            log.warn(ExiledSector.LOG_PREFIX + "Ignoring column '" + column + "' in " + path + ": expected an axis column from " + NpcWeaponAxis.ids() + ", "
                    + NOTE_COLUMN + " or " + otherColumns);
        }
    }

    private static boolean isKnownColumn(String column, Set<String> otherColumns) {
        return column.isBlank() || column.startsWith(GAME_COLUMN_PREFIX) || NOTE_COLUMN.equals(column) || otherColumns.contains(column)
                || NpcWeaponAxis.byId(column) != null;
    }
}
