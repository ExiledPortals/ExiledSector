package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class NpcSplashStops {

    public static final String DATA_PATH = "data/config/exiledSector/npc_splash_exclusions.csv";
    public static final String WEAPON_COLUMN = "weapon";
    public static final String WING_DATA_PATH = "data/config/exiledSector/npc_wing_splash_exclusions.csv";
    public static final String WING_COLUMN = "wing";
    public static final Set<String> STOP_TAGS = Set.of("restricted", "no_drop", "omega", "threat", "dweller");
    private static final Logger LOG = Logger.getLogger(NpcSplashStops.class);
    private static final CsvTable<Set<String>> EXCLUDED_WEAPON_IDS = new CsvTable<>(DATA_PATH, WEAPON_COLUMN, LOG, Set.of(),
            (csv, rows) -> parseTable(rows, WEAPON_COLUMN));
    private static final CsvTable<Set<String>> EXCLUDED_WING_IDS = new CsvTable<>(WING_DATA_PATH, WING_COLUMN, LOG, Set.of(),
            (csv, rows) -> parseTable(rows, WING_COLUMN));

    private NpcSplashStops() {
    }

    public static void load() {
        EXCLUDED_WEAPON_IDS.load();
        EXCLUDED_WING_IDS.load();
    }

    private static Set<String> parseTable(JSONArray rows, String idColumn) throws JSONException {
        Set<String> excludedIds = new HashSet<>();
        CsvRows.forEachIdRow(rows, idColumn, (excludedId, row) -> excludedIds.add(excludedId));
        return Collections.unmodifiableSet(excludedIds);
    }

    public static boolean stops(WeaponSpecAPI weapon) {
        if (weapon == null || weapon.getWeaponId() == null || EXCLUDED_WEAPON_IDS.get().contains(weapon.getWeaponId())) {
            return true;
        }
        Set<AIHints> hints = weapon.getAIHints();
        if (hints != null && hints.contains(AIHints.SYSTEM) || weapon.getRarity() <= 0f) {
            return true;
        }
        Set<String> tags = weapon.getTags();
        return tags != null && !Collections.disjoint(tags, STOP_TAGS);
    }

    public static boolean stops(FighterWingSpecAPI wing) {
        if (wing == null || wing.getId() == null || EXCLUDED_WING_IDS.get().contains(wing.getId()) || wing.getRarity() <= 0f) {
            return true;
        }
        Set<String> tags = wing.getTags();
        return tags != null && (tags.contains(Tags.AUTOMATED_FIGHTER) || !Collections.disjoint(tags, STOP_TAGS));
    }
}
