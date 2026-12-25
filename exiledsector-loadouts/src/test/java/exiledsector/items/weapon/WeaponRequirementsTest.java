package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.unlocked.spec.SpecRequirements;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponRequirementsTest {

    @Test
    void everyListedConditionMustHoldAndNotNegatesOne() {
        SpecRequirements<WeaponSpecAPI> requirements = WeaponCondition.parse("ballistic;projectile;not small");
        WeaponSpecAPI mediumGun = TestWeaponSpec.weapon("medium_gun").size(WeaponSize.MEDIUM).build();
        WeaponSpecAPI smallGun = TestWeaponSpec.weapon("small_gun").size(WeaponSize.SMALL).build();
        WeaponSpecAPI mediumBeam = TestWeaponSpec.weapon("medium_beam").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).beam().build();

        assertEquals(List.of(new SpecRequirements.Requirement<>(WeaponCondition.BALLISTIC, false),
                new SpecRequirements.Requirement<>(WeaponCondition.PROJECTILE, false),
                new SpecRequirements.Requirement<>(WeaponCondition.SMALL, true)), requirements.requirements());
        assertTrue(requirements.allow(mediumGun));
        assertFalse(requirements.allow(smallGun));
        assertFalse(requirements.allow(mediumBeam));
    }

    @Test
    void anUnknownConditionIsRefusedAndAnEmptyColumnRequiresNothing() {
        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> WeaponCondition.parse("ballistic;laser"));

        assertTrue(refused.getMessage().contains("laser"));
        assertTrue(WeaponCondition.parse("").isEmpty());
        assertTrue(WeaponCondition.parse("").allow(TestWeaponSpec.weapon("any_gun").build()));
        assertFalse(WeaponCondition.parse("beam").allow(null));
    }

    @Test
    void conditionsReadTheBaseWeaponsOwnStats() {
        WeaponSpecAPI ammoGun = TestWeaponSpec.weapon("ammo_gun").ammo(20, 0.5f).damageType(DamageType.HIGH_EXPLOSIVE)
                .hints(AIHints.PD).build();

        assertTrue(WeaponCondition.AMMO.holdsFor(ammoGun));
        assertTrue(WeaponCondition.REGENERATING.holdsFor(ammoGun));
        assertTrue(WeaponCondition.HIGH_EXPLOSIVE.holdsFor(ammoGun));
        assertTrue(WeaponCondition.POINT_DEFENSE.holdsFor(ammoGun));
        assertFalse(WeaponCondition.SPREAD.holdsFor(ammoGun));
        assertFalse(WeaponCondition.MISSILE.holdsFor(ammoGun));
    }

    @Test
    void everyMissileMeetsTheMissileConditionAndGuidedIsNoLongerOne() {
        WeaponSpecAPI rocket = TestWeaponSpec.weapon("rocket").type(WeaponType.MISSILE).missile(50f).build();

        assertTrue(WeaponCondition.MISSILE.holdsFor(rocket));
        assertThrows(IllegalArgumentException.class, () -> WeaponCondition.parse("guided"));
    }
}
