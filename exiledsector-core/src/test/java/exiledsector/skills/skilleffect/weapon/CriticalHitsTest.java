package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CriticalHitsTest {

    static MutableShipStatsAPI statsWithDynamicBonuses() {
        Map<String, StatBonus> bonuses = new HashMap<>();
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        when(dynamic.getMod(anyString())).thenAnswer(call -> bonuses.computeIfAbsent(call.getArgument(0), key -> new StatBonus()));
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        when(stats.getDynamic()).thenReturn(dynamic);
        return stats;
    }

    static WeaponAPI weapon(WeaponType type, boolean beam) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(type);
        when(weapon.isBeam()).thenReturn(beam);
        return weapon;
    }

    @Test
    void chanceSumsEveryScopeTheWeaponFallsUnder() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 5f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ENERGY).modifyFlat("energy", 4f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.BEAM).modifyFlat("beam", 3f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.BALLISTIC).modifyFlat("ballistic", 20f);

        assertEquals(12f, CriticalHits.chancePercent(stats, weapon(WeaponType.ENERGY, true)), 1e-4f);
        assertEquals(9f, CriticalHits.chancePercent(stats, weapon(WeaponType.ENERGY, false)), 1e-4f);
        assertEquals(25f, CriticalHits.chancePercent(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
        assertEquals(5f, CriticalHits.chancePercent(stats, weapon(WeaponType.MISSILE, false)), 1e-4f);
    }

    @Test
    void increasedAndMoreScaleTheSummedChanceAndItCapsAtCertain() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 10f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyPercent("increased", 50f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.MISSILE).modifyPercent("missileIncreased", 50f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.MISSILE).modifyMult("missileMore", 1.5f);

        assertEquals(15f, CriticalHits.chancePercent(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
        assertEquals(30f, CriticalHits.chancePercent(stats, weapon(WeaponType.MISSILE, false)), 1e-4f);

        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 200f);
        assertEquals(100f, CriticalHits.chancePercent(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
    }

    @Test
    void noSourcesMeansNoChanceAndTheBaseDamageBonus() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        WeaponAPI weapon = weapon(WeaponType.BALLISTIC, false);

        assertEquals(0f, CriticalHits.chancePercent(stats, weapon), 1e-4f);
        assertEquals(1f + CriticalHits.BASE_DAMAGE_BONUS_PERCENT / 100f, CriticalHits.damageMult(stats, weapon), 1e-4f);
    }

    @Test
    void damageBonusAddsToTheBaseBeforeIncreasedAndMore() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.ALL).modifyFlat("flat", 30f);
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.BALLISTIC).modifyPercent("increased", 25f);
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.BALLISTIC).modifyMult("more", 1.2f);

        float bonusPercent = (CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 30f) * 1.25f * 1.2f;
        assertEquals(1f + bonusPercent / 100f, CriticalHits.damageMult(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
        assertEquals(1f + (CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 30f) / 100f,
                CriticalHits.damageMult(stats, weapon(WeaponType.ENERGY, false)), 1e-4f);
    }

    @Test
    void reducedDamageBonusNeverTakesACritBelowANormalHit() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.ALL).modifyPercent("reduced", -300f);

        assertEquals(1f, CriticalHits.damageMult(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
    }

    @Test
    void theCritEffectsReduceTheChanceAndIncreaseTheBaseMultiplier() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("source", 20f);
        WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_PERCENT.apply(stats, "fallacy", -30f);
        WeaponSkillEffect.CRITICAL_STRIKE_MULTIPLIER_PERCENT.apply(stats, "fallacy", 80f);

        WeaponAPI weapon = weapon(WeaponType.MISSILE, false);
        assertEquals(14f, CriticalHits.chancePercent(stats, weapon), 1e-4f);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT * 1.8f, CriticalHits.damageBonusPercent(stats, weapon), 1e-4f);
    }

    @Test
    void theLuckyEffectMarksTheShipsCritChanceAsLucky() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        assertFalse(CriticalHits.hasLuckyChance(stats));

        WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_LUCKY.apply(stats, "precognition", 1f);

        assertTrue(CriticalHits.hasLuckyChance(stats));
    }

    @Test
    void aLuckyCritRollsASecondTimeWhenTheFirstRollMisses() {
        assertFalse(CriticalHits.rollsCritical(rolls(0.5f, 0.1f), 30f, false));
        assertTrue(CriticalHits.rollsCritical(rolls(0.5f, 0.1f), 30f, true));
        assertFalse(CriticalHits.rollsCritical(rolls(0.5f, 0.6f), 30f, true));
    }

    static ShipAPI targetShip(MutableShipStatsAPI stats, boolean overloaded) {
        FluxTrackerAPI fluxTracker = mock(FluxTrackerAPI.class);
        when(fluxTracker.isOverloaded()).thenReturn(overloaded);
        ShipAPI target = mock(ShipAPI.class);
        when(target.getFluxTracker()).thenReturn(fluxTracker);
        when(target.getMutableStats()).thenReturn(stats);
        return target;
    }

    @Test
    void chanceAgainstHelplessShipsAddsOnlyAgainstAHelplessTargetBeforeIncreased() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 10f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyPercent("increased", 50f);
        WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_AGAINST_HELPLESS_SHIP_FLAT.apply(stats, "opportunist", 6f);
        WeaponAPI weapon = weapon(WeaponType.BALLISTIC, false);

        assertEquals(15f, CriticalHits.chancePercent(stats, weapon, targetShip(statsWithDynamicBonuses(), false)), 1e-4f);
        assertEquals(24f, CriticalHits.chancePercent(stats, weapon, targetShip(statsWithDynamicBonuses(), true)), 1e-4f);
        assertEquals(15f, CriticalHits.chancePercent(stats, weapon), 1e-4f);
    }

    @Test
    void theFlatChanceEffectsAddToTheirOwnWeaponTypes() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT.apply(stats, "implicit", 4f);
        WeaponSkillEffect.BEAM_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT.apply(stats, "lockOn", 3f);

        assertEquals(7f, CriticalHits.chancePercent(stats, weapon(WeaponType.ENERGY, true)), 1e-4f);
        assertEquals(4f, CriticalHits.chancePercent(stats, weapon(WeaponType.ENERGY, false)), 1e-4f);
    }

    @Test
    void theFlatMultiplierEffectAddsToTheBaseDamageBonus() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        WeaponSkillEffect.CRITICAL_STRIKE_MULTIPLIER_FLAT.apply(stats, "lethality", 8f);

        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 8f, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.MISSILE, false)), 1e-4f);
    }

    @Test
    void theEnergyMultiplierEffectsAddOnlyToTheirOwnWeaponTypes() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        WeaponSkillEffect.BEAM_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT.apply(stats, "beam", 6f);
        WeaponSkillEffect.NON_BEAM_ENERGY_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT.apply(stats, "pulse", 5f);

        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 6f, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.ENERGY, true)), 1e-4f);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 5f, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.ENERGY, false)), 1e-4f);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
    }

    @Test
    void theEmpShareStartsAtNothingAndSumsItsSources() {
        MutableShipStatsAPI stats = statsWithDynamicBonuses();
        WeaponAPI weapon = weapon(WeaponType.BALLISTIC, false);
        assertEquals(0f, CriticalHits.empSharePercent(stats, weapon), 1e-4f);

        OnHitSkillEffect.CRITICAL_STRIKE_EMP_PERCENT.apply(stats, "arcing", 15f);

        assertEquals(15f, CriticalHits.empSharePercent(stats, weapon), 1e-4f);
    }

    @Test
    void reducedExtraDamageTakenScalesTheCritBonusAShipTakes() {
        MutableShipStatsAPI targetStats = statsWithDynamicBonuses();
        ShipAPI target = targetShip(targetStats, false);
        assertEquals(1f, CriticalHits.extraDamageTakenMult(target, false), 1e-4f);

        DefenseSkillEffect.CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT.apply(targetStats, "bracing", -20f);
        assertEquals(0.8f, CriticalHits.extraDamageTakenMult(target, false), 1e-4f);

        DefenseSkillEffect.CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT.apply(targetStats, "bracing", -150f);
        assertEquals(0f, CriticalHits.extraDamageTakenMult(target, false), 1e-4f);
        assertEquals(1f, CriticalHits.extraDamageTakenMult(null, false), 1e-4f);
    }

    @Test
    void reducedExtraDamageTakenOnShieldsAddsToTheGeneralReductionOnlyForShieldHits() {
        MutableShipStatsAPI targetStats = statsWithDynamicBonuses();
        ShipAPI target = targetShip(targetStats, false);
        DefenseSkillEffect.CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT.apply(targetStats, "bracing", -20f);
        ShieldSkillEffect.SHIELD_CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT.apply(targetStats, "spall", -30f);

        assertEquals(0.8f, CriticalHits.extraDamageTakenMult(target, false), 1e-4f);
        assertEquals(0.5f, CriticalHits.extraDamageTakenMult(target, true), 1e-4f);
    }

    private static Random rolls(float... values) {
        return new Random() {
            private int next;

            @Override
            public float nextFloat() {
                return values[next++];
            }
        };
    }
}
