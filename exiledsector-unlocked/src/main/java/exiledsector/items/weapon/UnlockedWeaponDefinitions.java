package exiledsector.items.weapon;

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

public final class UnlockedWeaponDefinitions {

    public static final String UNIQUES_PATH = ExiledSector.configPath("unique_weapons.csv");
    public static final String COMMON_ID = "unlocked_weapon_common";
    public static final String RARE_ID = "unlocked_weapon_rare";
    static final String ROLLED_NAME = "DRM-unlocked weapon";
    static final String BASE_WEAPON_COLUMN = "base_weapon";
    static final String SOURCE_COLUMN = "source";
    private static final Logger LOG = Logger.getLogger(UnlockedWeaponDefinitions.class);
    private static final AtomicReference<Map<String, String>> UNIQUE_BASE_WEAPON_BY_ID = new AtomicReference<>(Map.of());

    private UnlockedWeaponDefinitions() {
    }

    public static void load() {
        try {
            register(ModCsv.rowsOrEmpty("id", UNIQUES_PATH, LOG));
        } catch (JSONException e) {
            LOG.error("Failed to load " + UNIQUES_PATH, e);
        }
    }

    public static void register(JSONArray uniqueRows) throws JSONException {
        List<ItemDefinition> definitions = new ArrayList<>(List.of(rolled(COMMON_ID), rolled(RARE_ID)));
        Map<String, String> uniqueBaseWeapons = new LinkedHashMap<>();
        CsvRows.forEachRow(uniqueRows, UNIQUES_PATH, LOG, (index, row) -> {
            String definitionId = ItemDefinition.definitionId(row);
            String baseWeaponId = ModCsv.text(row, BASE_WEAPON_COLUMN);
            if (baseWeaponId.isEmpty()) {
                throw new IllegalArgumentException(definitionId + " has no " + BASE_WEAPON_COLUMN);
            }
            if (UnlockedWeaponSpecs.baseSpec(baseWeaponId) == null) {
                LOG.info("[ExiledSector] Unique weapon " + definitionId + " is not registered: its base weapon " + baseWeaponId + " is not installed");
                return;
            }
            if (uniqueBaseWeapons.containsKey(definitionId) || definitionId.equals(COMMON_ID) || definitionId.equals(RARE_ID)) {
                throw new IllegalArgumentException(definitionId + " is already defined");
            }
            List<PoolEntry> lines = ItemDefinition.parsePool(definitionId, ModCsv.text(row, ItemDefinition.UNIQUE_LINES_COLUMN),
                    ModifierSlot.UNIQUE, ModifierScope.WEAPON);
            ItemDefinition.rejectRepeats(lines, List.of());
            definitions.add(ItemDefinition.parseCommon(row, null, ItemType.WEAPON, ItemDefinition.Pools.unique(lines), null, true,
                    UniqueSource.parseList(ModCsv.text(row, SOURCE_COLUMN))));
            uniqueBaseWeapons.put(definitionId, baseWeaponId);
        });
        ItemDefinitions.registerOwnType(ItemType.WEAPON, definitions);
        UNIQUE_BASE_WEAPON_BY_ID.set(Collections.unmodifiableMap(uniqueBaseWeapons));
    }

    private static ItemDefinition rolled(String definitionId) {
        return new ItemDefinition(definitionId, null, ROLLED_NAME, ItemDefinition.FALLBACK_ICON, 1f, false, "",
                WeaponModifierPool.rollableOn(WeaponModifierPool.prefixes(), null), WeaponModifierPool.rollableOn(WeaponModifierPool.suffixes(), null), "",
                ItemType.WEAPON, null, List.of(), ItemDefinition.NO_SOCKET_LIMIT);
    }

    public static ItemDefinition forRarity(ItemRarity rarity) {
        return switch (rarity) {
            case COMMON -> ItemDefinitions.get(COMMON_ID);
            case RARE -> ItemDefinitions.get(RARE_ID);
            case UNIQUE -> null;
        };
    }

    public static String uniqueBaseWeaponId(String definitionId) {
        return definitionId == null ? null : UNIQUE_BASE_WEAPON_BY_ID.get().get(definitionId);
    }

    public static List<String> uniqueIds() {
        return List.copyOf(UNIQUE_BASE_WEAPON_BY_ID.get().keySet());
    }
}
