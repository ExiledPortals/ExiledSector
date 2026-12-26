package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;

import java.util.Collections;
import java.util.Set;

public final class NpcSplashStops {

    public static final String DATA_PATH = ExiledSector.configPath("npc_splash_exclusions.csv");
    public static final String WEAPON_COLUMN = "weapon";
    public static final String WING_DATA_PATH = ExiledSector.configPath("npc_wing_splash_exclusions.csv");
    public static final String WING_COLUMN = "wing";
    public static final Set<String> STOP_TAGS = Set.of("restricted", "no_drop", "omega", "threat", "dweller");
    private static final Logger LOG = Logger.getLogger(NpcSplashStops.class);
    private static final CsvTable<Set<String>> EXCLUDED_WEAPON_IDS = CsvTable.idSet(DATA_PATH, WEAPON_COLUMN, LOG);
    private static final CsvTable<Set<String>> EXCLUDED_WING_IDS = CsvTable.idSet(WING_DATA_PATH, WING_COLUMN, LOG);

    private NpcSplashStops() {
    }

    public static void load() {
        EXCLUDED_WEAPON_IDS.load();
        EXCLUDED_WING_IDS.load();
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
        return tags != null && !Collections.disjoint(tags, STOP_TAGS);
    }
}
