package exiledsector.data;

import exiledsector.ModCsv;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.Map;

public final class IdAliases {

    private final String aliasColumn;
    private final String currentIdColumn;
    private final Logger log;
    private final CsvTable<Map<String, String>> currentIdsByAlias;

    public IdAliases(String path, String aliasColumn, String currentIdColumn, Logger log) {
        this.aliasColumn = aliasColumn;
        this.currentIdColumn = currentIdColumn;
        this.log = log;
        this.currentIdsByAlias = new CsvTable<>(path, aliasColumn, log, Map.of(), (csv, rows) -> parseTable(rows));
    }

    public String path() {
        return currentIdsByAlias.path();
    }

    public void load() {
        currentIdsByAlias.load();
    }

    public void register(JSONArray rows) throws JSONException {
        currentIdsByAlias.register(rows);
    }

    private Map<String, String> parseTable(JSONArray rows) throws JSONException {
        Map<String, String> loaded = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            String alias = ModCsv.text(row, aliasColumn);
            String currentId = ModCsv.text(row, currentIdColumn);
            if (alias.isEmpty() || currentId.isEmpty()) {
                return;
            }
            if (loaded.putIfAbsent(alias, currentId) != null) {
                log.error("Skipping row " + (index + 1) + " of " + path() + ": " + alias + " is listed more than once");
            }
        });
        return Map.copyOf(loaded);
    }

    public void clear() {
        currentIdsByAlias.clear();
    }

    public Map<String, String> currentIdsByAlias() {
        return currentIdsByAlias.get();
    }

    public String currentId(String id) {
        return id == null ? null : currentIdsByAlias.get().getOrDefault(id, id);
    }
}
