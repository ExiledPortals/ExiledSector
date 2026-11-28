package exiledsector.items.modifier;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemType;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CorruptionImplicitPool {

    public static final String IMPLICIT_COLUMN = "implicit";
    private final ItemType itemType;
    private final Logger log;
    private final CsvTable<List<Modifier>> implicits;

    public CorruptionImplicitPool(String dataPath, ItemType itemType, Logger log) {
        this.itemType = itemType;
        this.log = log;
        this.implicits = new CsvTable<>(dataPath, IMPLICIT_COLUMN, log, List.of(), (csv, rows) -> parseImplicits(rows));
    }

    public void load() {
        implicits.load();
    }

    public void register(JSONArray rows) throws JSONException {
        implicits.register(rows);
    }

    private List<Modifier> parseImplicits(JSONArray rows) throws JSONException {
        Map<String, Modifier> byId = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, implicits.path(), log, (index, row) -> {
            Modifier implicit = ItemImplicits.referencedImplicit(ModCsv.text(row, IMPLICIT_COLUMN), itemType);
            if (byId.putIfAbsent(implicit.id(), implicit) != null) {
                throw new IllegalArgumentException(implicit.id() + " is listed more than once");
            }
        });
        return List.copyOf(byId.values());
    }

    public List<Modifier> implicits() {
        return implicits.get();
    }

    public Modifier byId(String modifierId) {
        return Modifier.byId(implicits(), modifierId);
    }

    public ModifierLine line(String effectName) {
        return Modifier.lineIn(implicits(), effectName);
    }

    public void clear() {
        implicits.clear();
    }
}
