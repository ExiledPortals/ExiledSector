package exiledsector.items.subroutine;

import exiledsector.ModCsv;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemIdAliases;
import exiledsector.skills.radius.RadiusSize;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class UniqueSubroutineRadii {

    static final String ID_COLUMN = "id";
    public static final String RADIUS_COLUMN = "radius";
    private static final Logger LOG = Logger.getLogger(UniqueSubroutineRadii.class);
    private static final CsvTable<Map<String, RadiusSize>> SIZES_BY_ID = new CsvTable<>(SubroutineDefinitions.dataPath(), ID_COLUMN, LOG,
            Map.of(), (csv, rows) -> parseTable(rows));

    private UniqueSubroutineRadii() {
    }

    public static void load() {
        SIZES_BY_ID.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        SIZES_BY_ID.register(rows);
    }

    private static Map<String, RadiusSize> parseTable(JSONArray rows) throws JSONException {
        Map<String, RadiusSize> sizes = new LinkedHashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            ItemDefinition definition = ItemDefinitions.get(ModCsv.text(row, ID_COLUMN));
            String radiusText = ModCsv.text(row, RADIUS_COLUMN);
            if (definition == null || SubroutineKind.of(definition) != SubroutineKind.UNIQUE || radiusText.isEmpty()) {
                return;
            }
            RadiusSize size = RadiusSize.byDataKeyOrNull(radiusText);
            if (size == null) {
                LOG.error(radiusProblem(definition.id(), radiusText) + ", so it has no radius");
                return;
            }
            sizes.put(definition.id(), size);
        });
        return Collections.unmodifiableMap(sizes);
    }

    static String radiusProblem(String definitionId, String radiusText) {
        return definitionId + " has radius \"" + radiusText + "\"; expected one of " + RadiusSize.dataKeys() + ", or blank for none";
    }

    public static RadiusSize sizeOf(String definitionId) {
        return definitionId == null ? null : SIZES_BY_ID.get().get(ItemIdAliases.currentId(definitionId));
    }

    public static void clear() {
        SIZES_BY_ID.clear();
    }
}
