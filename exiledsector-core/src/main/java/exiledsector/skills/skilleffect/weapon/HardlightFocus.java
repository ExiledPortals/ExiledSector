package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

public final class HardlightFocus {

    public static final String DAMAGE_PERCENT_PER_RANGE_KEY = "exiledSector_hardlightFocusDamagePercentPerRange";
    static final float SMALL_RANGE_CAP = 500f;
    static final float MEDIUM_RANGE_CAP = 600f;
    static final float LARGE_RANGE_CAP = 700f;
    static final float RANGE_STEP = 100f;
    static final float MEDIUM_DAMAGE_SHARE = 2f / 3f;
    static final float LARGE_DAMAGE_SHARE = 0.5f;

    private HardlightFocus() {
    }

    public static float shipPercentPerStep(MutableShipStatsAPI stats) {
        return stats == null ? 0f : stats.getDynamic().getValue(DAMAGE_PERCENT_PER_RANGE_KEY, 0f);
    }

    public static float damagePercent(WeaponSpecAPI weaponSpec, float smallPercentPerStep) {
        return excessRange(weaponSpec) / RANGE_STEP * smallPercentPerStep * damageShare(weaponSpec.getSize());
    }

    public static float excessRange(WeaponSpecAPI weaponSpec) {
        return Math.max(0f, weaponSpec.getMaxRange() - rangeCap(weaponSpec.getSize()));
    }

    static float rangeCap(WeaponSize size) {
        if (size == WeaponSize.LARGE) {
            return LARGE_RANGE_CAP;
        }
        return size == WeaponSize.MEDIUM ? MEDIUM_RANGE_CAP : SMALL_RANGE_CAP;
    }

    private static float damageShare(WeaponSize size) {
        if (size == WeaponSize.LARGE) {
            return LARGE_DAMAGE_SHARE;
        }
        return size == WeaponSize.MEDIUM ? MEDIUM_DAMAGE_SHARE : 1f;
    }
}
