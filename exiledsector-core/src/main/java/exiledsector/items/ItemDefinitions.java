package exiledsector.items;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import java.util.List;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

public final class ItemDefinitions {

    private static final String ID_COLUMN = "id";
    private static final Logger LOG = Logger.getLogger(ItemDefinitions.class);
    private static final AtomicReference<Map<String, ItemDefinition>> BY_ID = new AtomicReference<>(Map.of());
    private static final Map<ItemType, Map<String, ItemDefinition>> OWN_TYPES_BY_TYPE = new ConcurrentHashMap<>();

    private ItemDefinitions() {
    }

    public static void load() {
        Map<String, JSONArray> rowsByPath = new LinkedHashMap<>();
        for (ItemTypeSupport support : ItemTypes.all()) {
            if (support.definitionsPath() != null) {
                rowsByPath.put(support.definitionsPath(), ModCsv.rowsOrEmpty(ID_COLUMN, support.definitionsPath(), LOG));
            }
        }
        try {
            register(rowsByPath);
        } catch (JSONException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Failed to load the item definitions", e);
        }
    }

    public static void register(Map<String, JSONArray> rowsByPath) throws JSONException {
        Map<String, ItemDefinition> loaded = new LinkedHashMap<>();
        for (ItemTypeSupport support : ItemTypes.all()) {
            JSONArray rows = support.definitionsPath() == null ? null : rowsByPath.get(support.definitionsPath());
            if (rows != null) {
                addRows(loaded, rows, support.definitionsPath(), support::parseDefinition);
            }
        }
        Set<String> unsupportedPaths = new LinkedHashSet<>(rowsByPath.keySet());
        ItemTypes.all().forEach(support -> unsupportedPaths.remove(support.definitionsPath()));
        if (!unsupportedPaths.isEmpty()) {
            throw new IllegalStateException("No domain loads item definitions from " + unsupportedPaths);
        }
        BY_ID.set(Collections.unmodifiableMap(loaded));
    }

    private static void addRows(Map<String, ItemDefinition> loaded, JSONArray rows, String source,
                                Function<JSONObject, ItemDefinition> parser) throws JSONException {
        CsvRows.forEachRow(rows, source, LOG, (index, row) -> {
            ItemDefinition definition = parser.apply(row);
            if (!ItemVolumes.loads(definition)) {
                return;
            }
            if (loaded.putIfAbsent(definition.id(), definition) != null) {
                throw new IllegalArgumentException(definition.id() + " is already defined");
            }
        });
    }

    public static void register(Collection<ItemDefinition> definitions) {
        Map<String, ItemDefinition> loaded = new LinkedHashMap<>();
        definitions.forEach(definition -> loaded.put(definition.id(), definition));
        BY_ID.set(Collections.unmodifiableMap(loaded));
    }

    public static void registerOwnType(ItemType type, Collection<ItemDefinition> definitions) {
        Map<String, ItemDefinition> loaded = new LinkedHashMap<>();
        for (ItemDefinition definition : definitions) {
            if (definition.type() != type) {
                throw new IllegalArgumentException(definition.id() + " is not a " + type.id() + " item");
            }
            loaded.put(definition.id(), definition);
        }
        OWN_TYPES_BY_TYPE.put(type, Collections.unmodifiableMap(loaded));
    }

    public static boolean isOwnType(ItemType type) {
        return OWN_TYPES_BY_TYPE.containsKey(type);
    }

    public static ItemDefinition get(String definitionId) {
        if (definitionId == null) {
            return null;
        }
        String currentId = ItemIdAliases.currentId(definitionId);
        ItemDefinition shipItem = BY_ID.get().get(currentId);
        if (shipItem != null) {
            return shipItem;
        }
        for (Map<String, ItemDefinition> ownType : OWN_TYPES_BY_TYPE.values()) {
            ItemDefinition definition = ownType.get(currentId);
            if (definition != null) {
                return definition;
            }
        }
        return null;
    }

    public static Collection<ItemDefinition> all() {
        return BY_ID.get().values();
    }

    public static Collection<ItemDefinition> ofType(ItemType type) {
        Map<String, ItemDefinition> ownType = OWN_TYPES_BY_TYPE.get(type);
        if (ownType != null) {
            return ownType.values();
        }
        return BY_ID.get().values().stream().filter(definition -> definition.type() == type).toList();
    }

    public static List<ItemDefinition> sectionItems() {
        return BY_ID.get().values().stream().filter(ItemDefinition::isSectionItem).toList();
    }

    public static List<ItemDefinition> ofHullItemType(HullItemType hullItemType) {
        return BY_ID.get().values().stream().filter(definition -> definition.hullItemType() == hullItemType).toList();
    }
}
