package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public enum WeaponCondition {

    MISSILE("missile", spec -> spec.getType() == WeaponType.MISSILE),
    BALLISTIC("ballistic", spec -> spec.getType() == WeaponType.BALLISTIC),
    ENERGY("energy", spec -> spec.getType() == WeaponType.ENERGY),
    BEAM("beam", WeaponSpecAPI::isBeam),
    PROJECTILE("projectile", spec -> !spec.isBeam() && spec.getType() != WeaponType.MISSILE),
    AMMO("ammo", WeaponSpecAPI::usesAmmo),
    REGENERATING("regenerating", spec -> spec.getAmmoPerSecond() > 0f),
    FLUX_COST("flux cost", spec -> spec.getDerivedStats() != null && spec.getDerivedStats().getFluxPerDam() > 0f),
    SPREAD("spread", spec -> spec.getMaxSpread() > 0f),
    CHARGE_UP("charge-up", spec -> spec.getChargeTime() > 0f || spec.isBurstBeam() && spec.getBeamChargeupTime() > 0f),
    GUIDED("guided", WeaponCondition::isGuided),
    POINT_DEFENSE("point defense", spec -> spec.getAIHints().contains(AIHints.PD)),
    SMALL("small", spec -> spec.getSize() == WeaponSize.SMALL),
    MEDIUM("medium", spec -> spec.getSize() == WeaponSize.MEDIUM),
    LARGE("large", spec -> spec.getSize() == WeaponSize.LARGE),
    KINETIC("kinetic", spec -> spec.getDamageType() == DamageType.KINETIC),
    HIGH_EXPLOSIVE("high explosive", spec -> spec.getDamageType() == DamageType.HIGH_EXPLOSIVE),
    ENERGY_DAMAGE("energy damage", spec -> spec.getDamageType() == DamageType.ENERGY),
    FRAGMENTATION("fragmentation", spec -> spec.getDamageType() == DamageType.FRAGMENTATION);

    static final Set<String> UNGUIDED_MISSILE_TYPES = Set.of("ROCKET", "TORPEDO", "BOMB", "BOMB_WITH_SLOW", "BOMB_WITH_ACCEL", "NO_AI",
            "PHASE_MINE", "PHASE_CHARGE");

    private final String id;
    private final Predicate<WeaponSpecAPI> test;

    WeaponCondition(String id, Predicate<WeaponSpecAPI> test) {
        this.id = id;
        this.test = test;
    }

    public String id() {
        return id;
    }

    public boolean holdsFor(WeaponSpecAPI spec) {
        return spec != null && test.test(spec);
    }

    public static WeaponCondition byIdOrNull(String conditionId) {
        for (WeaponCondition condition : values()) {
            if (condition.id.equals(conditionId)) {
                return condition;
            }
        }
        return null;
    }

    public static List<String> ids() {
        return Arrays.stream(values()).map(WeaponCondition::id).toList();
    }

    static boolean isGuided(WeaponSpecAPI spec) {
        if (spec.getType() != WeaponType.MISSILE) {
            return false;
        }
        if (spec.getAIHints().contains(AIHints.HEATSEEKER)) {
            return true;
        }
        if (!(spec.getProjectileSpec() instanceof MissileSpecAPI missileSpec) || UNGUIDED_MISSILE_TYPES.contains(missileSpec.getTypeString())) {
            return false;
        }
        ShipHullSpecAPI missileHull = missileSpec.getHullSpec();
        ShipHullSpecAPI.EngineSpecAPI engine = missileHull == null ? null : missileHull.getEngineSpec();
        return engine != null && engine.getMaxTurnRate() > 0f;
    }
}
