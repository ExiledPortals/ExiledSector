package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.Random;

public final class CriticalHits {

    public static final float BASE_DAMAGE_BONUS_PERCENT = 10f;
    public static final float ARMOR_COUNTED_SHARE = 0f;
    public static final String LUCKY_CHANCE_KEY = "exiledSector_CRITICAL_HIT_LUCKY_CHANCE";
    public static final String UNSTABLE_FRAGMENT_KEY = "exiledSector_CRITICAL_HIT_UNSTABLE_FRAGMENT";
    public static final String NO_EXTRA_DAMAGE_KEY = "exiledSector_CRITICAL_HIT_NO_EXTRA_DAMAGE";
    public static final String STRIKECRAFT_USE_CARRIER_KEY = "exiledSector_CRITICAL_HIT_STRIKECRAFT_USE_CARRIER";

    private static final WeaponScope[] SCOPES = WeaponScope.values();

    public enum Stat {
        CHANCE(0f, true),
        DAMAGE_BONUS(BASE_DAMAGE_BONUS_PERCENT, true),
        CHANCE_AGAINST_HELPLESS(0f, true),
        EMP_SHARE(0f, true),
        EXTRA_DAMAGE_TAKEN(0f, false),
        EXTRA_DAMAGE_TAKEN_ON_SHIELDS(0f, false);

        private final float basePercent;
        private final boolean dealerSide;
        private final String[] keysByScope = new String[SCOPES.length];

        Stat(float basePercent, boolean dealerSide) {
            this.basePercent = basePercent;
            this.dealerSide = dealerSide;
            for (WeaponScope scope : SCOPES) {
                keysByScope[scope.ordinal()] = "exiledSector_CRITICAL_HIT_" + name() + "_" + scope.name();
            }
        }

        public boolean dealerSide() {
            return dealerSide;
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

    public static float chancePercent(MutableShipStatsAPI stats, WeaponAPI weapon, CombatEntityAPI target) {
        float targetFlat = target instanceof ShipAPI ship && HelplessShipDamageListener.isHelpless(ship)
                ? pooledPercent(stats, weapon, Stat.CHANCE_AGAINST_HELPLESS) : 0f;
        return Math.min(100f, Math.max(0f, pooledPercent(stats, weapon, Stat.CHANCE, targetFlat)));
    }

    public static float empSharePercent(MutableShipStatsAPI stats, WeaponAPI weapon) {
        return Math.max(0f, pooledPercent(stats, weapon, Stat.EMP_SHARE));
    }

    public static float extraDamageTakenMult(CombatEntityAPI target, boolean shieldHit) {
        MutableShipStatsAPI targetStats = target instanceof ShipAPI ship ? ship.getMutableStats() : null;
        if (targetStats == null) {
            return 1f;
        }
        StatBonus taken = Stat.EXTRA_DAMAGE_TAKEN.bonus(targetStats, WeaponScope.ALL);
        float increasedPercent = taken.getPercentMod();
        float more = taken.getMult();
        if (shieldHit) {
            StatBonus takenOnShields = Stat.EXTRA_DAMAGE_TAKEN_ON_SHIELDS.bonus(targetStats, WeaponScope.ALL);
            increasedPercent += takenOnShields.getPercentMod();
            more *= takenOnShields.getMult();
        }
        return Math.max(0f, 1f + increasedPercent / 100f) * more;
    }

    public static float damageBonusPercent(MutableShipStatsAPI stats, WeaponAPI weapon) {
        return Math.max(0f, pooledPercent(stats, weapon, Stat.DAMAGE_BONUS));
    }

    static MutableShipStatsAPI chanceAndMultiplierStats(ShipAPI dealer) {
        ShipAPI carrier = dealer.isFighter() ? CombatQueries.carrierOf(dealer) : null;
        if (carrier != null && carrier.getMutableStats().getDynamic().getMod(STRIKECRAFT_USE_CARRIER_KEY).getFlatBonus() > 0f) {
            return carrier.getMutableStats();
        }
        return dealer.getMutableStats();
    }

    static boolean hasLuckyChance(MutableShipStatsAPI stats) {
        return stats.getDynamic().getMod(LUCKY_CHANCE_KEY).getFlatBonus() > 0f;
    }

    static boolean launchesUnstableFragment(MutableShipStatsAPI stats) {
        return stats.getDynamic().getMod(UNSTABLE_FRAGMENT_KEY).getFlatBonus() > 0f;
    }

    static boolean dealsNoExtraDamage(MutableShipStatsAPI stats) {
        return stats.getDynamic().getMod(NO_EXTRA_DAMAGE_KEY).getFlatBonus() > 0f;
    }

    static boolean rollsCritical(Random random, float chancePercent, boolean lucky) {
        boolean firstRoll = Chance.roll(random, chancePercent);
        return firstRoll || lucky && Chance.roll(random, chancePercent);
    }

    static float hitStrengthMult(float damageMult) {
        return (float) Math.pow(damageMult, ARMOR_COUNTED_SHARE - 1f);
    }

    private static float pooledPercent(MutableShipStatsAPI stats, WeaponAPI weapon, Stat stat) {
        return pooledPercent(stats, weapon, stat, 0f);
    }

    private static float pooledPercent(MutableShipStatsAPI stats, WeaponAPI weapon, Stat stat, float extraFlat) {
        float flat = stat.basePercent + extraFlat;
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
