package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CriticalHitListenerTest {

    private static final float ENGINE_MIN_DAMAGE_FRACTION = 0.15f;

    private final MutableShipStatsAPI stats = TestStats.create();
    private final StatBonus hitStrengthBonus = stats.getHitStrengthBonus();
    private final CriticalHitStrength hitStrength = new CriticalHitStrength();
    private final ShipAPI ship = TestShip.ship("dealer").stats(stats).build();
    private final WeaponAPI weapon = CriticalHitsTest.weapon(WeaponType.BALLISTIC, false);
    private final CriticalHitListener listener;

    CriticalHitListenerTest() {
        listener = new CriticalHitListener(ship, new Random(1L), () -> 0d, () -> hitStrength);
    }

    private void critChance(float percent) {
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("test", percent);
    }

    private DamageAPI damage(float amount) {
        DamageAPI damage = mock(DamageAPI.class);
        MutableStat modifier = new MutableStat(1f);
        when(damage.getModifier()).thenReturn(modifier);
        when(damage.getStats()).thenReturn(stats);
        when(damage.getDamage()).thenAnswer(call -> amount * modifier.getModifiedValue());
        return damage;
    }

    private DamagingProjectileAPI shot() {
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        when(projectile.getWeapon()).thenReturn(weapon);
        return projectile;
    }

    private float armorHit(float amount, float armor, boolean critical) {
        critChance(critical ? 100f : 0f);
        DamageAPI damage = damage(amount);
        listener.modifyDamageDealt(shot(), null, damage, new Vector2f(), false);
        float dealt = damage.getDamage();
        float hitStrengthValue = Math.max(1f, hitStrengthBonus.computeEffective(dealt));
        float dealtToArmor = dealt * Math.max(ENGINE_MIN_DAMAGE_FRACTION, hitStrengthValue / (hitStrengthValue + armor));
        hitStrength.reportDamageApplied(ship, null, null);
        return dealtToArmor;
    }

    @Test
    void aCritDealsExactlyItsMultiplierAgainstAnyArmor() {
        float damageMult = 1f + CriticalHits.damageBonusPercent(stats, weapon) / 100f;
        for (float armor : new float[]{0f, 100f, 500f, 1500f, 5000f}) {
            assertEquals(armorHit(100f, armor, false) * damageMult, armorHit(100f, armor, true), 1e-3f, "armor " + armor);
        }
    }

    @Test
    void aCritMultipliesTheHitAndHoldsHitStrengthUntilTheHitIsReported() {
        critChance(100f);
        DamageAPI damage = damage(100f);

        String modId = listener.modifyDamageDealt(shot(), null, damage, new Vector2f(), false);

        assertNotNull(modId);
        float damageMult = 1f + CriticalHits.damageBonusPercent(stats, weapon) / 100f;
        assertEquals(damageMult, damage.getModifier().getModifiedValue(), 1e-5f);
        assertEquals(1f / damageMult, hitStrengthBonus.getMult(), 1e-5f);

        hitStrength.reportDamageApplied(ship, null, null);
        assertEquals(1f, hitStrengthBonus.getMult(), 1e-5f);
    }

    @Test
    void theNextHitFromTheShipClearsAHeldHitStrength() {
        critChance(100f);
        listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false);
        critChance(0f);

        assertNull(listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false));
        assertEquals(1f, hitStrengthBonus.getMult(), 1e-5f);
    }

    @Test
    void aShieldCritLeavesHitStrengthAlone() {
        critChance(100f);
        DamageAPI damage = damage(100f);

        assertNotNull(listener.modifyDamageDealt(shot(), null, damage, new Vector2f(), true));
        assertEquals(1f, hitStrengthBonus.getMult(), 1e-5f);
    }

    @Test
    void aContinuousBeamCritStartsAtTwiceTheBonusAndHoldsHitStrengthForThatTick() {
        critChance(100f);
        WeaponAPI beamWeapon = CriticalHitsTest.weapon(WeaponType.ENERGY, true);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(beamWeapon);
        DamageAPI damage = damage(100f);

        assertNotNull(listener.modifyDamageDealt(beam, null, damage, new Vector2f(), false));

        float peakMult = 1f + BeamCrits.CONTINUOUS_PEAK_SHARE * CriticalHits.BASE_DAMAGE_BONUS_PERCENT / 100f;
        assertEquals(peakMult, damage.getModifier().getModifiedValue(), 1e-5f);
        assertEquals(1f / peakMult, hitStrengthBonus.getMult(), 1e-5f);
    }

    @Test
    void damageWithoutAWeaponNeverCrits() {
        critChance(100f);
        DamageAPI damage = damage(100f);

        assertNull(listener.modifyDamageDealt(null, null, damage, new Vector2f(), false));
        assertEquals(1f, damage.getModifier().getModifiedValue(), 1e-5f);
    }

    @Test
    void aSideHitOnAnotherTargetDuringTheCritKeepsTheHoldUntilTheCritIsReported() {
        critChance(100f);
        ShipAPI critTarget = mock(ShipAPI.class);
        ShipAPI splitTarget = mock(ShipAPI.class);
        listener.modifyDamageDealt(shot(), critTarget, damage(100f), new Vector2f(), false);
        float heldMult = 1f / (1f + CriticalHits.damageBonusPercent(stats, weapon) / 100f);

        hitStrength.reportDamageApplied(ship, splitTarget, null);
        assertEquals(heldMult, hitStrengthBonus.getMult(), 1e-5f);

        hitStrength.reportDamageApplied(ship, critTarget, null);
        assertEquals(1f, hitStrengthBonus.getMult(), 1e-5f);
    }

    private record QueuedEmp(ShipAPI target, float emp) {
    }

    private CriticalHitListener arcingListener(List<QueuedEmp> queued) {
        return new CriticalHitListener(ship, new Random(1L), () -> 0d, () -> hitStrength,
                (dealer, target, point, emp) -> queued.add(new QueuedEmp(target, emp)));
    }

    @Test
    void anArcingCritQueuesItsShareOfTheHitAsEmpOnTheTarget() {
        critChance(100f);
        CriticalHits.Stat.EMP_SHARE.bonus(stats, WeaponScope.ALL).modifyFlat("arcing", 20f);
        List<QueuedEmp> queued = new ArrayList<>();
        ShipAPI target = CriticalHitsTest.targetShip(TestStats.create(), false);

        arcingListener(queued).modifyDamageDealt(shot(), target, damage(100f), new Vector2f(), false);

        assertEquals(List.of(new QueuedEmp(target, 20f)), queued);
    }

    @Test
    void anArcingCritOnShieldsOrAMissQueuesNoEmp() {
        CriticalHits.Stat.EMP_SHARE.bonus(stats, WeaponScope.ALL).modifyFlat("arcing", 20f);
        List<QueuedEmp> queued = new ArrayList<>();
        CriticalHitListener arcing = arcingListener(queued);
        ShipAPI target = CriticalHitsTest.targetShip(TestStats.create(), false);

        critChance(100f);
        arcing.modifyDamageDealt(shot(), target, damage(100f), new Vector2f(), true);
        critChance(0f);
        arcing.modifyDamageDealt(shot(), target, damage(100f), new Vector2f(), false);

        assertTrue(queued.isEmpty());
    }

    @Test
    void aBracedTargetTakesLessOfTheCritsBonusDamage() {
        critChance(100f);
        MutableShipStatsAPI targetStats = TestStats.create();
        CriticalHits.Stat.EXTRA_DAMAGE_TAKEN.bonus(targetStats, WeaponScope.ALL).modifyPercent("bracing", -50f);
        DamageAPI damage = damage(100f);

        listener.modifyDamageDealt(shot(), CriticalHitsTest.targetShip(targetStats, false), damage, new Vector2f(), false);

        float bracedMult = 1f + CriticalHits.BASE_DAMAGE_BONUS_PERCENT * 0.5f / 100f;
        assertEquals(bracedMult, damage.getModifier().getModifiedValue(), 1e-5f);
        assertEquals(1f / bracedMult, hitStrengthBonus.getMult(), 1e-5f);
    }

    @Test
    void reportsFromOtherDealersKeepTheHold() {
        critChance(100f);
        listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false);
        ShipAPI otherShip = mock(ShipAPI.class);
        when(otherShip.getMutableStats()).thenReturn(mock(MutableShipStatsAPI.class));

        hitStrength.reportDamageApplied(otherShip, null, null);

        assertEquals(1f / (1f + CriticalHits.damageBonusPercent(stats, weapon) / 100f), hitStrengthBonus.getMult(), 1e-5f);
    }

    @Test
    void aCritDissipatesHardFluxEqualToItsShareOfTheExtraDamage() {
        critChance(100f);
        stats.getDynamic().getMod(CriticalHitListener.HARD_FLUX_VENT_PERCENT_KEY).modifyFlat("test", 10f);
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(flux.getHardFlux()).thenReturn(500f);
        when(flux.getCurrFlux()).thenReturn(800f);
        when(ship.getFluxTracker()).thenReturn(flux);

        listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), true);

        float extraDamage = 100f * CriticalHits.BASE_DAMAGE_BONUS_PERCENT / 100f;
        verify(flux).setHardFlux(500f - extraDamage * 0.1f);
        verify(flux).setCurrFlux(800f - extraDamage * 0.1f);
    }

    @Test
    void onlyACritBroadcastsTheKillChain() {
        stats.getDynamic().getMod(KillChainBroadcast.RATE_OF_FIRE_PERCENT_KEY).modifyFlat("test", 10f);
        KillChainBroadcast killChain = mock(KillChainBroadcast.class);
        CriticalHitListener broadcasting = new CriticalHitListener(ship, new Random(1L), () -> 0d, () -> hitStrength,
                (dealer, target, point, emp) -> { }, killChain);

        critChance(0f);
        broadcasting.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false);
        verifyNoInteractions(killChain);

        critChance(100f);
        broadcasting.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false);
        verify(killChain).broadcast(ship, 10f);
    }

    private ShipAPI splinterTarget(int owner) {
        ShipAPI target = CriticalHitsTest.targetShip(TestStats.create(), false);
        when(target.isAlive()).thenReturn(true);
        when(target.getOwner()).thenReturn(owner);
        return target;
    }

    private MockedStatic<SplinterFragments> splinterLaunches(List<Float> launched) {
        stats.getDynamic().getMod(CriticalHits.UNSTABLE_FRAGMENT_KEY).modifyFlat("splinter", 1f);
        DamageAPI weaponDamage = mock(DamageAPI.class);
        when(weaponDamage.getBaseDamage()).thenReturn(200f);
        when(weapon.getDamage()).thenReturn(weaponDamage);
        MockedStatic<SplinterFragments> splinters = mockStatic(SplinterFragments.class, CALLS_REAL_METHODS);
        splinters.when(() -> SplinterFragments.launch(any(), any(), any(), anyFloat())).thenAnswer(call -> launched.add(call.getArgument(3)));
        return splinters;
    }

    @Test
    void aCritOnAnEnemyLaunchesASplinterDealingTheExtraDamageTheCritAddsToTheBaseDamage() {
        List<Float> launched = new ArrayList<>();
        try (MockedStatic<SplinterFragments> splinters = splinterLaunches(launched)) {
            ShipAPI target = splinterTarget(1);
            CriticalHits.Stat.EXTRA_DAMAGE_TAKEN.bonus(target.getMutableStats(), WeaponScope.ALL).modifyPercent("exposed", 100f);
            critChance(100f);

            listener.modifyDamageDealt(shot(), target, damage(100f), new Vector2f(), false);
        }

        assertEquals(List.of(200f * 2f * CriticalHits.BASE_DAMAGE_BONUS_PERCENT / 100f), launched);
    }

    @Test
    void noSplinterLaunchesWithoutACritOrAgainstAnAlly() {
        List<Float> launched = new ArrayList<>();
        try (MockedStatic<SplinterFragments> splinters = splinterLaunches(launched)) {
            critChance(0f);
            listener.modifyDamageDealt(shot(), splinterTarget(1), damage(100f), new Vector2f(), false);
            critChance(100f);
            listener.modifyDamageDealt(shot(), splinterTarget(0), damage(100f), new Vector2f(), false);
        }

        assertTrue(launched.isEmpty());
    }

    private void reloadsOnCrit(int ammo, int maxAmmo) {
        stats.getDynamic().getMod(CriticalHitListener.AMMO_RELOAD_KEY).modifyFlat("test", 1f);
        when(weapon.usesAmmo()).thenReturn(true);
        when(weapon.getAmmo()).thenReturn(ammo);
        when(weapon.getMaxAmmo()).thenReturn(maxAmmo);
    }

    @Test
    void aCritReloadsOneRoundIntoTheFiringWeapon() {
        reloadsOnCrit(3, 10);

        critChance(0f);
        listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false);
        verify(weapon, never()).setAmmo(anyInt());

        critChance(100f);
        listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), true);
        verify(weapon).setAmmo(4);
    }

    @Test
    void aCritNeverReloadsPastAFullMagazine() {
        reloadsOnCrit(10, 10);
        critChance(100f);

        listener.modifyDamageDealt(shot(), null, damage(100f), new Vector2f(), false);

        verify(weapon, never()).setAmmo(anyInt());
    }

    @Test
    void aContinuousBeamReloadsOncePerCritRoll() {
        reloadsOnCrit(3, 10);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(weapon);
        critChance(100f);

        listener.modifyDamageDealt(beam, null, damage(10f), new Vector2f(), false);
        listener.modifyDamageDealt(beam, null, damage(10f), new Vector2f(), false);

        verify(weapon, times(1)).setAmmo(anyInt());
    }

    @Test
    void aProjectileWeaponReloadsOncePerRefireInterval() {
        float[] now = {10f};
        CriticalHitListener clocked = new CriticalHitListener(ship, new Random(1L), () -> now[0], () -> hitStrength);
        reloadsOnCrit(3, 10);
        when(weapon.getCooldown()).thenReturn(2f);
        critChance(100f);

        clocked.modifyDamageDealt(shot(), null, damage(10f), new Vector2f(), false);
        clocked.modifyDamageDealt(shot(), null, damage(10f), new Vector2f(), false);
        now[0] = 11.9f;
        clocked.modifyDamageDealt(shot(), null, damage(10f), new Vector2f(), false);
        verify(weapon, times(1)).setAmmo(anyInt());

        now[0] = 12f;
        clocked.modifyDamageDealt(shot(), null, damage(10f), new Vector2f(), false);
        verify(weapon, times(2)).setAmmo(anyInt());
    }

    @Test
    void aBurstWeaponWaitsForItsWholeBurstAndCooldown() {
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);
        when(spec.getBurstSize()).thenReturn(4);
        when(spec.getBurstDuration()).thenReturn(0.5f);
        when(weapon.getSpec()).thenReturn(spec);
        when(weapon.getCooldown()).thenReturn(1.5f);

        assertEquals(2f, CriticalHitListener.refireSeconds(weapon), 1e-5f);
    }

    @Test
    void aMissileWeaponNeverReloadsOnACrit() {
        WeaponAPI missileWeapon = CriticalHitsTest.weapon(WeaponType.MISSILE, false);
        stats.getDynamic().getMod(CriticalHitListener.AMMO_RELOAD_KEY).modifyFlat("test", 1f);
        when(missileWeapon.usesAmmo()).thenReturn(true);
        when(missileWeapon.getAmmo()).thenReturn(3);
        when(missileWeapon.getMaxAmmo()).thenReturn(10);
        DamagingProjectileAPI missile = mock(DamagingProjectileAPI.class);
        when(missile.getWeapon()).thenReturn(missileWeapon);
        critChance(100f);

        listener.modifyDamageDealt(missile, null, damage(100f), new Vector2f(), false);

        verify(missileWeapon, never()).setAmmo(anyInt());
    }

    @Test
    void aCritWithNoExtraDamageLeavesTheHitAloneButStillCountsAsACrit() {
        stats.getDynamic().getMod(CriticalHits.NO_EXTRA_DAMAGE_KEY).modifyFlat("test", 1f);
        stats.getDynamic().getMod(KillChainBroadcast.RATE_OF_FIRE_PERCENT_KEY).modifyFlat("test", 10f);
        KillChainBroadcast killChain = mock(KillChainBroadcast.class);
        CriticalHitListener noExtraDamage = new CriticalHitListener(ship, new Random(1L), () -> 0d, () -> hitStrength,
                (dealer, target, point, emp) -> { }, killChain);
        reloadsOnCrit(3, 10);
        critChance(100f);
        DamageAPI damage = damage(100f);

        assertNull(noExtraDamage.modifyDamageDealt(shot(), null, damage, new Vector2f(), false));

        assertEquals(1f, damage.getModifier().getModifiedValue(), 1e-5f);
        assertEquals(1f, hitStrengthBonus.getMult(), 1e-5f);
        verify(weapon).setAmmo(4);
        verify(killChain).broadcast(ship, 10f);
    }

    @Test
    void aCritWithNoExtraDamageLaunchesNoSplinter() {
        List<Float> launched = new ArrayList<>();
        try (MockedStatic<SplinterFragments> splinters = splinterLaunches(launched)) {
            stats.getDynamic().getMod(CriticalHits.NO_EXTRA_DAMAGE_KEY).modifyFlat("test", 1f);
            critChance(100f);

            listener.modifyDamageDealt(shot(), splinterTarget(1), damage(100f), new Vector2f(), false);
        }

        assertTrue(launched.isEmpty());
    }

    @Test
    void aContinuousBeamLaunchesOneSplinterPerCritRoll() {
        List<Float> launched = new ArrayList<>();
        try (MockedStatic<SplinterFragments> splinters = splinterLaunches(launched)) {
            ShipAPI target = splinterTarget(1);
            BeamAPI beam = mock(BeamAPI.class);
            when(beam.getWeapon()).thenReturn(weapon);
            critChance(100f);

            listener.modifyDamageDealt(beam, target, damage(10f), new Vector2f(), false);
            listener.modifyDamageDealt(beam, target, damage(10f), new Vector2f(), false);
        }

        assertEquals(1, launched.size());
    }
}
