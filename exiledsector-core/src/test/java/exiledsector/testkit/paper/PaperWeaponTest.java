package exiledsector.testkit.paper;

import org.junit.jupiter.api.Test;

import static exiledsector.testkit.paper.TestPaperShips.gun;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperWeaponTest {

    private static final float TOLERANCE = 0.01f;

    @Test
    void burstWeaponsSpreadTheirBurstOverTheWholeCycle() {
        PaperWeapon.Projectile firing = new PaperWeapon.Projectile(50f, 2, 3, 0.5f, 0.1f, 1f, 300f);
        PaperWeapon weapon = new PaperWeapon("burst", PaperWeaponType.BALLISTIC, PaperDamageType.KINETIC, PaperAim.SHIPS, firing, 600f,
                PaperWeapon.Ammo.UNLIMITED, 1f, null, PaperWeapon.Critical.NONE, false);

        assertEquals(1.7f, firing.cycleSeconds(), TOLERANCE);
        assertEquals(300f / 1.7f, weapon.nominalDps(), TOLERANCE);
    }

    @Test
    void rateOfFireDividesTheCycle() {
        PaperWeapon weapon = TestPaperShips.withRof(gun(PaperDamageType.KINETIC, 100f, 1f, 0f, 600f), 2f);

        assertEquals(200f, weapon.nominalDps(), TOLERANCE);
    }

    @Test
    void burstBeamsDeliverAThirdOfTheirChargingDamage() {
        PaperWeapon.BurstBeam firing = new PaperWeapon.BurstBeam(300f, 0.3f, 1f, 0.6f, 2f, false, 400f);

        assertEquals(300f * ((0.3f + 0.6f) / 3f + 1f), firing.damagePerBurst(), TOLERANCE);
    }

    @Test
    void burstBeamsFiringOnlyAtFullChargeSkipTheirChargeUpDamage() {
        PaperWeapon.BurstBeam firing = new PaperWeapon.BurstBeam(300f, 0.3f, 1f, 0.6f, 2f, true, 400f);

        assertEquals(300f * (0.6f / 3f + 1f), firing.damagePerBurst(), TOLERANCE);
    }

    @Test
    void sustainedDamageIsCappedByAmmoRegeneration() {
        PaperWeapon weapon = TestPaperShips.withAmmo(gun(PaperDamageType.HIGH_EXPLOSIVE, 100f, 0.5f, 0f, 600f), new PaperWeapon.Ammo(10, 0.5f, 1));

        assertEquals(200f, weapon.nominalDps(), TOLERANCE);
        assertEquals(50f, weapon.sustainedDps(), TOLERANCE);
    }

    @Test
    void weaponsWithoutRegenerationSustainNothing() {
        PaperWeapon weapon = TestPaperShips.missileLauncher(500f, 100f, 300f, 1000f, 4);

        assertEquals(0f, weapon.sustainedDps(), TOLERANCE);
    }

    @Test
    void ammoRegeneratesWholeReloadsOncePerReloadTime() {
        PaperWeaponState state = new PaperWeaponState(TestPaperShips.withAmmo(gun(PaperDamageType.KINETIC, 10f, 0.1f, 0f, 600f),
                new PaperWeapon.Ammo(10, 1f, 3)));
        state.spend(10);

        state.regenerate(2.9f);
        assertEquals(0, state.ammo);
        state.regenerate(0.2f);
        assertEquals(3, state.ammo);
    }

    @Test
    void criticalStrikesAddTheirExpectedDamage() {
        PaperWeapon.Critical critical = new PaperWeapon.Critical(0.2f, 0.5f);

        assertEquals(1.1f, critical.expectedDamageMult(), TOLERANCE);
    }

    @Test
    void pointDefenseAimsAtMissilesBeforeFightersAndShips() {
        assertTrue(PaperAim.POINT_DEFENSE.missiles());
        assertTrue(PaperAim.POINT_DEFENSE.ships());
        assertFalse(PaperAim.POINT_DEFENSE_ONLY.ships());
        assertFalse(PaperAim.POINT_DEFENSE_ANTI_FIGHTER.ships());
        assertTrue(PaperAim.POINT_DEFENSE_ANTI_FIGHTER.fighters());
        assertFalse(PaperAim.SHIPS.missiles());
    }

    @Test
    void fighterReplacementSlowsTheBayWhileItWorks() {
        PaperShip fighter = TestPaperShips.ship("fighter").size(PaperHullSize.FIGHTER).build();
        PaperWingState wing = new PaperWingState(new PaperWing("wing", 1, 10f, 4000f, fighter), null);

        boolean replaced = false;
        for (int second = 0; second < 10; second++) {
            replaced = wing.advanceReplacement(1f, 1f, true);
        }

        assertTrue(replaced);
        assertEquals(0.9f, wing.replacementRate, TOLERANCE);
    }

    @Test
    void fighterReplacementRateNeverFallsBelowItsFloor() {
        PaperShip fighter = TestPaperShips.ship("fighter").size(PaperHullSize.FIGHTER).build();
        PaperWingState wing = new PaperWingState(new PaperWing("wing", 1, 1000f, 4000f, fighter), null);

        for (int second = 0; second < 200; second++) {
            wing.advanceReplacement(1f, 1f, true);
        }

        assertEquals(PaperRules.MIN_FIGHTER_REPLACEMENT_RATE, wing.replacementRate, TOLERANCE);
    }
}
