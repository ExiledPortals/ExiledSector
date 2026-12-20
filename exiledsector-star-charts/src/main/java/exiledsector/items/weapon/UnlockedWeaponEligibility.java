package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

public final class UnlockedWeaponEligibility {

    public static final String EXCLUSIONS_PATH = ExiledSector.configPath("unlocked_weapon_exclusions.csv");
    public static final String WEAPON_COLUMN = "weapon";
    private static final Set<WeaponType> WRAPPED_TYPES = EnumSet.of(WeaponType.BALLISTIC, WeaponType.ENERGY, WeaponType.MISSILE);
    private static final Logger LOG = Logger.getLogger(UnlockedWeaponEligibility.class);
    private static final CsvTable<Set<String>> EXCLUDED_WEAPON_IDS =
            new CsvTable<>(EXCLUSIONS_PATH, WEAPON_COLUMN, LOG, Set.of(), (csv, rows) -> parseIds(rows));

    private UnlockedWeaponEligibility() {
    }

    public static void load() {
        EXCLUDED_WEAPON_IDS.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        EXCLUDED_WEAPON_IDS.register(rows);
    }

    private static Set<String> parseIds(JSONArray rows) throws JSONException {
        Set<String> weaponIds = new HashSet<>();
        CsvRows.forEachIdRow(rows, WEAPON_COLUMN, (weaponId, row) -> weaponIds.add(weaponId));
        return Set.copyOf(weaponIds);
    }

    public static boolean excluded(String weaponId) {
        return weaponId != null && EXCLUDED_WEAPON_IDS.get().contains(weaponId);
    }

    public static boolean canWrap(WeaponSpecAPI spec) {
        if (spec == null || spec.getWeaponId() == null || UnlockedWeaponSpecs.isUnlockedWeaponId(spec.getWeaponId()) || excluded(spec.getWeaponId())) {
            return false;
        }
        if (!WRAPPED_TYPES.contains(spec.getType()) || spec.getAIHints().contains(AIHints.SYSTEM)) {
            return false;
        }
        return !spec.getTags().contains(Tags.NO_DROP);
    }
}
