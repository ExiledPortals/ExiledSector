package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WeaponSkillEffectTest {

    private static final float EPSILON = 1e-4f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private SettingsAPI settings;

    private MutableShipStatsAPI stats;

    private ShipAPI ship;

    @BeforeEach
    void setUp() {
        settings = game.settings();
        ship = TestShip.create();
        stats = ship.getMutableStats();
    }

    private void giveDMods(int count) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        HullModSpecAPI dmod = mock(HullModSpecAPI.class);
        when(dmod.hasTag(Tags.HULLMOD_DMOD)).thenReturn(true);
        when(settings.getHullModSpec(anyString())).thenReturn(dmod);
        when(variant.getHullMods()).thenReturn(IntStream.range(0, count).mapToObj(i -> "dmod_" + i).toList());
        when(stats.getVariant()).thenReturn(variant);
    }

    @Test
    void perDModWeaponDamageMultipliesEveryWeaponTypeOnceWithoutDoublingOnBeams() {
        giveDMods(2);
        MutableStat ballistic = stats.getBallisticWeaponDamageMult();
        MutableStat missile = stats.getMissileWeaponDamageMult();
        MutableStat energy = stats.getEnergyWeaponDamageMult();
        MutableStat beam = stats.getBeamWeaponDamageMult();

        WeaponSkillEffect.WEAPON_DAMAGE_MULT_PER_DMOD.apply(stats, "mod_id", 10f);

        assertEquals(1.21f, ballistic.getModifiedValue(), EPSILON);
        assertEquals(1.21f, missile.getModifiedValue(), EPSILON);
        assertEquals(1.21f, energy.getModifiedValue(), EPSILON);
        assertEquals(1f, beam.getModifiedValue(), EPSILON);
    }

    @Test
    void perDModRateOfFireAddsToItsOtherPercentsAndFluxCostMultipliesForEachCountedDMod() {
        giveDMods(SkillEffectSupport.MAX_COUNTED_DMODS + 2);
        MutableStat ballisticRateOfFire = stats.getBallisticRoFMult();
        ballisticRateOfFire.modifyPercent("other", 10f);
        MutableStat missileRateOfFire = stats.getMissileRoFMult();
        MutableStat energyRateOfFire = stats.getEnergyRoFMult();
        StatBonus ballisticFluxCost = stats.getBallisticWeaponFluxCostMod();
        StatBonus missileFluxCost = stats.getMissileWeaponFluxCostMod();
        StatBonus energyFluxCost = stats.getEnergyWeaponFluxCostMod();
        energyFluxCost.modifyPercent("other", -10f);

        WeaponSkillEffect.WEAPON_RATE_OF_FIRE_PERCENT_PER_DMOD.apply(stats, "mod_id", 2f);
        WeaponSkillEffect.WEAPON_FLUX_COST_MULT_PER_DMOD.apply(stats, "mod_id", -2f);

        assertEquals(1.2f, ballisticRateOfFire.getModifiedValue(), EPSILON);
        assertEquals(1.1f, missileRateOfFire.getModifiedValue(), EPSILON);
        assertEquals(1.1f, energyRateOfFire.getModifiedValue(), EPSILON);
        float fiveDModsLess = (float) Math.pow(0.98, SkillEffectSupport.MAX_COUNTED_DMODS);
        assertEquals(100f * fiveDModsLess, ballisticFluxCost.computeEffective(100f), EPSILON);
        assertEquals(100f * fiveDModsLess, missileFluxCost.computeEffective(100f), EPSILON);
        assertEquals(90f * fiveDModsLess, energyFluxCost.computeEffective(100f), EPSILON);
        assertTrue(WeaponSkillEffect.WEAPON_FLUX_COST_MULT_PER_DMOD.lowerIsBetter());
    }

    private MutableStat ballisticDamageWithBurnLevel(float baseBurn, float burnChange) {
        MutableStat burn = stats.getMaxBurnLevel();
        burn.setBaseValue(baseBurn);
        burn.modifyFlat("other", burnChange);
        MutableStat ballistic = stats.getBallisticWeaponDamageMult();
        WeaponSkillEffect.BALLISTIC_WEAPON_DAMAGE_PER_BURN_LEVEL_MULT.apply(stats, "mod_id", 5f);
        WeaponSkillEffect.BALLISTIC_WEAPON_DAMAGE_PER_BURN_LEVEL_MULT.applyAfterShipCreation(ship, "mod_id", 5f);
        return ballistic;
    }

    @Test
    void ballisticDamageGrowsWithEachBurnLevelAboveTheHullsDefault() {
        assertEquals(1.1f, ballisticDamageWithBurnLevel(9f, 2f).getModifiedValue(), EPSILON);
    }

    @Test
    void burnDamageAlsoReachesTheFleetMembersStatsAfterTheTreesOwnBurnBonuses() {
        MutableStat burn = stats.getMaxBurnLevel();
        burn.setBaseValue(9f);
        burn.modifyFlat("other", 2f);
        MutableStat ballistic = stats.getBallisticWeaponDamageMult();

        WeaponSkillEffect.BALLISTIC_WEAPON_DAMAGE_PER_BURN_LEVEL_MULT.apply(stats, "mod_id", 5f);

        assertEquals(1.1f, ballistic.getModifiedValue(), EPSILON);
        assertTrue(WeaponSkillEffect.BALLISTIC_WEAPON_DAMAGE_PER_BURN_LEVEL_MULT.appliesAfterOtherEffects());
        assertTrue(WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.appliesAfterOtherEffects());
    }

    @Test
    void aBurnLevelBelowTheHullsDefaultNeverReducesBallisticDamage() {
        assertEquals(1f, ballisticDamageWithBurnLevel(9f, -3f).getModifiedValue(), EPSILON);
    }

    @Test
    void energyRangeGrowsWithSensorStrengthOnEnergyWeaponsOnly() {
        StatBonus energyRange = stats.getEnergyWeaponRangeBonus();
        StatBonus beamRange = stats.getBeamWeaponRangeBonus();
        StatBonus ballisticRange = stats.getBallisticWeaponRangeBonus();
        stats.getSensorStrength().setBaseValue(120f);

        WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.applyAfterShipCreation(ship, "mod_id", 0.5f);

        assertEquals(60f, energyRange.getFlatBonus(), EPSILON);
        assertEquals(0f, beamRange.getFlatBonus(), EPSILON);
        assertEquals(0f, ballisticRange.getFlatBonus(), EPSILON);
    }

    @Test
    void sensorStrengthPercentFromTheTreeRaisesTheEnergyRangeBonus() {
        StatBonus energyRange = stats.getEnergyWeaponRangeBonus();
        stats.getSensorStrength().setBaseValue(100f);

        LogisticsSkillEffect.SENSOR_STRENGTH_PERCENT.apply(stats, "comsec", 20f);
        WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.apply(stats, "mod_id", 0.5f);

        assertFalse(LogisticsSkillEffect.SENSOR_STRENGTH_PERCENT.appliesAfterOtherEffects());
        assertEquals(60f, energyRange.getFlatBonus(), EPSILON);
    }

    @Test
    void sensorRangeAlsoReachesBallisticWeaponsWhenTheyCountAsEnergy() {
        StatBonus energyRange = stats.getEnergyWeaponRangeBonus();
        StatBonus ballisticRange = stats.getBallisticWeaponRangeBonus();
        stats.getSensorStrength().setBaseValue(120f);

        WeaponSkillEffect.BALLISTIC_COUNTS_AS_ENERGY.apply(stats, "fafnir", 0f);
        WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.applyAfterShipCreation(ship, "mod_id", 0.5f);

        assertEquals(60f, energyRange.getFlatBonus(), EPSILON);
        assertEquals(60f, ballisticRange.getFlatBonus(), EPSILON);
    }

    @Test
    void ballisticRangeGrowsWithSensorStrengthAlongsideTheEnergyBonus() {
        StatBonus energyRange = stats.getEnergyWeaponRangeBonus();
        StatBonus ballisticRange = stats.getBallisticWeaponRangeBonus();
        stats.getSensorStrength().setBaseValue(120f);

        WeaponSkillEffect.BALLISTIC_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.applyAfterShipCreation(ship, "picket_ballistic", 0.5f);
        WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.applyAfterShipCreation(ship, "picket_energy", 0.5f);

        assertTrue(WeaponSkillEffect.BALLISTIC_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.appliesAfterOtherEffects());
        assertEquals(60f, energyRange.getFlatBonus(), EPSILON);
        assertEquals(60f, ballisticRange.getFlatBonus(), EPSILON);
    }

    @Test
    void ballisticCountsAsEnergySetsItsFlagWhateverTheMagnitude() {
        WeaponSkillEffect.BALLISTIC_COUNTS_AS_ENERGY.apply(stats, "fafnir", 0f);

        assertTrue(BallisticAsEnergy.active(stats));
    }

    @Test
    void sensorRangeAlsoReachesTheFleetMembersStatsSoWeaponTooltipsShowIt() {
        StatBonus energyRange = stats.getEnergyWeaponRangeBonus();
        stats.getSensorStrength().setBaseValue(120f);

        WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.apply(stats, "mod_id", 0.5f);
        WeaponSkillEffect.ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT.applyAfterShipCreation(ship, "mod_id", 0.5f);

        assertEquals(60f, energyRange.getFlatBonus(), EPSILON);
    }

    @Test
    void largeBallisticOpCostUsesTheKeyVanillasHeavyBallisticsIntegrationReads() {
        StatBonus largeBallistic = stats.getDynamic().getMod("large_ballistic_mod");

        WeaponSkillEffect.BALLISTIC_WEAPON_LARGE_OP_COST_FLAT.apply(stats, "mod_id", -5f);

        assertEquals(-5f, largeBallistic.getFlatBonus(), EPSILON);
        assertTrue(WeaponSkillEffect.BALLISTIC_WEAPON_LARGE_OP_COST_FLAT.lowerIsBetter());
    }

    @Test
    void mediumBallisticOpCostUsesTheEnginesMediumBallisticKey() {
        StatBonus mediumBallistic = stats.getDynamic().getMod(Stats.MEDIUM_BALLISTIC_MOD);

        WeaponSkillEffect.BALLISTIC_WEAPON_MEDIUM_OP_COST_FLAT.apply(stats, "mod_id", -2f);

        assertEquals(-2f, mediumBallistic.getFlatBonus(), EPSILON);
        assertTrue(WeaponSkillEffect.BALLISTIC_WEAPON_MEDIUM_OP_COST_FLAT.lowerIsBetter());
    }

    @Test
    void pdFlagsSwitchTheVanillaBehaviourOnWhateverTheMagnitude() {
        StatBonus ignoresFlares = stats.getDynamic().getMod(Stats.PD_IGNORES_FLARES);
        StatBonus bestTargetLeading = stats.getDynamic().getMod(Stats.PD_BEST_TARGET_LEADING);

        WeaponSkillEffect.PD_IGNORES_DECOY_FLARES.apply(stats, "mod_id", 7f);
        WeaponSkillEffect.PD_BEST_TARGET_LEADING.apply(stats, "mod_id", 0.5f);

        assertEquals(1f, ignoresFlares.getFlatBonus(), EPSILON);
        assertEquals(1f, bestTargetLeading.getFlatBonus(), EPSILON);
        assertFalse(WeaponSkillEffect.PD_IGNORES_DECOY_FLARES.supportsTemporaryGating());
        assertFalse(WeaponSkillEffect.PD_BEST_TARGET_LEADING.supportsTemporaryGating());
    }

    private static WeaponAPI weapon(WeaponSize size, WeaponType type, boolean strike) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getSize()).thenReturn(size);
        when(weapon.getType()).thenReturn(type);
        when(weapon.hasAIHint(AIHints.STRIKE)).thenReturn(strike);
        return weapon;
    }

    @Test
    void onlySmallNonMissileNonStrikeWeaponsBecomePointDefence() {
        WeaponAPI smallBallistic = weapon(WeaponSize.SMALL, WeaponType.BALLISTIC, false);
        WeaponAPI smallEnergy = weapon(WeaponSize.SMALL, WeaponType.ENERGY, false);
        WeaponAPI smallMissile = weapon(WeaponSize.SMALL, WeaponType.MISSILE, false);
        WeaponAPI smallStrike = weapon(WeaponSize.SMALL, WeaponType.ENERGY, true);
        WeaponAPI mediumBallistic = weapon(WeaponSize.MEDIUM, WeaponType.BALLISTIC, false);
        when(ship.getAllWeapons()).thenReturn(List.of(smallBallistic, smallEnergy, smallMissile, smallStrike, mediumBallistic));

        WeaponSkillEffect.PD_RECLASSIFY_SMALL_WEAPONS.applyAfterShipCreation(ship, "mod_id", 1f);

        verify(smallBallistic).setPD(true);
        verify(smallEnergy).setPD(true);
        verify(smallMissile, never()).setPD(anyBoolean());
        verify(smallStrike, never()).setPD(anyBoolean());
        verify(mediumBallistic, never()).setPD(anyBoolean());
        assertFalse(WeaponSkillEffect.PD_RECLASSIFY_SMALL_WEAPONS.supportsTemporaryGating());
    }
}
