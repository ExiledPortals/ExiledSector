package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcWeaponFamilyTest {

    @Test
    void plainWeaponTypesKeepTheirFamily() {
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.of(WeaponType.BALLISTIC, false, false, DamageType.KINETIC));
        assertEquals(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.of(WeaponType.ENERGY, false, true, DamageType.ENERGY));
        assertEquals(NpcWeaponFamily.MISSILE, NpcWeaponFamily.of(WeaponType.MISSILE, false, true, DamageType.HIGH_EXPLOSIVE));
    }

    @Test
    void beamsComeFromTheSpecClassWhateverTheirType() {
        assertEquals(NpcWeaponFamily.BEAM, NpcWeaponFamily.of(WeaponType.ENERGY, true, false, DamageType.KINETIC));
        assertEquals(NpcWeaponFamily.BEAM, NpcWeaponFamily.of(WeaponType.HYBRID, true, false, DamageType.ENERGY));
        assertEquals(NpcWeaponFamily.BEAM, NpcWeaponFamily.of(WeaponType.BALLISTIC, true, false, DamageType.KINETIC));
    }

    @Test
    void mixedMountsGoToTheirNearestFamily() {
        assertEquals(NpcWeaponFamily.MISSILE, NpcWeaponFamily.of(WeaponType.COMPOSITE, false, true, DamageType.HIGH_EXPLOSIVE));
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.of(WeaponType.COMPOSITE, false, false, DamageType.HIGH_EXPLOSIVE));
        assertEquals(NpcWeaponFamily.MISSILE, NpcWeaponFamily.of(WeaponType.SYNERGY, false, true, DamageType.ENERGY));
        assertEquals(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.of(WeaponType.SYNERGY, false, false, DamageType.KINETIC));
        assertEquals(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.of(WeaponType.HYBRID, false, false, DamageType.ENERGY));
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.of(WeaponType.HYBRID, false, true, DamageType.KINETIC));
        assertEquals(NpcWeaponFamily.MISSILE, NpcWeaponFamily.of(WeaponType.UNIVERSAL, false, true, DamageType.FRAGMENTATION));
        assertEquals(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.of(WeaponType.UNIVERSAL, false, false, DamageType.ENERGY));
        assertEquals(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.of(WeaponType.UNIVERSAL, false, false, DamageType.HIGH_EXPLOSIVE));
    }

    @Test
    void decorativeSystemAndBayWeaponsHaveNoFamily() {
        assertNull(NpcWeaponFamily.of(WeaponType.DECORATIVE, false, false, DamageType.OTHER));
        assertNull(NpcWeaponFamily.of(WeaponType.SYSTEM, true, false, DamageType.ENERGY));
        assertNull(NpcWeaponFamily.of(WeaponType.LAUNCH_BAY, false, false, DamageType.OTHER));
        assertNull(NpcWeaponFamily.of(null, false, false, DamageType.KINETIC));
    }
}
