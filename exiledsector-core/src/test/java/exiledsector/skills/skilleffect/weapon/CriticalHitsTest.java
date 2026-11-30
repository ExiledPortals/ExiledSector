package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
