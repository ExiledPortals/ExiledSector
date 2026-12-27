package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcWeaponRuleTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI kineticGun = TestWeaponSpec.weapon("rule_kinetic_gun").type(WeaponType.BALLISTIC).damageType(DamageType.KINETIC)
            .range(700f).ordnancePoints(10f).build();
    private final WeaponSpecAPI pulseLaser = TestWeaponSpec.weapon("rule_pulse").type(WeaponType.ENERGY).damageType(DamageType.ENERGY)
            .range(600f).ordnancePoints(10f).build();
    private final WeaponSpecAPI kineticBeam = TestWeaponSpec.weapon("rule_kinetic_beam").type(WeaponType.ENERGY).beam()
            .damageType(DamageType.KINETIC).range(1000f).ordnancePoints(10f).build();
    private final WeaponSpecAPI torpedo = TestWeaponSpec.weapon("rule_torpedo").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE)
            .missile(1500f).range(1000f).ordnancePoints(5f).build();
    private final WeaponSpecAPI fragMissile = TestWeaponSpec.weapon("rule_frag_missile").type(WeaponType.MISSILE)
            .damageType(DamageType.FRAGMENTATION).missile(200f).range(1000f).ordnancePoints(5f).build();
    private final WeaponSpecAPI ionCannon = TestWeaponSpec.weapon("rule_ion_cannon").type(WeaponType.ENERGY).damageType(DamageType.ENERGY)
            .damagePerShot(25f).dps(25f).emp(400f, 400f).range(600f).ordnancePoints(10f).build();
    private final WeaponSpecAPI hypervelocityDriver = TestWeaponSpec.weapon("rule_hypervelocity_driver").type(WeaponType.BALLISTIC)
            .damageType(DamageType.KINETIC).damagePerShot(275f).dps(275f).emp(400f, 400f).range(1000f).ordnancePoints(10f).build();

    @BeforeEach
    void setUp() {
        game.weapons(kineticGun, pulseLaser, kineticBeam, torpedo, fragMissile, ionCannon, hypervelocityDriver);
    }

    @Test
    void aRuleCountsTheOrdnanceShareOfWeaponsMatchingItsProperty() {
        NpcWeaponRule kineticMajority = NpcWeaponRule.parse("kinetic>=0.5");
        NpcWeaponRule fewMissiles = NpcWeaponRule.parse("missile <= 0.2");

        assertEquals(0.5f, kineticMajority.shareIn(List.of(kineticGun, kineticBeam, pulseLaser, torpedo, fragMissile)), 0.001f);
        assertTrue(kineticMajority.metBy(List.of(kineticGun, kineticBeam, pulseLaser, torpedo, fragMissile)));
        assertFalse(kineticMajority.metBy(List.of(kineticGun, pulseLaser, torpedo)));
        assertFalse(fewMissiles.minimum());
        assertFalse(fewMissiles.metBy(List.of(kineticGun, torpedo, fragMissile)));
        assertTrue(fewMissiles.metBy(List.of(kineticGun, pulseLaser, kineticBeam, torpedo)));
    }

    @Test
    void theEmpPropertyCountsTheOrdnanceShareOfWeaponsWhoseEmpIsAtLeastTwiceTheirDamage() {
        NpcWeaponRule empMajority = NpcWeaponRule.parse("emp>=0.8");

        assertEquals(List.of(1f, 0f, 0f), List.of(empMajority.property().match(ionCannon), empMajority.property().match(pulseLaser),
                empMajority.property().match(hypervelocityDriver)));
        assertEquals(0.5f, empMajority.shareIn(List.of(ionCannon, pulseLaser)), 0.001f);
        assertFalse(empMajority.metBy(List.of(ionCannon, pulseLaser)));
        assertTrue(empMajority.metBy(List.of(ionCannon, ionCannon, ionCannon, ionCannon, torpedo)));
    }

    @Test
    void joinedPropertiesMustAllMatchAndBracketedAlternativesNeedAnyOne() {
        NpcWeaponRule heMissiles = NpcWeaponRule.parse("missile+high_explosive>=0.15");
        NpcWeaponRule projectiles = NpcWeaponRule.parse("non_beam + (kinetic | energy_damage) >= 0.6");
        List<WeaponSpecAPI> fitted = List.of(kineticGun, pulseLaser, kineticBeam, torpedo, fragMissile);

        assertEquals("missile+high_explosive", heMissiles.property().id());
        assertEquals("non_beam+(kinetic|energy_damage)", projectiles.property().id());
        assertEquals(0.125f, heMissiles.shareIn(fitted), 0.001f);
        assertEquals(0.5f, projectiles.shareIn(fitted), 0.001f);
        assertEquals(1f, projectiles.property().match(pulseLaser));
        assertEquals(0f, projectiles.property().match(kineticBeam));
        assertEquals(0f, projectiles.property().match(torpedo));
        assertEquals("non_beam+(kinetic|energy_damage)>=0.6", projectiles.text());
    }

    @Test
    void anOverRangePropertyMatchesWeaponsWhoseBaseRangeIsAboveIt() {
        NpcWeaponRule longBeams = NpcWeaponRule.parse("beam+over_700>=0.5");

        assertEquals(1f, longBeams.property().match(kineticBeam));
        assertEquals(0f, longBeams.property().match(kineticGun));
        assertEquals(0f, NpcWeaponProperty.parse("over_700").match(kineticGun));
        assertEquals(1f, NpcWeaponProperty.parse("over_699").match(kineticGun));
        assertEquals(0.25f, longBeams.shareIn(List.of(kineticGun, pulseLaser, kineticBeam, torpedo, fragMissile)), 0.001f);
    }

    @Test
    void unknownPropertiesBrokenBracketsAndSharesOutsideZeroToOneAreRejected() {
        assertNull(NpcWeaponRule.parse("lasers>=0.5"));
        assertNull(NpcWeaponRule.parse("missile+>=0.5"));
        assertNull(NpcWeaponRule.parse("non_beam+(kinetic|lasers)>=0.5"));
        assertNull(NpcWeaponRule.parse("non_beam+(kinetic>=0.5"));
        assertNull(NpcWeaponRule.parse("beam>=1.5"));
        assertNull(NpcWeaponRule.parse("beam"));
        assertNull(NpcWeaponRule.parse("over_far>=0.5"));
        assertNull(NpcWeaponRule.parse("over_0>=0.5"));
        assertNull(NpcWeaponRule.parse("over_>=0.5"));
    }
}
