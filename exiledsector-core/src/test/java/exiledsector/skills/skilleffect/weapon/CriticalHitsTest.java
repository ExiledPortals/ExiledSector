package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CriticalHitsTest {

    static WeaponAPI weapon(WeaponType type, boolean beam) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(type);
        when(weapon.isBeam()).thenReturn(beam);
        return weapon;
    }

    @Test
    void chanceSumsEveryScopeTheWeaponFallsUnder() {
        MutableShipStatsAPI stats = TestStats.create();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 5f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ENERGY).modifyFlat("energy", 4f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.BEAM).modifyFlat("beam", 3f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.BALLISTIC).modifyFlat("ballistic", 20f);

        assertEquals(12f, CriticalHits.chancePercent(stats, weapon(WeaponType.ENERGY, true), null), 1e-4f);
        assertEquals(9f, CriticalHits.chancePercent(stats, weapon(WeaponType.ENERGY, false), null), 1e-4f);
        assertEquals(25f, CriticalHits.chancePercent(stats, weapon(WeaponType.BALLISTIC, false), null), 1e-4f);
        assertEquals(5f, CriticalHits.chancePercent(stats, weapon(WeaponType.MISSILE, false), null), 1e-4f);
    }

    @Test
    void increasedAndMoreScaleTheSummedChanceAndItCapsAtCertain() {
        MutableShipStatsAPI stats = TestStats.create();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 10f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyPercent("increased", 50f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.MISSILE).modifyPercent("missileIncreased", 50f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.MISSILE).modifyMult("missileMore", 1.5f);

        assertEquals(15f, CriticalHits.chancePercent(stats, weapon(WeaponType.BALLISTIC, false), null), 1e-4f);
        assertEquals(30f, CriticalHits.chancePercent(stats, weapon(WeaponType.MISSILE, false), null), 1e-4f);

        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 200f);
        assertEquals(100f, CriticalHits.chancePercent(stats, weapon(WeaponType.BALLISTIC, false), null), 1e-4f);
    }

    @Test
    void noSourcesMeansNoChanceAndTheBaseDamageBonus() {
        MutableShipStatsAPI stats = TestStats.create();
        WeaponAPI weapon = weapon(WeaponType.BALLISTIC, false);

        assertEquals(0f, CriticalHits.chancePercent(stats, weapon, null), 1e-4f);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT, CriticalHits.damageBonusPercent(stats, weapon), 1e-4f);
        assertEquals(0f, CriticalHits.empSharePercent(stats, weapon), 1e-4f);
    }

    private interface CritStat {
        float read(MutableShipStatsAPI stats, WeaponAPI weapon);
    }

    private static final float CHANCE_SOURCE = 20f;
    private static final CritStat CHANCE = (stats, weapon) -> CriticalHits.chancePercent(stats, weapon, null);
    private static final CritStat DAMAGE_BONUS = CriticalHits::damageBonusPercent;
    private static final CritStat EMP_SHARE = CriticalHits::empSharePercent;

    static Stream<Arguments> critEffects() {
        float base = CriticalHits.BASE_DAMAGE_BONUS_PERCENT;
        return Stream.of(
                Arguments.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_PERCENT, -30f, CHANCE, weapon(WeaponType.MISSILE, false), CHANCE_SOURCE * 0.7f, null),
                Arguments.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, 4f, CHANCE, weapon(WeaponType.ENERGY, false), CHANCE_SOURCE + 4f, null),
                Arguments.of(WeaponSkillEffect.BEAM_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT, 3f, CHANCE, weapon(WeaponType.ENERGY, true), CHANCE_SOURCE + 3f,
                        weapon(WeaponType.ENERGY, false)),
                Arguments.of(WeaponSkillEffect.CRITICAL_STRIKE_MULTIPLIER_PERCENT, 80f, DAMAGE_BONUS, weapon(WeaponType.MISSILE, false), base * 1.8f, null),
                Arguments.of(WeaponSkillEffect.CRITICAL_STRIKE_MULTIPLIER_FLAT, 8f, DAMAGE_BONUS, weapon(WeaponType.MISSILE, false), base + 8f, null),
                Arguments.of(WeaponSkillEffect.BEAM_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT, 6f, DAMAGE_BONUS, weapon(WeaponType.ENERGY, true), base + 6f,
                        weapon(WeaponType.ENERGY, false)),
                Arguments.of(WeaponSkillEffect.NON_BEAM_ENERGY_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT, 5f, DAMAGE_BONUS, weapon(WeaponType.ENERGY, false),
                        base + 5f, weapon(WeaponType.ENERGY, true)),
                Arguments.of(OnHitSkillEffect.CRITICAL_STRIKE_EMP_PERCENT, 15f, EMP_SHARE, weapon(WeaponType.BALLISTIC, false), 15f, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("critEffects")
    void eachCritEffectChangesItsStatForItsOwnWeapons(SkillEffect effect, float magnitude, CritStat stat, WeaponAPI affected, float expected,
                                                      WeaponAPI unaffected) {
        MutableShipStatsAPI stats = TestStats.create();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("source", CHANCE_SOURCE);
        float unaffectedBefore = unaffected == null ? 0f : stat.read(stats, unaffected);

        effect.apply(stats, "node", magnitude);

        assertEquals(expected, stat.read(stats, affected), 1e-4f);
        if (unaffected != null) {
            assertEquals(unaffectedBefore, stat.read(stats, unaffected), 1e-4f);
        }
    }

    @Test
    void damageBonusAddsToTheBaseBeforeIncreasedAndMore() {
        MutableShipStatsAPI stats = TestStats.create();
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.ALL).modifyFlat("flat", 30f);
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.BALLISTIC).modifyPercent("increased", 25f);
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.BALLISTIC).modifyMult("more", 1.2f);

        float bonusPercent = (CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 30f) * 1.25f * 1.2f;
        assertEquals(bonusPercent, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 30f, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.ENERGY, false)), 1e-4f);
    }

    @Test
    void reducedDamageBonusNeverTakesACritBelowANormalHit() {
        MutableShipStatsAPI stats = TestStats.create();
        CriticalHits.Stat.DAMAGE_BONUS.bonus(stats, WeaponScope.ALL).modifyPercent("reduced", -300f);

        assertEquals(0f, CriticalHits.damageBonusPercent(stats, weapon(WeaponType.BALLISTIC, false)), 1e-4f);
    }

    @Test
    void theLuckyEffectMarksTheShipsCritChanceAsLucky() {
        MutableShipStatsAPI stats = TestStats.create();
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
        return TestShip.ship().stats(stats).fluxTracker(fluxTracker).build();
    }

    @Test
    void chanceAgainstHelplessShipsAddsOnlyAgainstAHelplessTargetBeforeIncreased() {
        MutableShipStatsAPI stats = TestStats.create();
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyFlat("all", 10f);
        CriticalHits.Stat.CHANCE.bonus(stats, WeaponScope.ALL).modifyPercent("increased", 50f);
        WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_AGAINST_HELPLESS_SHIP_FLAT.apply(stats, "opportunist", 6f);
        WeaponAPI weapon = weapon(WeaponType.BALLISTIC, false);

        assertEquals(15f, CriticalHits.chancePercent(stats, weapon, targetShip(TestStats.create(), false)), 1e-4f);
        assertEquals(24f, CriticalHits.chancePercent(stats, weapon, targetShip(TestStats.create(), true)), 1e-4f);
        assertEquals(15f, CriticalHits.chancePercent(stats, weapon, null), 1e-4f);
    }

    @Test
    void reducedExtraDamageTakenScalesTheCritBonusAShipTakes() {
        MutableShipStatsAPI targetStats = TestStats.create();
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
        MutableShipStatsAPI targetStats = TestStats.create();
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

    @Test
    void strikecraftUseTheirCarriersChanceAndMultiplierOnlyWhenTheCarrierLinksThem() {
        ShipAPI linkingCarrier = TestShip.withDynamic(CriticalHits.STRIKECRAFT_USE_CARRIER_KEY, 1f);
        ShipAPI linked = strikecraftLaunchedFrom(linkingCarrier);
        ShipAPI unlinked = strikecraftLaunchedFrom(TestShip.create());

        assertSame(linkingCarrier.getMutableStats(), CriticalHits.chanceAndMultiplierStats(linked));
        assertSame(unlinked.getMutableStats(), CriticalHits.chanceAndMultiplierStats(unlinked));
        assertSame(linkingCarrier.getMutableStats(), CriticalHits.chanceAndMultiplierStats(linkingCarrier));
    }

    @Test
    void strikecraftAddTheirCarriersBonusesOnlyWhenTheCarrierSharesThemAndDoesNotLinkThem() {
        ShipAPI sharingCarrier = TestShip.withDynamic(CriticalHits.STRIKECRAFT_ADD_CARRIER_KEY, 1f);
        ShipAPI linkingAndSharingCarrier = TestShip.withDynamic(CriticalHits.STRIKECRAFT_ADD_CARRIER_KEY, 1f);
        linkingAndSharingCarrier.getMutableStats().getDynamic().getMod(CriticalHits.STRIKECRAFT_USE_CARRIER_KEY).modifyFlat("link", 1f);

        assertSame(sharingCarrier.getMutableStats(), CriticalHits.addedCarrierStats(strikecraftLaunchedFrom(sharingCarrier)));
        assertNull(CriticalHits.addedCarrierStats(strikecraftLaunchedFrom(linkingAndSharingCarrier)));
        assertNull(CriticalHits.addedCarrierStats(strikecraftLaunchedFrom(TestShip.create())));
        assertNull(CriticalHits.addedCarrierStats(sharingCarrier));
    }

    @Test
    void carrierBonusesPoolWithTheStrikecraftsOwnAndTheBaseMultiplierCountsOnce() {
        MutableShipStatsAPI strikecraft = TestStats.create();
        MutableShipStatsAPI carrier = TestStats.create();
        CriticalHits.Stat.CHANCE.bonus(strikecraft, WeaponScope.ALL).modifyFlat("own", 8f);
        CriticalHits.Stat.CHANCE.bonus(carrier, WeaponScope.ALL).modifyFlat("carrier", 12f);
        CriticalHits.Stat.CHANCE.bonus(carrier, WeaponScope.ALL).modifyPercent("carrierIncreased", 50f);
        CriticalHits.Stat.DAMAGE_BONUS.bonus(carrier, WeaponScope.ALL).modifyFlat("carrierMultiplier", 25f);
        WeaponAPI weapon = weapon(WeaponType.ENERGY, false);

        assertEquals(30f, CriticalHits.chancePercent(strikecraft, carrier, weapon, null), 1e-4f);
        assertEquals(35f, CriticalHits.damageBonusPercent(strikecraft, carrier, weapon), 1e-4f);
        assertEquals(10f, CriticalHits.damageBonusPercent(strikecraft, null, weapon), 1e-4f);
    }

    @Test
    void aLuckyCarrierMakesSharingStrikecraftLucky() {
        MutableShipStatsAPI strikecraft = TestStats.create();
        MutableShipStatsAPI carrier = TestStats.create();
        carrier.getDynamic().getMod(CriticalHits.LUCKY_CHANCE_KEY).modifyFlat("lucky", 1f);

        assertTrue(CriticalHits.hasLuckyChance(strikecraft, carrier));
        assertFalse(CriticalHits.hasLuckyChance(strikecraft, null));
    }

    private static ShipAPI strikecraftLaunchedFrom(ShipAPI carrier) {
        ShipAPI strikecraft = TestShip.fighter().build();
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(wing.getSourceShip()).thenReturn(carrier);
        when(strikecraft.getWing()).thenReturn(wing);
        return strikecraft;
    }
}
