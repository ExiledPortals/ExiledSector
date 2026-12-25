package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.SpecTraits;
import exiledsector.items.unlocked.spec.SpecCondition;
import exiledsector.items.unlocked.spec.SpecRequirements;

import java.util.List;
import java.util.function.Predicate;

public enum WingCondition implements SpecCondition<FighterWingSpecAPI> {

    FIGHTER("fighter", spec -> spec.getRole() == WingRole.FIGHTER || spec.getRole() == WingRole.ASSAULT),
    BOMBER("bomber", spec -> spec.getRole() == WingRole.BOMBER),
    INTERCEPTOR("interceptor", spec -> spec.getRole() == WingRole.INTERCEPTOR),
    SUPPORT("support", spec -> spec.getRole() == WingRole.SUPPORT),
    SHIELDS("shields", WingCondition::hasShield),
    ENERGY("energy", WingCondition::hasEnergyWeapon);

    private final String id;
    private final Predicate<FighterWingSpecAPI> test;

    WingCondition(String id, Predicate<FighterWingSpecAPI> test) {
        this.id = id;
        this.test = test;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public boolean holdsFor(FighterWingSpecAPI spec) {
        return spec != null && test.test(spec);
    }

    public static SpecRequirements<FighterWingSpecAPI> parse(String requirementsText) {
        return SpecRequirements.parse(requirementsText, List.of(values()), "wing");
    }

    private static boolean hasShield(FighterWingSpecAPI spec) {
        ShipVariantAPI fighterVariant = spec.getVariant();
        ShipHullSpecAPI fighterHull = fighterVariant == null ? null : fighterVariant.getHullSpec();
        ShieldType shieldType = fighterHull == null ? null : fighterHull.getShieldType();
        return SpecTraits.hasShields(shieldType);
    }

    private static boolean hasEnergyWeapon(FighterWingSpecAPI spec) {
        ShipVariantAPI fighterVariant = spec.getVariant();
        if (fighterVariant == null) {
            return false;
        }
        for (String slotId : fighterVariant.getFittedWeaponSlots()) {
            WeaponSpecAPI weaponSpec = fighterVariant.getWeaponSpec(slotId);
            if (weaponSpec != null && weaponSpec.getType() == WeaponType.ENERGY) {
                return true;
            }
        }
        return false;
    }
}
