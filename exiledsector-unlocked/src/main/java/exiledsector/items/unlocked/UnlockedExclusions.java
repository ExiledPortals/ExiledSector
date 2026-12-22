package exiledsector.items.unlocked;

import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashSet;
import java.util.Set;

public final class UnlockedExclusions {

    private static final Logger LOG = Logger.getLogger(UnlockedExclusions.class);

    private final String path;
    private final String idColumn;
    private final CsvTable<Set<String>> excludedIds;

    public UnlockedExclusions(String path, String idColumn) {
        this.path = path;
        this.idColumn = idColumn;
        this.excludedIds = new CsvTable<>(path, idColumn, LOG, Set.of(), (csv, rows) -> parseIds(rows));
    }

    public String path() {
        return path;
    }

    public void load() {
        excludedIds.load();
    }

    public void register(JSONArray rows) throws JSONException {
        excludedIds.register(rows);
    }

    private Set<String> parseIds(JSONArray rows) throws JSONException {
        Set<String> ids = new HashSet<>();
        CsvRows.forEachIdRow(rows, idColumn, (id, row) -> ids.add(id));
        return Set.copyOf(ids);
    }

    public boolean excluded(String baseId) {
        return baseId != null && excludedIds.get().contains(baseId);
    }
}
