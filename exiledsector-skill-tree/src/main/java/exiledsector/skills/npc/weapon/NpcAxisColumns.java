package exiledsector.skills.npc.weapon;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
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

    static Map<NpcWeaponAxis, Float> scores(CsvRows csv, JSONObject row, String rowId) {
        Map<NpcWeaponAxis, Float> scoreByAxis = new EnumMap<>(NpcWeaponAxis.class);
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            String scoreText = ModCsv.text(row, axis.id());
            if (scoreText.isEmpty()) {
                continue;
            }
            float score = CsvRows.numberOrNaN(scoreText);
            if (Float.isNaN(score) || score < 0f || score > 1f) {
                csv.problem(rowId, axis.id(), scoreText + " (expected a number from 0 to 1)");
                continue;
            }
            scoreByAxis.put(axis, score);
        }
        return scoreByAxis;
    }

    static void reportUnknownColumns(CsvRows csv, JSONArray rows, Set<String> otherColumns) throws JSONException {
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
            csv.skipRow("column '" + column + "'", "expected an axis column from " + NpcWeaponAxis.ids() + ", " + NOTE_COLUMN + " or " + otherColumns);
        }
    }

    private static boolean isKnownColumn(String column, Set<String> otherColumns) {
        return column.isBlank() || column.startsWith(GAME_COLUMN_PREFIX) || NOTE_COLUMN.equals(column) || otherColumns.contains(column)
                || NpcWeaponAxis.byId(column) != null;
    }
}
