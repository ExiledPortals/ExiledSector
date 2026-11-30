package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;

public final class CriticalHits {

    public static final float BASE_DAMAGE_BONUS_PERCENT = 10f;
    public static final float ARMOR_COUNTED_SHARE = 0f;

    private static final WeaponScope[] SCOPES = WeaponScope.values();

    public enum Stat {
        CHANCE(0f),
        DAMAGE_BONUS(BASE_DAMAGE_BONUS_PERCENT);

        private final float basePercent;
        private final String[] keysByScope = new String[SCOPES.length];

        Stat(float basePercent) {
            this.basePercent = basePercent;
            for (WeaponScope scope : SCOPES) {
                keysByScope[scope.ordinal()] = "exiledSector_CRITICAL_HIT_" + name() + "_" + scope.name();
            }
        }

        public String key(WeaponScope scope) {
            return keysByScope[scope.ordinal()];
        }

        public StatBonus bonus(MutableShipStatsAPI stats, WeaponScope scope) {
            return stats.getDynamic().getMod(key(scope));
        }
    }

    private CriticalHits() {
    }

    public static void install(ShipAPI ship) {
        SkillEffectSupport.ensureListener(ship, CriticalHitListener.class, CriticalHitListener::new);
    }

    public static float chancePercent(MutableShipStatsAPI stats, WeaponAPI weapon) {
        return Math.min(100f, Math.max(0f, pooledPercent(stats, weapon, Stat.CHANCE)));
    }

    public static float damageMult(MutableShipStatsAPI stats, WeaponAPI weapon) {
        return 1f + damageBonusPercent(stats, weapon) / 100f;
    }

    public static float damageBonusPercent(MutableShipStatsAPI stats, WeaponAPI weapon) {
        return Math.max(0f, pooledPercent(stats, weapon, Stat.DAMAGE_BONUS));
    }

    static float hitStrengthMult(float damageMult) {
        return (float) Math.pow(damageMult, ARMOR_COUNTED_SHARE - 1f);
    }

    private static float pooledPercent(MutableShipStatsAPI stats, WeaponAPI weapon, Stat stat) {
        float flat = stat.basePercent;
        float increasedPercent = 0f;
        float more = 1f;
        for (WeaponScope scope : SCOPES) {
            if (scope.matches(weapon)) {
                StatBonus bonus = stat.bonus(stats, scope);
                flat += bonus.getFlatBonus();
                increasedPercent += bonus.getPercentMod();
                more *= bonus.getMult();
            }
        }
        return flat * Math.max(0f, 1f + increasedPercent / 100f) * more;
    }
}
