package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import exiledsector.skills.skilleffect.damage.DamageMix;
import exiledsector.skills.skilleffect.damage.DamageMixPreview;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UnlockedWeaponMixSourceTest {

    private static final float TOLERANCE = 1e-3f;

    private static DamageMix kineticShotAfter(UnlockedWeaponModifier modifier, float percent) {
        DamageMixPreview preview = new DamageMixPreview(DamageType.KINETIC, 100f, 0f);
        UnlockedWeaponMixSource.contribute(modifier, percent, preview);
        return preview.mix(1f, 1f);
    }

    @Test
    void aPartialConversionMovesThatShareOfTheDamage() {
        DamageMix mix = kineticShotAfter(UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_TO_ENERGY_CONVERSION_PERCENT, 40f);

        assertEquals(60f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(40f, mix.damage(DamageType.ENERGY), TOLERANCE);
    }

    @Test
    void aFullConversionIsAlreadyTheWeaponsOwnDamageType() {
        DamageMix mix = kineticShotAfter(UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_TO_FRAGMENTATION_CONVERSION_PERCENT,
                UnlockedWeaponModifier.FULL_CONVERSION_PERCENT);

        assertEquals(100f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(0f, mix.damage(DamageType.FRAGMENTATION), TOLERANCE);
    }

    @Test
    void addedEmpComesOnTopOfTheShot() {
        DamageMix mix = kineticShotAfter(UnlockedWeaponModifier.UNLOCKED_WEAPON_ADDED_EMP_DAMAGE_PERCENT, 6f);

        assertEquals(100f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(6f, mix.emp(), TOLERANCE);
    }

    @Test
    void empConversionNeverTakesMoreThanTheWholeShot() {
        DamageMix mix = kineticShotAfter(UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_TO_EMP_CONVERSION_PERCENT, 150f);

        assertEquals(0f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(100f, mix.emp(), TOLERANCE);
    }
}
