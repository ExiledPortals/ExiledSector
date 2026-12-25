package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.unlocked.spec.SpecCondition;
import exiledsector.items.unlocked.spec.SpecRequirements;

import java.util.List;
import java.util.function.Predicate;

public enum WeaponCondition implements SpecCondition<WeaponSpecAPI> {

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
    POINT_DEFENSE("point defense", spec -> spec.getAIHints().contains(AIHints.PD)),
    SMALL("small", spec -> spec.getSize() == WeaponSize.SMALL),
    MEDIUM("medium", spec -> spec.getSize() == WeaponSize.MEDIUM),
    LARGE("large", spec -> spec.getSize() == WeaponSize.LARGE),
    KINETIC("kinetic", spec -> spec.getDamageType() == DamageType.KINETIC),
    HIGH_EXPLOSIVE("high explosive", spec -> spec.getDamageType() == DamageType.HIGH_EXPLOSIVE),
    ENERGY_DAMAGE("energy damage", spec -> spec.getDamageType() == DamageType.ENERGY),
    FRAGMENTATION("fragmentation", spec -> spec.getDamageType() == DamageType.FRAGMENTATION);

    private final String id;
    private final Predicate<WeaponSpecAPI> test;

    WeaponCondition(String id, Predicate<WeaponSpecAPI> test) {
        this.id = id;
        this.test = test;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public boolean holdsFor(WeaponSpecAPI spec) {
        return spec != null && test.test(spec);
    }

    public static SpecRequirements<WeaponSpecAPI> parse(String requirementsText) {
        return SpecRequirements.parse(requirementsText, List.of(values()), "weapon");
    }
}
