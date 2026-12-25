package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.DamageType;
import exiledsector.skills.skilleffect.damage.DamageMix;
import exiledsector.skills.skilleffect.damage.DamageMixPreview;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UnlockedLpcMixSourceTest {

    private static final float TOLERANCE = 1e-3f;

    private static DamageMix kineticShotAfter(UnlockedLpcModifier modifier, float percent) {
        DamageMixPreview preview = new DamageMixPreview(DamageType.KINETIC, 100f, 0f);
        UnlockedLpcMixSource.contribute(modifier, percent, preview);
        return preview.mix(1f, 1f);
    }

    @Test
    void aConversionMovesThatShareOfEveryWingWeaponsDamage() {
        DamageMix mix = kineticShotAfter(UnlockedLpcModifier.UNLOCKED_LPC_DAMAGE_TO_HIGH_EXPLOSIVE_CONVERSION_PERCENT, 30f);

        assertEquals(70f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(30f, mix.damage(DamageType.HIGH_EXPLOSIVE), TOLERANCE);
    }

    @Test
    void empConversionNeverTakesMoreThanTheWholeShot() {
        DamageMix mix = kineticShotAfter(UnlockedLpcModifier.UNLOCKED_LPC_DAMAGE_TO_EMP_CONVERSION_PERCENT, 150f);

        assertEquals(0f, mix.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(100f, mix.emp(), TOLERANCE);
    }

    @Test
    void addedDamageComesOnTopOfTheShot() {
        DamageMix fragmentation = kineticShotAfter(UnlockedLpcModifier.UNLOCKED_LPC_ADDED_FRAGMENTATION_DAMAGE_PERCENT, 10f);
        DamageMix emp = kineticShotAfter(UnlockedLpcModifier.UNLOCKED_LPC_ADDED_EMP_DAMAGE_PERCENT, 6f);

        assertEquals(100f, fragmentation.damage(DamageType.KINETIC), TOLERANCE);
        assertEquals(10f, fragmentation.damage(DamageType.FRAGMENTATION), TOLERANCE);
        assertEquals(6f, emp.emp(), TOLERANCE);
    }
}
