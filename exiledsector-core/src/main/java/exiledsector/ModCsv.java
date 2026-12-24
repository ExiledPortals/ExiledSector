package exiledsector;

import com.fs.starfarer.api.Global;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

public final class ModCsv {

    @FunctionalInterface
    public interface RowsHandler {
        void accept(JSONArray rows) throws JSONException;
    }

    @FunctionalInterface
    public interface RowHandler {
        void accept(int rowIndex, JSONObject row) throws JSONException;
    }

    private ModCsv() {
    }

    public static JSONArray rows(String idColumn, String path) throws IOException, JSONException {
        return Global.getSettings().getMergedSpreadsheetDataForMod(idColumn, path, ExiledSector.MOD_ID);
    }

    public static JSONArray rowsOrEmpty(String idColumn, String path, Logger log) {
        try {
            JSONArray rows = rows(idColumn, path);
            return rows == null ? new JSONArray() : rows;
        } catch (IOException | JSONException | RuntimeException e) {
            log.error(ExiledSector.LOG_PREFIX + "Failed to load " + path, e);
            return new JSONArray();
        }
    }

    public static void load(String idColumn, String path, Logger log, RowsHandler handler) {
        try {
            handler.accept(rows(idColumn, path));
        } catch (IOException | JSONException | RuntimeException e) {
            log.error(ExiledSector.LOG_PREFIX + "Failed to load " + path, e);
        }
    }

    public static void forEach(JSONArray rows, RowHandler handler) throws JSONException {
        if (rows == null) {
            return;
        }
        for (int i = 0; i < rows.length(); i++) {
            handler.accept(i, rows.getJSONObject(i));
        }
    }

    public static String text(JSONObject row, String column) {
        return row.optString(column, "").trim();
    }

    public static boolean isTrue(JSONObject row, String column) {
        return Boolean.parseBoolean(text(row, column));
    }
}
