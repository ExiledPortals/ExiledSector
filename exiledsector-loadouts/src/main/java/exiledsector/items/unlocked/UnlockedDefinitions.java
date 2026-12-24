package exiledsector.items.unlocked;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.drop.UniqueSource;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.ModifierSlot;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

public final class UnlockedDefinitions {

    public static final String SOURCE_COLUMN = "source";
    private static final Logger LOG = Logger.getLogger(UnlockedDefinitions.class);

    public record Shape(ItemType itemType, ModifierScope scope, String uniquesPath, String commonId, String rareId, String rolledName,
                        String baseColumn, UnlockedModifierPool<?> pool, Predicate<String> baseInstalled, String uniqueNoun) {
    }

    private final Shape shape;
    private final AtomicReference<Map<String, String>> uniqueBaseIdsById = new AtomicReference<>(Map.of());

    public UnlockedDefinitions(Shape shape) {
        this.shape = shape;
    }

    public ItemType itemType() {
        return shape.itemType();
    }

    public boolean baseInstalled(String baseId) {
        return shape.baseInstalled().test(baseId);
    }

    public String uniquesPath() {
        return shape.uniquesPath();
    }

    public String baseColumn() {
        return shape.baseColumn();
    }

    public String commonId() {
        return shape.commonId();
    }

    public String rareId() {
        return shape.rareId();
    }

    public void load() {
        try {
            register(ModCsv.rowsOrEmpty("id", shape.uniquesPath(), LOG));
        } catch (JSONException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Failed to load " + shape.uniquesPath(), e);
        }
    }

    public void register(JSONArray uniqueRows) throws JSONException {
        List<ItemDefinition> definitions = new ArrayList<>(List.of(rolled(shape.commonId()), rolled(shape.rareId())));
        Map<String, String> uniqueBaseIds = new LinkedHashMap<>();
        CsvRows.forEachRow(uniqueRows, shape.uniquesPath(), LOG, (index, row) -> {
            String definitionId = ItemDefinition.definitionId(row);
            String baseId = ModCsv.text(row, shape.baseColumn());
            if (baseId.isEmpty()) {
                throw new IllegalArgumentException(definitionId + " has no " + shape.baseColumn());
            }
            if (!shape.baseInstalled().test(baseId)) {
                LOG.info(ExiledSector.LOG_PREFIX + shape.uniqueNoun() + " " + definitionId + " is not registered: its base " + baseId + " is not installed");
                return;
            }
            if (uniqueBaseIds.containsKey(definitionId) || definitionId.equals(shape.commonId()) || definitionId.equals(shape.rareId())) {
                throw new IllegalArgumentException(definitionId + " is already defined");
            }
            List<PoolEntry> lines = ItemDefinition.parsePool(definitionId, ModCsv.text(row, ItemDefinition.UNIQUE_LINES_COLUMN),
                    ModifierSlot.UNIQUE, shape.scope());
            ItemDefinition.rejectRepeats(lines, List.of());
            definitions.add(ItemDefinition.parseCommon(row, null, shape.itemType(), ItemDefinition.Pools.unique(lines), null, true,
                    UniqueSource.parseList(ModCsv.text(row, SOURCE_COLUMN))));
            uniqueBaseIds.put(definitionId, baseId);
        });
        ItemDefinitions.registerOwnType(shape.itemType(), definitions);
        uniqueBaseIdsById.set(Collections.unmodifiableMap(uniqueBaseIds));
    }

    private ItemDefinition rolled(String definitionId) {
        return shape.pool().rolledDefinition(definitionId, shape.rolledName());
    }

    public ItemDefinition forRarity(ItemRarity rarity) {
        return switch (rarity) {
            case COMMON -> ItemDefinitions.get(shape.commonId());
            case RARE -> ItemDefinitions.get(shape.rareId());
            case UNIQUE -> null;
        };
    }

    public String uniqueBaseId(String definitionId) {
        return definitionId == null ? null : uniqueBaseIdsById.get().get(definitionId);
    }

    public List<String> uniqueIds() {
        return List.copyOf(uniqueBaseIdsById.get().keySet());
    }
}
