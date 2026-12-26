package exiledsector.skills.npc.report;

import exiledsector.testkit.paper.PaperAim;
import exiledsector.testkit.paper.PaperDamageType;
import exiledsector.testkit.paper.PaperHullSize;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.testkit.paper.PaperWeaponType;
import exiledsector.testkit.paper.PaperWing;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcOffenceTest {

    private static final float TOLERANCE = 0.001f;

    @Test
    void aGunWithoutAmmoWeighsItsNominalDps() {
        assertEquals(100f, NpcOffence.weight(gun(PaperWeaponType.BALLISTIC, 100f, 100f, 500f)), TOLERANCE);
    }

    @Test
    void aMissileWeighsItsMagazineSpreadOverTheEngagement() {
        PaperWeapon harpoon = withAmmo(gun(PaperWeaponType.MISSILE, 750f, 0f, 2500f), new PaperWeapon.Ammo(4, 0f, 1));

        assertEquals(4f * 750f / NpcOffence.MAGAZINE_SECONDS, NpcOffence.weight(harpoon), TOLERANCE);
    }

    @Test
    void aReloadingMissileAddsItsReloadRate() {
        PaperWeapon reloading = withAmmo(gun(PaperWeaponType.MISSILE, 750f, 0f, 2500f), new PaperWeapon.Ammo(4, 0.1f, 1));

        assertEquals(4f * 750f / NpcOffence.MAGAZINE_SECONDS + 75f, NpcOffence.weight(reloading), TOLERANCE);
    }

    @Test
    void pointDefenseIsLeftOutOfOffenceButAntiFighterGunsCount() {
        PaperWeapon gun = gun(PaperWeaponType.BALLISTIC, 100f, 100f, 500f);

        assertFalse(NpcOffence.counts(aimed(gun, PaperAim.POINT_DEFENSE)));
        assertFalse(NpcOffence.counts(aimed(gun, PaperAim.POINT_DEFENSE_ONLY)));
        assertTrue(NpcOffence.counts(aimed(gun, PaperAim.FIGHTERS_FIRST)));
    }

    @Test
    void beamsFormTheirOwnGroupApartFromOtherEnergyWeapons() {
        PaperWeapon beam = new PaperWeapon("beam", PaperWeaponType.ENERGY, PaperDamageType.ENERGY, PaperAim.SHIPS, new PaperWeapon.Beam(100f, 50f),
                800f, PaperWeapon.Ammo.UNLIMITED, 1f, null, PaperWeapon.Critical.NONE, false);

        assertEquals(NpcWeaponFamily.BEAM, NpcOffence.familyOf(beam));
        assertEquals(NpcWeaponFamily.NON_BEAM_ENERGY, NpcOffence.familyOf(gun(PaperWeaponType.ENERGY, 100f, 100f, 500f)));
    }

    @Test
    void aWeaponGainMultipliesItsWeightRangeAndDamagePerFluxGains() {
        PaperWeapon bare = gun(PaperWeaponType.BALLISTIC, 100f, 100f, 500f);
        PaperWeapon full = gun(PaperWeaponType.BALLISTIC, 110f, 90f, 600f);

        assertEquals(1.1f * 1.2f * (110f / 90f) - 1f, NpcOffence.gain(bare, full), TOLERANCE);
    }

    @Test
    void aBomberWingSpreadsItsMagazineOverItsRefitTime() {
        PaperWeapon torpedo = withAmmo(gun(PaperWeaponType.MISSILE, 1000f, 0f, 1000f), new PaperWeapon.Ammo(1, 0f, 1));

        assertEquals(2f * 1000f / 10f, NpcOffence.weight(wing(torpedo, 10f)), TOLERANCE);
    }

    @Test
    void aWingGainsFromFasterRefits() {
        PaperWeapon gun = gun(PaperWeaponType.BALLISTIC, 50f, 0f, 500f);

        assertEquals(0.25f, NpcOffence.gain(wing(gun, 10f), wing(gun, 8f)), TOLERANCE);
    }

    private static PaperWeapon gun(PaperWeaponType type, float damage, float flux, float range) {
        return new PaperWeapon("gun", type, PaperDamageType.KINETIC, PaperAim.SHIPS, new PaperWeapon.Projectile(damage, 1, 1, 0f, 0f, 1f, flux), range,
                PaperWeapon.Ammo.UNLIMITED, 1f, null, PaperWeapon.Critical.NONE, false);
    }

    private static PaperWeapon withAmmo(PaperWeapon weapon, PaperWeapon.Ammo ammo) {
        return new PaperWeapon(weapon.id(), weapon.type(), weapon.damageType(), weapon.aim(), weapon.firing(), weapon.range(), ammo, weapon.rofMult(),
                weapon.missile(), weapon.critical(), weapon.firesWhenInefficient());
    }

    private static PaperWeapon aimed(PaperWeapon weapon, PaperAim aim) {
        return new PaperWeapon(weapon.id(), weapon.type(), weapon.damageType(), aim, weapon.firing(), weapon.range(), weapon.ammo(), weapon.rofMult(),
                weapon.missile(), weapon.critical(), weapon.firesWhenInefficient());
    }

    private static PaperWing wing(PaperWeapon fighterWeapon, float refitSeconds) {
        PaperShip fighter = new PaperShip("fighter", "fighter", PaperHullSize.FIGHTER, 0f, null, null, null, null, null, null, null,
                List.of(fighterWeapon), List.of());
        return new PaperWing("wing", 2, refitSeconds, 4000f, fighter);
    }
}
