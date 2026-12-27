package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class NpcWeaponCaps {

    public static final String DATA_PATH = ExiledSector.configPath("npc_weapon_caps.csv");
    public static final String WEAPON_COLUMN = "weapon";
    static final String MAX_PER_SHIP_COLUMN = "max_per_ship";
    private static final Logger LOG = Logger.getLogger(NpcWeaponCaps.class);
    private static final CsvTable<Map<String, Integer>> MAX_PER_SHIP_BY_WEAPON = new CsvTable<>(DATA_PATH, WEAPON_COLUMN, LOG, Map.of(),
            NpcWeaponCaps::parseTable);

    private NpcWeaponCaps() {
    }

    public static void load() {
        MAX_PER_SHIP_BY_WEAPON.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return MAX_PER_SHIP_BY_WEAPON.register(rows);
    }

    private static Map<String, Integer> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, Integer> maxPerShipByWeapon = new HashMap<>();
        CsvRows.forEachIdRow(rows, WEAPON_COLUMN, (weaponId, row) -> {
            String maxText = ModCsv.text(row, MAX_PER_SHIP_COLUMN);
            float maxPerShip = CsvRows.numberOrNaN(maxText);
            if (Float.isNaN(maxPerShip) || maxPerShip < 0f || maxPerShip != Math.round(maxPerShip)) {
                csv.skipRow(weaponId, "its " + MAX_PER_SHIP_COLUMN + " '" + maxText + "' is not a whole number of 0 or more");
                return;
            }
            maxPerShipByWeapon.put(weaponId, Math.round(maxPerShip));
        });
        return Map.copyOf(maxPerShipByWeapon);
    }

    public static Integer maxPerShip(String weaponId) {
        return weaponId == null ? null : MAX_PER_SHIP_BY_WEAPON.get().get(weaponId);
    }

    public static String overCapWeaponId(Collection<WeaponSpecAPI> fitted) {
        for (Map.Entry<String, Integer> copies : copiesByWeapon(fitted).entrySet()) {
            Integer maxPerShip = maxPerShip(copies.getKey());
            if (maxPerShip != null && copies.getValue() > maxPerShip) {
                return copies.getKey();
            }
        }
        return null;
    }

    public static int copiesOverCap(Collection<WeaponSpecAPI> fitted) {
        int overCap = 0;
        for (Map.Entry<String, Integer> copies : copiesByWeapon(fitted).entrySet()) {
            Integer maxPerShip = maxPerShip(copies.getKey());
            if (maxPerShip != null) {
                overCap += Math.max(0, copies.getValue() - maxPerShip);
            }
        }
        return overCap;
    }

    public static boolean keeps(Collection<WeaponSpecAPI> before, Collection<WeaponSpecAPI> after) {
        Map<String, Integer> copiesBefore = copiesByWeapon(before);
        for (Map.Entry<String, Integer> copies : copiesByWeapon(after).entrySet()) {
            Integer maxPerShip = maxPerShip(copies.getKey());
            if (maxPerShip != null && copies.getValue() > Math.max(maxPerShip, copiesBefore.getOrDefault(copies.getKey(), 0))) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, Integer> copiesByWeapon(Collection<WeaponSpecAPI> fitted) {
        Map<String, Integer> copiesByWeapon = new TreeMap<>();
        for (WeaponSpecAPI weapon : fitted) {
            copiesByWeapon.merge(weapon.getWeaponId(), 1, Integer::sum);
        }
        return copiesByWeapon;
    }
}
