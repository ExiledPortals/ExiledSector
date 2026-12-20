package exiledsector.items.weapon;

import exiledsector.ExiledSector;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.unlocked.UnlockedDefinitions;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class UnlockedWeaponDefinitions {

    public static final String UNIQUES_PATH = ExiledSector.configPath("unique_weapons.csv");
    public static final String COMMON_ID = "unlocked_weapon_common";
    public static final String RARE_ID = "unlocked_weapon_rare";
    static final String ROLLED_NAME = "DRM-unlocked weapon";
    static final String BASE_WEAPON_COLUMN = "base_weapon";
    static final UnlockedDefinitions DEFINITIONS = new UnlockedDefinitions(new UnlockedDefinitions.Shape(ItemType.WEAPON, ModifierScope.WEAPON,
            UNIQUES_PATH, COMMON_ID, RARE_ID, ROLLED_NAME, BASE_WEAPON_COLUMN, WeaponModifierPool.POOL,
            baseWeaponId -> UnlockedWeaponSpecs.baseSpec(baseWeaponId) != null, "Unique weapon"));

    private UnlockedWeaponDefinitions() {
    }

    public static void load() {
        DEFINITIONS.load();
    }

    public static void register(JSONArray uniqueRows) throws JSONException {
        DEFINITIONS.register(uniqueRows);
    }

    public static ItemDefinition forRarity(ItemRarity rarity) {
        return DEFINITIONS.forRarity(rarity);
    }

    public static String uniqueBaseWeaponId(String definitionId) {
        return DEFINITIONS.uniqueBaseId(definitionId);
    }

    public static List<String> uniqueIds() {
        return DEFINITIONS.uniqueIds();
    }
}
