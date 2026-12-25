package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class WeaponTypeStatsTest {

    private final MutableShipStatsAPI stats = TestStats.create();

    @Test
    void ballisticWeaponsReadTheBallisticStats() {
        assertSame(stats.getBallisticWeaponDamageMult(), WeaponTypeStats.damage(stats, WeaponType.BALLISTIC));
        assertSame(stats.getBallisticRoFMult(), WeaponTypeStats.rateOfFire(stats, WeaponType.BALLISTIC));
        assertSame(stats.getBallisticAmmoBonus(), WeaponTypeStats.ammo(stats, WeaponType.BALLISTIC));
        assertSame(stats.getBallisticAmmoRegenMult(), WeaponTypeStats.ammoRegeneration(stats, WeaponType.BALLISTIC));
        assertSame(stats.getBallisticWeaponFluxCostMod(), WeaponTypeStats.fluxCost(stats, WeaponType.BALLISTIC));
    }

    @Test
    void energyWeaponsReadTheEnergyStats() {
        assertSame(stats.getEnergyWeaponDamageMult(), WeaponTypeStats.damage(stats, WeaponType.ENERGY));
        assertSame(stats.getEnergyRoFMult(), WeaponTypeStats.rateOfFire(stats, WeaponType.ENERGY));
        assertSame(stats.getEnergyAmmoBonus(), WeaponTypeStats.ammo(stats, WeaponType.ENERGY));
        assertSame(stats.getEnergyAmmoRegenMult(), WeaponTypeStats.ammoRegeneration(stats, WeaponType.ENERGY));
        assertSame(stats.getEnergyWeaponFluxCostMod(), WeaponTypeStats.fluxCost(stats, WeaponType.ENERGY));
    }

    @Test
    void missileWeaponsReadTheMissileStats() {
        assertSame(stats.getMissileWeaponDamageMult(), WeaponTypeStats.damage(stats, WeaponType.MISSILE));
        assertSame(stats.getMissileRoFMult(), WeaponTypeStats.rateOfFire(stats, WeaponType.MISSILE));
        assertSame(stats.getMissileAmmoBonus(), WeaponTypeStats.ammo(stats, WeaponType.MISSILE));
        assertSame(stats.getMissileAmmoRegenMult(), WeaponTypeStats.ammoRegeneration(stats, WeaponType.MISSILE));
        assertSame(stats.getMissileWeaponFluxCostMod(), WeaponTypeStats.fluxCost(stats, WeaponType.MISSILE));
    }

    @ParameterizedTest
    @EnumSource(value = WeaponType.class, names = {"BALLISTIC", "ENERGY", "MISSILE"}, mode = EnumSource.Mode.EXCLUDE)
    void otherWeaponTypesHaveNoTypedStat(WeaponType weaponType) {
        assertNoTypedStat(weaponType);
    }

    @Test
    void aMissingWeaponTypeHasNoTypedStat() {
        assertNoTypedStat(null);
    }

    private void assertNoTypedStat(WeaponType weaponType) {
        assertNull(WeaponTypeStats.damage(stats, weaponType));
        assertNull(WeaponTypeStats.rateOfFire(stats, weaponType));
        assertNull(WeaponTypeStats.ammo(stats, weaponType));
        assertNull(WeaponTypeStats.ammoRegeneration(stats, weaponType));
        assertNull(WeaponTypeStats.fluxCost(stats, weaponType));
    }
}
