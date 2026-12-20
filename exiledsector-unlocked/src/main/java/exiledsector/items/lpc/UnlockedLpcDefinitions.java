package exiledsector.items.lpc;

import exiledsector.ExiledSector;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.unlocked.UnlockedDefinitions;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class UnlockedLpcDefinitions {

    public static final String UNIQUES_PATH = ExiledSector.configPath("unique_lpcs.csv");
    public static final String COMMON_ID = "unlocked_lpc_common";
    public static final String RARE_ID = "unlocked_lpc_rare";
    static final String ROLLED_NAME = "DRM-unlocked LPC";
    static final String BASE_WING_COLUMN = "base_wing";
    static final UnlockedDefinitions DEFINITIONS = new UnlockedDefinitions(new UnlockedDefinitions.Shape(ItemType.LPC, ModifierScope.LPC,
            UNIQUES_PATH, COMMON_ID, RARE_ID, ROLLED_NAME, BASE_WING_COLUMN, LpcModifierPool.POOL,
            baseWingId -> UnlockedLpcSpecs.baseSpec(baseWingId) != null, "Unique LPC"));

    private UnlockedLpcDefinitions() {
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

    public static String uniqueBaseWingId(String definitionId) {
        return DEFINITIONS.uniqueBaseId(definitionId);
    }

    public static List<String> uniqueIds() {
        return DEFINITIONS.uniqueIds();
    }
}
