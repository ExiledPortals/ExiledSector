package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcOutlierWeapons {

    public static final String DATA_PATH = ExiledSector.configPath("npc_outlier_allow_list.csv");
    public static final String WEAPON_COLUMN = "weapon";
    public static final float OUTLIER_MULT = 3f;
    public static final float ENGAGEMENT_SECONDS = 120f;
    static final Map<WeaponSize, VanillaHighest> GUN_HIGHEST = new EnumMap<>(Map.of(
            WeaponSize.SMALL, new VanillaHighest(125f, 1000f, 1200f),
            WeaponSize.MEDIUM, new VanillaHighest(71.43f, 1000f, 2000f),
            WeaponSize.LARGE, new VanillaHighest(29.03f, 1200f, 2500f)));
    static final Map<WeaponSize, VanillaHighest> MISSILE_HIGHEST = new EnumMap<>(Map.of(
            WeaponSize.SMALL, new VanillaHighest(2666.67f, 2500f, 4000f),
            WeaponSize.MEDIUM, new VanillaHighest(3000f, 4000f, 4500f),
            WeaponSize.LARGE, new VanillaHighest(6666.67f, 4000f, 8000f)));
    private static final Logger LOG = Logger.getLogger(NpcOutlierWeapons.class);
    private static final CsvTable<Set<String>> ALLOWED_WEAPON_IDS = CsvTable.idSet(DATA_PATH, WEAPON_COLUMN, LOG);

    public enum Stat { DAMAGE_PER_OP, RANGE, BURST }

    public record VanillaHighest(float damagePerOp, float range, float burst) {

        public float of(Stat stat) {
            return switch (stat) {
                case DAMAGE_PER_OP -> damagePerOp;
                case RANGE -> range;
                case BURST -> burst;
            };
        }
    }

    public record Flag(Stat stat, float value, float vanillaHighest) {

        public float timesVanillaHighest() {
            return value / vanillaHighest;
        }
    }

    private NpcOutlierWeapons() {
    }

    public static void load() {
        ALLOWED_WEAPON_IDS.load();
    }

    public static CsvTable<Set<String>> allowList() {
        return ALLOWED_WEAPON_IDS;
    }

    public static boolean keptOut(WeaponSpecAPI weapon) {
        return weapon != null && !allowListed(weapon.getWeaponId()) && !flagsOf(weapon).isEmpty();
    }

    public static boolean allowListed(String weaponId) {
        return ALLOWED_WEAPON_IDS.get().contains(weaponId);
    }

    public static List<Flag> flagsOf(WeaponSpecAPI weapon) {
        VanillaHighest highest = highestFor(weapon);
        List<Flag> flags = new ArrayList<>();
        if (highest == null) {
            return flags;
        }
        for (Stat stat : Stat.values()) {
            float value = measure(weapon, stat);
            if (Float.isFinite(value) && value > OUTLIER_MULT * highest.of(stat)) {
                flags.add(new Flag(stat, value, highest.of(stat)));
            }
        }
        return flags;
    }

    public static VanillaHighest highestFor(WeaponSpecAPI weapon) {
        WeaponSize size = weapon == null ? null : weapon.getSize();
        if (size == null) {
            return null;
        }
        return isMissile(weapon) ? MISSILE_HIGHEST.get(size) : GUN_HIGHEST.get(size);
    }

    public static boolean isMissile(WeaponSpecAPI weapon) {
        return weapon.getType() == WeaponType.MISSILE;
    }

    public static float measure(WeaponSpecAPI weapon, Stat stat) {
        DerivedWeaponStatsAPI derived = weapon.getDerivedStats();
        return switch (stat) {
            case DAMAGE_PER_OP -> damagePerOp(weapon, derived);
            case RANGE -> weapon.getMaxRange();
            case BURST -> derived == null ? Float.NaN : Math.max(derived.getBurstDamage(), derived.getDamagePerShot());
        };
    }

    private static float damagePerOp(WeaponSpecAPI weapon, DerivedWeaponStatsAPI derived) {
        float ordnancePoints = weapon.getOrdnancePointCost(null);
        if (derived == null || ordnancePoints <= 0f) {
            return Float.NaN;
        }
        float damage = isMissile(weapon) && weapon.usesAmmo()
                ? derived.getDamagePerShot() * (weapon.getMaxAmmo() + Math.max(weapon.getAmmoPerSecond(), 0f) * ENGAGEMENT_SECONDS)
                : Math.max(derived.getSustainedDps(), 0f) * (isMissile(weapon) ? ENGAGEMENT_SECONDS : 1f);
        return damage / ordnancePoints;
    }
}
