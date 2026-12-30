package exiledsector.skills.npc.weapon;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcWeaponOverrides {

    public static final String DATA_PATH = ExiledSector.configPath("npc_weapon_overrides.csv");
    public static final String WEAPON_COLUMN = "weapon";
    private static final String FAMILY_COLUMN = "family";
    private static final Set<NpcWeaponFamily> WEAPON_FAMILIES = EnumSet.complementOf(EnumSet.of(NpcWeaponFamily.STRIKECRAFT));
    private static final List<String> WEAPON_FAMILY_KEYS = WEAPON_FAMILIES.stream().map(EnumKeys::key).toList();
    private static final Logger LOG = Logger.getLogger(NpcWeaponOverrides.class);
    private static final CsvTable<Map<String, NpcWeaponOverride>> OVERRIDES_BY_WEAPON = new CsvTable<>(DATA_PATH, WEAPON_COLUMN, LOG, Map.of(),
            NpcWeaponOverrides::parseTable);

    private NpcWeaponOverrides() {
    }

    public static void load() {
        OVERRIDES_BY_WEAPON.load();
        NpcWeaponProfiles.clearCache();
    }

    private static Map<String, NpcWeaponOverride> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, NpcWeaponOverride> overridesByWeapon = new HashMap<>();
        NpcAxisColumns.reportUnknownColumns(csv, rows, Set.of(WEAPON_COLUMN, FAMILY_COLUMN, NpcWeaponProperty.SHIELD_SPIKE));
        CsvRows.forEachIdRow(rows, WEAPON_COLUMN, (weaponId, row) -> {
            String familyText = ModCsv.text(row, FAMILY_COLUMN);
            NpcWeaponFamily parsedFamily = EnumKeys.parse(NpcWeaponFamily.class, familyText);
            NpcWeaponFamily family = WEAPON_FAMILIES.contains(parsedFamily) ? parsedFamily : null;
            if (!familyText.isEmpty() && family == null) {
                csv.problem(weaponId, FAMILY_COLUMN, familyText + " (expected one of " + WEAPON_FAMILY_KEYS + ")");
            }
            NpcWeaponOverride override = new NpcWeaponOverride(family, NpcAxisColumns.scores(csv, row, weaponId),
                    NpcAxisColumns.score(csv, row, weaponId, NpcWeaponProperty.SHIELD_SPIKE));
            if (override.isEmpty()) {
                csv.skipRow(weaponId, "it overrides neither the family, " + NpcWeaponProperty.SHIELD_SPIKE + " nor any axis " + NpcWeaponAxis.ids());
                return;
            }
            overridesByWeapon.put(weaponId, override);
        });
        return Map.copyOf(overridesByWeapon);
    }

    static NpcWeaponOverride overrideFor(String weaponId) {
        return weaponId == null ? null : OVERRIDES_BY_WEAPON.get().get(weaponId);
    }
}
