package exiledsector.skills.npc.weapon;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class NpcWeaponOverrides {

    public static final String DATA_PATH = "data/config/exiledSector/npc_weapon_overrides.csv";
    public static final String WEAPON_COLUMN = "weapon";
    private static final String FAMILY_COLUMN = "family";
    private static final Logger LOG = Logger.getLogger(NpcWeaponOverrides.class);
    private static final CsvTable<Map<String, NpcWeaponOverride>> OVERRIDES_BY_WEAPON = new CsvTable<>(DATA_PATH, WEAPON_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private NpcWeaponOverrides() {
    }

    public static void load() {
        OVERRIDES_BY_WEAPON.load();
        NpcWeaponProfiles.clearCache();
    }

    private static Map<String, NpcWeaponOverride> parseTable(JSONArray rows) throws JSONException {
        Map<String, NpcWeaponOverride> overridesByWeapon = new HashMap<>();
        NpcAxisColumns.warnAboutUnknownColumns(rows, Set.of(WEAPON_COLUMN, FAMILY_COLUMN), DATA_PATH, LOG);
        CsvRows.forEachIdRow(rows, WEAPON_COLUMN, (weaponId, row) -> {
            String familyText = ModCsv.text(row, FAMILY_COLUMN);
            NpcWeaponFamily family = EnumKeys.parse(NpcWeaponFamily.class, familyText);
            if (!familyText.isEmpty() && family == null) {
                LOG.warn("Ignoring family '" + familyText + "' for " + weaponId + " in " + DATA_PATH + ": expected one of "
                        + EnumKeys.keys(NpcWeaponFamily.class));
            }
            NpcWeaponOverride override = new NpcWeaponOverride(family, NpcAxisColumns.scores(row, weaponId, DATA_PATH, LOG));
            if (override.isEmpty()) {
                LOG.warn("Ignoring " + weaponId + " in " + DATA_PATH + ": it overrides neither the family nor any axis " + NpcWeaponAxis.ids());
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
