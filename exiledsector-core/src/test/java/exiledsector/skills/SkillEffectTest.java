package exiledsector.skills;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.SoundPlayerAPI;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.HullDamageAboutToBeTakenListener;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.RepairTrackerAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.battle.BattleSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.readiness.ReadinessSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.weapon.ScopedWeaponEffect;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;
import org.magiclib.util.MagicFakeBeam;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SkillEffectTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static void assertUnmodified(MutableStat stat) {
        assertTrue(stat.getFlatMods().isEmpty() && stat.getPercentMods().isEmpty() && stat.getMultMods().isEmpty());
    }

    @Test
    void hullModifiesTheHullBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus hullBonus = stats.getHullBonus();

        DefenseSkillEffect.HULL_PERCENT.apply(stats, "mod_id", 10f);

        assertEquals(10f, hullBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void hullFlatModifiesTheHullBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus hullBonus = stats.getHullBonus();

        DefenseSkillEffect.HULL_FLAT.apply(stats, "mod_id", 250f);

        assertEquals(250f, hullBonus.getFlatBonus("mod_id").getValue());
    }

    @Test
    void hullFlatDescribesAFlatChangeToHullPoints() {
        assertEquals("+250 to hull points.", DefenseSkillEffect.HULL_FLAT.description(250f).plain());
    }

    @Test
    void hullMultModifiesTheHullBonusStatMultiplicatively() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus hullBonus = stats.getHullBonus();

        DefenseSkillEffect.HULL_MULT.apply(stats, "mod_id", 2f);

        assertEquals(1.02f, hullBonus.getMultBonus("mod_id").getValue());
    }

    @Test
    void hullMultDescribesAMultiplicativeChangeToHullPoints() {
        assertEquals("2% more hull points.", DefenseSkillEffect.HULL_MULT.description(2f).plain());
    }

    @Test
    void armorModifiesTheArmorBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus armorBonus = stats.getArmorBonus();

        DefenseSkillEffect.ARMOR_PERCENT.apply(stats, "mod_id", 10f);

        assertEquals(10f, armorBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void fluxCapacityModifiesTheFluxCapacityStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat fluxCapacity = stats.getFluxCapacity();

        FluxSkillEffect.FLUX_CAPACITY_PERCENT.apply(stats, "mod_id", 1f);

        assertEquals(1f, fluxCapacity.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void fluxDissipationModifiesTheFluxDissipationStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat fluxDissipation = stats.getFluxDissipation();

        FluxSkillEffect.FLUX_DISSIPATION_PERCENT.apply(stats, "mod_id", 10f);

        assertEquals(10f, fluxDissipation.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void ballisticDamageModifiesOnlyTheBallisticDamageStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat ballistic = stats.getBallisticWeaponDamageMult();

        SkillEffect.byName("BALLISTIC_WEAPON_DAMAGE_PERCENT").apply(stats, "mod_id", 5f);

        assertEquals(5f, ballistic.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void missileDamageModifiesOnlyTheMissileDamageStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat missile = stats.getMissileWeaponDamageMult();

        SkillEffect.byName("MISSILE_WEAPON_DAMAGE_PERCENT").apply(stats, "mod_id", 5f);

        assertEquals(5f, missile.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void nonBeamEnergyDamageRaisesEnergyDamageAndCancelsItForBeams() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat energy = stats.getEnergyWeaponDamageMult();
        MutableStat beam = stats.getBeamWeaponDamageMult();

        SkillEffect.byName("NON_BEAM_ENERGY_WEAPON_DAMAGE_PERCENT").apply(stats, "mod_id", 5f);

        assertEquals(5f, energy.getPercentStatMod("mod_id").getValue());
        assertEquals(-5f, beam.getPercentStatMod("mod_id_nonBeamOffset").getValue());
    }

    @Test
    void beamDamageModifiesOnlyTheBeamDamageStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat beam = stats.getBeamWeaponDamageMult();

        SkillEffect.byName("BEAM_WEAPON_DAMAGE_PERCENT").apply(stats, "mod_id", 5f);

        assertEquals(5f, beam.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void energyDamageModifiesOnlyTheEnergyStatBecauseItAlreadyReachesBeams() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat energy = stats.getEnergyWeaponDamageMult();
        MutableStat beam = stats.getBeamWeaponDamageMult();

        SkillEffect.byName("ENERGY_WEAPON_DAMAGE_PERCENT").apply(stats, "mod_id", 5f);

        assertEquals(5f, energy.getPercentStatMod("mod_id").getValue());
        assertUnmodified(beam);
    }

    @Test
    void allWeaponDamageModifiesEachTypeStatButNotTheBeamStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat ballistic = stats.getBallisticWeaponDamageMult();
        MutableStat missile = stats.getMissileWeaponDamageMult();
        MutableStat energy = stats.getEnergyWeaponDamageMult();
        MutableStat beam = stats.getBeamWeaponDamageMult();

        SkillEffect.byName("WEAPON_DAMAGE_PERCENT").apply(stats, "mod_id", 5f);

        assertEquals(5f, ballistic.getPercentStatMod("mod_id").getValue());
        assertEquals(5f, missile.getPercentStatMod("mod_id").getValue());
        assertEquals(5f, energy.getPercentStatMod("mod_id").getValue());
        assertUnmodified(beam);
    }

    @Test
    void describeFormatsAWholeNumberMagnitudeWithoutADecimal() {
        assertEquals("10% increased hull points.", DefenseSkillEffect.HULL_PERCENT.description(10f).plain());
    }

    @Test
    void describeFormatsAFractionalMagnitudeWithADecimal() {
        assertEquals("0.5% increased flux capacity.", FluxSkillEffect.FLUX_CAPACITY_PERCENT.description(0.5f).plain());
    }

    @Test
    void describeUsesTheUnqualifiedNameForTheAllWeaponsScope() {
        assertEquals("5% increased weapon damage.", SkillEffect.byName("WEAPON_DAMAGE_PERCENT").description(5f).plain());
    }

    @Test
    void fuelCapacityModifiesTheFuelModStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus fuelMod = stats.getFuelMod();

        LogisticsSkillEffect.FUEL_CAPACITY_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, fuelMod.getPercentBonus("mod_id").getValue());
    }

    @Test
    void cargoCapacityModifiesTheCargoModStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus cargoMod = stats.getCargoMod();

        LogisticsSkillEffect.CARGO_CAPACITY_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, cargoMod.getPercentBonus("mod_id").getValue());
    }

    @Test
    void crewCapacityModifiesTheMaxCrewModStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus maxCrewMod = stats.getMaxCrewMod();

        LogisticsSkillEffect.CREW_CAPACITY_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, maxCrewMod.getPercentBonus("mod_id").getValue());
    }

    @Test
    void capacityMultsMultiplyFuelCargoAndCrew() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus fuelMod = stats.getFuelMod();
        StatBonus cargoMod = stats.getCargoMod();
        StatBonus maxCrewMod = stats.getMaxCrewMod();

        LogisticsSkillEffect.FUEL_CAPACITY_MULT.apply(stats, "mod_id", 1f);
        LogisticsSkillEffect.CARGO_CAPACITY_MULT.apply(stats, "mod_id", 1f);
        LogisticsSkillEffect.CREW_CAPACITY_MULT.apply(stats, "mod_id", 1f);

        assertEquals(1.01f, fuelMod.getMultBonus("mod_id").getValue());
        assertEquals(1.01f, cargoMod.getMultBonus("mod_id").getValue());
        assertEquals(1.01f, maxCrewMod.getMultBonus("mod_id").getValue());
    }

    @Test
    void missileManeuverabilityModifiesAccelerationTurnRateAndTurnAcceleration() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus acceleration = stats.getMissileAccelerationBonus();
        StatBonus maxTurnRate = stats.getMissileMaxTurnRateBonus();
        StatBonus turnAcceleration = stats.getMissileTurnAccelerationBonus();

        ScopedWeaponEffect.find(WeaponStatFamily.FLIGHT_MANEUVERABILITY, WeaponScope.MISSILE, StatMode.PERCENT).apply(stats, "mod_id", -30f);

        assertEquals(-30f, acceleration.getPercentBonus("mod_id").getValue());
        assertEquals(-30f, maxTurnRate.getPercentBonus("mod_id").getValue());
        assertEquals(-30f, turnAcceleration.getPercentBonus("mod_id").getValue());
    }

    @Test
    void sensorProfileModifiesTheSensorProfileStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat sensorProfile = stats.getSensorProfile();

        LogisticsSkillEffect.SENSOR_PROFILE_PERCENT.apply(stats, "mod_id", -10f);

        assertEquals(-10f, sensorProfile.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void phaseHullSensorProfileOnlyAppliesToPhaseHulls() {
        MutableShipStatsAPI phaseStats = statsForHull(true);
        MutableShipStatsAPI shieldedStats = statsForHull(false);

        LogisticsSkillEffect.PHASE_HULL_SENSOR_PROFILE_PERCENT.apply(phaseStats, "mod_id", -25f);
        LogisticsSkillEffect.PHASE_HULL_SENSOR_PROFILE_PERCENT.apply(shieldedStats, "mod_id", -25f);

        assertEquals(-25f, phaseStats.getSensorProfile().getPercentStatMod("mod_id").getValue());
        assertUnmodified(shieldedStats.getSensorProfile());
        assertTrue(LogisticsSkillEffect.PHASE_HULL_SENSOR_PROFILE_PERCENT.lowerIsBetter());
        assertEquals("25% reduced sensor profile on phase hulls.",
                LogisticsSkillEffect.PHASE_HULL_SENSOR_PROFILE_PERCENT.description(-25f).plain());
    }

    private static MutableShipStatsAPI statsForHull(boolean phase) {
        TestHullSpec hullSpec = TestHullSpec.hullSpec();
        return TestShip.ship().variant(TestVariant.of((phase ? hullSpec.phase() : hullSpec).build())).build().getMutableStats();
    }

    @Test
    void fluxDissipationPerFluxVentScalesWithTheVentCount() {
        MutableShipStatsAPI stats = TestStats.create();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(stats.getVariant()).thenReturn(variant);
        when(variant.getNumFluxVents()).thenReturn(20);
        MutableStat fluxDissipation = stats.getFluxDissipation();

        FluxSkillEffect.FLUX_DISSIPATION_PER_FLUX_VENT_FLAT.apply(stats, "mod_id", -5f);

        assertEquals(-100f, fluxDissipation.getFlatStatMod("mod_id_vents").getValue());
        assertEquals("-5 to flux dissipation per flux vent.",
                FluxSkillEffect.FLUX_DISSIPATION_PER_FLUX_VENT_FLAT.description(-5f).plain());
    }

    @Test
    void zeroFluxBoostFluxLevelRaisesTheMinimumFluxLevelAsAFraction() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat zeroFluxLevel = stats.getZeroFluxMinimumFluxLevel();

        FluxSkillEffect.ZERO_FLUX_BOOST_FLUX_LEVEL_PERCENT.apply(stats, "mod_id", 10f);

        assertEquals(0.1f, zeroFluxLevel.getFlatStatMod("mod_id").getValue());
    }

    @Test
    void whilePhasedEffectsOnlyApplyWhileTheShipIsPhased() {
        ShipAPI ship = mock(ShipAPI.class);
        MutableShipStatsAPI stats = TestStats.create();
        when(ship.getMutableStats()).thenReturn(stats);
        MutableStat fluxDissipation = stats.getFluxDissipation();
        MutableStat ballisticRegen = stats.getBallisticAmmoRegenMult();
        MutableStat energyRegen = stats.getEnergyAmmoRegenMult();
        MutableStat missileRegen = stats.getMissileAmmoRegenMult();

        when(ship.isPhased()).thenReturn(true);
        PhaseSkillEffect.FLUX_DISSIPATION_WHILE_PHASED_PERCENT.advanceInCombat(ship, "mod_id", 25f);
        PhaseSkillEffect.AMMO_REGEN_WHILE_PHASED_PERCENT.advanceInCombat(ship, "mod_id", 100f);
        assertEquals(25f, fluxDissipation.getPercentStatMod("mod_id").getValue());
        assertEquals(100f, ballisticRegen.getPercentStatMod("mod_id").getValue());
        assertEquals(100f, energyRegen.getPercentStatMod("mod_id").getValue());
        assertEquals(100f, missileRegen.getPercentStatMod("mod_id").getValue());

        when(ship.isPhased()).thenReturn(false);
        PhaseSkillEffect.FLUX_DISSIPATION_WHILE_PHASED_PERCENT.advanceInCombat(ship, "mod_id", 25f);
        assertEquals(0f, fluxDissipation.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void timeflowModifiesTheShipTimeMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat timeMult = stats.getTimeMult();

        MovementSkillEffect.TIMEFLOW_PERCENT.apply(stats, "mod_id", 10f);

        assertEquals(10f, timeMult.getPercentStatMod("mod_id").getValue());
        assertEquals("10% increased time flow.", MovementSkillEffect.TIMEFLOW_PERCENT.description(10f).plain());
    }

    @Test
    void sensorStrengthModifiesTheSensorStrengthStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat sensorStrength = stats.getSensorStrength();

        LogisticsSkillEffect.SENSOR_STRENGTH_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, sensorStrength.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void combatVisionModifiesTheSightRadiusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus sightRadius = stats.getSightRadiusMod();

        LogisticsSkillEffect.COMBAT_VISION.apply(stats, "mod_id", 1000f);

        assertEquals(1000f, sightRadius.getFlatBonus("mod_id").getValue());
    }

    @Test
    void coronaResistanceDescribesItsMultiplierTheWayItAppliesIt() {
        MutableShipStatsAPI stats = TestStats.create();

        LogisticsSkillEffect.CORONA_RESISTANCE_MULT.apply(stats, "mod_id", -25f);

        assertEquals(0.75f, stats.getDynamic().getStat(com.fs.starfarer.api.impl.campaign.ids.Stats.CORONA_EFFECT_MULT).getMultStatMod("mod_id").getValue());
        assertEquals("25% less combat readiness loss from being in a solar corona or a deep hyperspace storm.",
                LogisticsSkillEffect.CORONA_RESISTANCE_MULT.description(-25f).plain());
        assertTrue(LogisticsSkillEffect.CORONA_RESISTANCE_MULT.lowerIsBetter());
    }

    @Test
    void ballisticWeaponRangeModifiesTheBallisticRangeBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus rangeBonus = stats.getBallisticWeaponRangeBonus();

        SkillEffect.byName("BALLISTIC_WEAPON_RANGE_PERCENT").apply(stats, "mod_id", 15f);

        assertEquals(15f, rangeBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void energyWeaponRangeModifiesTheEnergyRangeBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus rangeBonus = stats.getEnergyWeaponRangeBonus();

        SkillEffect.byName("ENERGY_WEAPON_RANGE_PERCENT").apply(stats, "mod_id", 15f);

        assertEquals(15f, rangeBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void beamWeaponRangeModifiesTheBeamRangeBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus rangeBonus = stats.getBeamWeaponRangeBonus();

        SkillEffect.byName("BEAM_WEAPON_RANGE_PERCENT").apply(stats, "mod_id", 15f);

        assertEquals(15f, rangeBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void ballisticAmmoModifiesTheBallisticAmmoBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus ammoBonus = stats.getBallisticAmmoBonus();

        SkillEffect.byName("BALLISTIC_WEAPON_AMMO_PERCENT").apply(stats, "mod_id", 20f);

        assertEquals(20f, ammoBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void energyAmmoModifiesTheEnergyAmmoBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus ammoBonus = stats.getEnergyAmmoBonus();

        SkillEffect.byName("ENERGY_WEAPON_AMMO_PERCENT").apply(stats, "mod_id", 20f);

        assertEquals(20f, ammoBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void missileAmmoModifiesTheMissileAmmoBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus ammoBonus = stats.getMissileAmmoBonus();

        SkillEffect.byName("MISSILE_WEAPON_AMMO_PERCENT").apply(stats, "mod_id", 25f);

        assertEquals(25f, ammoBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void weaponTurnRateModifiesBothTheNonBeamAndBeamTurnRateStats() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus turnRateBonus = stats.getWeaponTurnRateBonus();
        StatBonus beamTurnRateBonus = stats.getBeamWeaponTurnRateBonus();

        SkillEffect.byName("WEAPON_TURN_RATE_PERCENT").apply(stats, "mod_id", 20f);

        assertEquals(20f, turnRateBonus.getPercentBonus("mod_id").getValue());
        assertEquals(20f, beamTurnRateBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void shieldArcModifiesTheShieldArcBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus arcBonus = stats.getShieldArcBonus();

        ShieldSkillEffect.SHIELD_ARC_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, arcBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void shieldUpkeepModifiesTheShieldUpkeepMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat upkeepMult = stats.getShieldUpkeepMult();

        ShieldSkillEffect.SHIELD_UPKEEP_PERCENT.apply(stats, "mod_id", -15f);

        assertEquals(-15f, upkeepMult.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void shieldAbsorptionModifiesTheShieldAbsorptionMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat absorptionMult = stats.getShieldAbsorptionMult();

        ShieldSkillEffect.SHIELD_ABSORPTION_PERCENT.apply(stats, "mod_id", -10f);

        assertEquals(-10f, absorptionMult.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void shieldTurnRateModifiesTheShieldTurnRateMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat turnRateMult = stats.getShieldTurnRateMult();

        ShieldSkillEffect.SHIELD_TURN_RATE_PERCENT.apply(stats, "mod_id", 15f);

        assertEquals(15f, turnRateMult.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void shieldRaiseRateModifiesTheShieldUnfoldRateMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat unfoldRateMult = stats.getShieldUnfoldRateMult();

        ShieldSkillEffect.SHIELD_RAISE_RATE_PERCENT.apply(stats, "mod_id", 15f);

        assertEquals(15f, unfoldRateMult.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void weaponDurabilityModifiesTheWeaponHealthBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus healthBonus = stats.getWeaponHealthBonus();

        SkillEffect.byName("WEAPON_DURABILITY_PERCENT").apply(stats, "mod_id", 20f);

        assertEquals(20f, healthBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void engineDurabilityModifiesTheEngineHealthBonusStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus healthBonus = stats.getEngineHealthBonus();

        DefenseSkillEffect.ENGINE_DURABILITY_PERCENT.apply(stats, "mod_id", 15f);

        assertEquals(15f, healthBonus.getPercentBonus("mod_id").getValue());
    }

    @Test
    void topSpeedModifiesTheMaxSpeedStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat maxSpeed = stats.getMaxSpeed();

        MovementSkillEffect.TOP_SPEED_PERCENT.apply(stats, "mod_id", 15f);

        assertEquals(15f, maxSpeed.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void peakCrDurationModifiesThePeakCRDurationStat() {
        MutableShipStatsAPI stats = TestStats.create();
        StatBonus peakCrDuration = stats.getPeakCRDuration();

        ReadinessSkillEffect.PEAK_CR_DURATION_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, peakCrDuration.getPercentBonus("mod_id").getValue());
    }

    @Test
    void weaponRangeFalloffModifiesTheWeaponRangeMultPastThresholdStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat rangeMultPastThreshold = stats.getWeaponRangeMultPastThreshold();

        SkillEffect.byName("WEAPON_RANGE_FALLOFF_PERCENT").apply(stats, "mod_id", -15f);

        assertEquals(-15f, rangeMultPastThreshold.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void repairTimeModifiesBothWeaponAndEngineRepairTimeStats() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat weaponRepairTime = stats.getCombatWeaponRepairTimeMult();
        MutableStat engineRepairTime = stats.getCombatEngineRepairTimeMult();

        DefenseSkillEffect.REPAIR_TIME_PERCENT.apply(stats, "mod_id", -20f);

        assertEquals(-20f, weaponRepairTime.getPercentStatMod("mod_id").getValue());
        assertEquals(-20f, engineRepairTime.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void missileGuidanceModifiesTheMissileGuidanceStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat missileGuidance = stats.getMissileGuidance();

        SkillEffect.byName("MISSILE_WEAPON_GUIDANCE_FLAT").apply(stats, "mod_id", 1f);

        assertEquals(1f, missileGuidance.getFlatStatMod("mod_id").getValue());
    }

    @Test
    void crRecoveryRateModifiesTheBaseCRRecoveryRateStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat crRecoveryRate = stats.getBaseCRRecoveryRatePercentPerDay();

        ReadinessSkillEffect.CR_RECOVERY_RATE_PERCENT.apply(stats, "mod_id", 15f);

        assertEquals(15f, crRecoveryRate.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void crewLossModifiesTheCrewLossMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat crewLossMult = stats.getCrewLossMult();

        LogisticsSkillEffect.CREW_LOSS_PERCENT.apply(stats, "mod_id", -15f);

        assertEquals(-15f, crewLossMult.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void energyDamageTakenModifiesTheEnergyDamageTakenMultStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat damageTakenMult = stats.getEnergyDamageTakenMult();
        MutableStat shieldDamageTakenMult = stats.getEnergyShieldDamageTakenMult();

        DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT.apply(stats, "mod_id", -10f);

        assertEquals(-10f, damageTakenMult.getPercentStatMod("mod_id").getValue());
        assertEquals(-10f, shieldDamageTakenMult.getPercentStatMod("mod_id").getValue());
    }

    @Test
    void describeUsesIncreasesForAPositiveBidirectionalMagnitude() {
        assertEquals("20% increased peak performance time.", ReadinessSkillEffect.PEAK_CR_DURATION_PERCENT.description(20f).plain());
    }

    @Test
    void describeUsesDecreasesForANegativeBidirectionalMagnitude() {
        assertEquals("20% reduced peak performance time.", ReadinessSkillEffect.PEAK_CR_DURATION_PERCENT.description(-20f).plain());
    }

    @Test
    void fighterBaysFlatModifiesTheNumFighterBaysStat() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat numFighterBays = stats.getNumFighterBays();

        FighterSkillEffect.FIGHTER_BAYS_FLAT.apply(stats, "mod_id", 1f);

        assertEquals(1f, numFighterBays.getFlatStatMod("mod_id").getValue());
    }

    @Test
    void fighterBaysFlatDescribesTheBayCountOnly() {
        assertEquals("+1 to number of strikecraft bays.", FighterSkillEffect.FIGHTER_BAYS_FLAT.description(1f).plain());
    }

    @Test
    void fighterBaysFlatHasADeallocationWarning() {
        assertEquals("Unallocating it returns any strikecraft wing in the bay it adds to your cargo.",
                FighterSkillEffect.FIGHTER_BAYS_FLAT.deallocationWarning(1f).plain());
    }

    @Test
    void mostEffectsHaveNoDeallocationWarning() {
        assertNull(DefenseSkillEffect.HULL_PERCENT.deallocationWarning(10f));
    }

    @Test
    void fighterWeaponDamageDoesNotTouchTheCarrierStatsDirectly() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);

        FighterSkillEffect.FIGHTER_WEAPON_DAMAGE_PERCENT.apply(stats, "mod_id", 15f);

        verifyNoInteractions(stats);
    }

    @Test
    void fighterWeaponDamageModifiesTheFighterSOwnWeaponDamageStats() {
        ShipAPI fighter = TestShip.fighter().build();
        MutableShipStatsAPI fighterStats = fighter.getMutableStats();

        FighterSkillEffect.FIGHTER_WEAPON_DAMAGE_PERCENT.applyToFighterSpawnedByShip(fighter, mock(ShipAPI.class), "mod_id", 15f);

        assertEquals(15f, fighterStats.getBallisticWeaponDamageMult().getPercentStatMod("mod_id").getValue());
        assertEquals(15f, fighterStats.getMissileWeaponDamageMult().getPercentStatMod("mod_id").getValue());
        assertEquals(15f, fighterStats.getEnergyWeaponDamageMult().getPercentStatMod("mod_id").getValue());
        assertUnmodified(fighterStats.getBeamWeaponDamageMult());
    }

    @Test
    void fighterTopSpeedDoesNotTouchTheCarrierStatsDirectly() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);

        FighterSkillEffect.FIGHTER_TOP_SPEED_PERCENT.apply(stats, "mod_id", 15f);

        verifyNoInteractions(stats);
    }

    @Test
    void fighterTopSpeedModifiesTheFighterSOwnMaxSpeedStat() {
        ShipAPI fighter = TestShip.fighter().build();

        FighterSkillEffect.FIGHTER_TOP_SPEED_PERCENT.applyToFighterSpawnedByShip(fighter, mock(ShipAPI.class), "mod_id", 15f);

        assertEquals(15f, fighter.getMutableStats().getMaxSpeed().getPercentStatMod("mod_id").getValue());
    }

    @Test
    void shieldDamageTakenIsLowerIsBetterForEveryFighterRoleLikeTheAllFighterVersion() {
        assertTrue(FighterSkillEffect.FIGHTER_SHIELD_DAMAGE_TAKEN_PERCENT.lowerIsBetter());
        assertTrue(FighterSkillEffect.FIGHTER_ROLE_SHIELD_DAMAGE_TAKEN_PERCENT.lowerIsBetter());
        assertTrue(FighterSkillEffect.INTERCEPTOR_ROLE_SHIELD_DAMAGE_TAKEN_PERCENT.lowerIsBetter());
        assertTrue(FighterSkillEffect.BOMBER_ROLE_SHIELD_DAMAGE_TAKEN_PERCENT.lowerIsBetter());
        assertTrue(FighterSkillEffect.SUPPORT_ROLE_SHIELD_DAMAGE_TAKEN_PERCENT.lowerIsBetter());
        assertFalse(FighterSkillEffect.BOMBER_ROLE_ARMOR_PERCENT.lowerIsBetter());
        assertFalse(FighterSkillEffect.FIGHTER_TOP_SPEED_PERCENT.lowerIsBetter());
    }

    @Test
    void removeAllFighterBaysTakesAwayOnlyTheHullsOwnBaysLikeVanilla() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat numFighterBays = stats.getNumFighterBays();
        numFighterBays.setBaseValue(2f);
        numFighterBays.modifyFlat("other", 1f);

        FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS.apply(stats, "mod_id", 0f);

        assertEquals(1f, numFighterBays.getModifiedValue(), 1e-4f);
    }

    @Test
    void convertedFighterBayCanOnlyBeAllocatedWhenEveryWingIsBuiltIn() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType front = com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT;
        ShipFacts builtInWingsOnly = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, front).baseArmor(1000f).onlyBuiltInWings(true).build();

        assertNull(FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS.blockAllocationReason(builtInWingsOnly, front));
        assertNotNull(FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS.blockAllocationReason(ANY_SHIP, front));
    }

    @Test
    void convertedHangarAddsTheExtraBayVastHangarGrants() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getDynamic().getMod(com.fs.starfarer.api.impl.campaign.ids.Stats.CONVERTED_HANGAR_MOD).modifyFlat("vast_hangar", 1f);

        FighterSkillEffect.CONVERTED_HANGAR_FIGHTER_BAYS_FLAT.apply(stats, "mod_id", 1f);

        assertEquals(2f, stats.getNumFighterBays().getModifiedValue(), 1e-4f);
    }

    @Test
    void cargoCapacityPerFighterBayScalesWithTheShipSOwnBayCount() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getNumFighterBays().setBaseValue(3f);

        LogisticsSkillEffect.CARGO_CAPACITY_PER_FIGHTER_BAY.apply(stats, "mod_id", 50f);

        assertEquals(150f, stats.getCargoMod().getFlatBonus("mod_id").getValue());
    }

    @Test
    void minCrewPercentPerFighterBayScalesWithBayCount() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getNumFighterBays().setBaseValue(2f);

        LogisticsSkillEffect.MIN_CREW_PERCENT_PER_FIGHTER_BAY.apply(stats, "mod_id", -20f);

        assertEquals(-40f, stats.getMinCrewMod().getPercentBonus("mod_id").getValue());
    }

    @Test
    void minCrewPercentPerFighterBayIsCappedAtNegativeEighty() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getNumFighterBays().setBaseValue(6f);

        LogisticsSkillEffect.MIN_CREW_PERCENT_PER_FIGHTER_BAY.apply(stats, "mod_id", -20f);

        assertEquals(-80f, stats.getMinCrewMod().getPercentBonus("mod_id").getValue());
    }

    @Test
    void removeShieldSetsShieldTypeToNoneAfterShipCreation() {
        ShipAPI ship = mock(ShipAPI.class);

        ShieldSkillEffect.REMOVE_SHIELD.applyAfterShipCreation(ship, "mod_id", 0f);

        verify(ship).setShield(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE, 0f, 1f, 1f);
    }

    @Test
    void createFrontShieldIfNoneInstallsAShieldWhenTheShipHasNone() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getShield()).thenReturn(null);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getShieldType()).thenReturn(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE);
        when(ship.getHullSpec()).thenReturn(hullSpec);

        ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE.applyAfterShipCreation(ship, "mod_id", 0f);

        verify(ship).setShield(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, 0.5f, 1.2f, 90f);
    }

    @Test
    void createFrontShieldIfNoneDoesNothingWhenTheShipAlreadyHasAShield() {
        ShipAPI ship = mock(ShipAPI.class);
        com.fs.starfarer.api.combat.ShieldAPI existingShield = mock(com.fs.starfarer.api.combat.ShieldAPI.class);
        when(ship.getShield()).thenReturn(existingShield);

        ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE.applyAfterShipCreation(ship, "mod_id", 0f);

        verify(ship, never()).setShield(any(), anyFloat(), anyFloat(), anyFloat());
    }

    @Test
    void convertShieldToFrontChangesAnExistingShieldSType() {
        ShipAPI ship = mock(ShipAPI.class);
        com.fs.starfarer.api.combat.ShieldAPI shield = mock(com.fs.starfarer.api.combat.ShieldAPI.class);
        when(ship.getShield()).thenReturn(shield);

        ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT.applyAfterShipCreation(ship, "mod_id", 0f);

        verify(shield).setType(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT);
    }

    @Test
    void convertShieldToFrontDoesNothingWhenTheShipHasNoShield() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getShield()).thenReturn(null);

        assertDoesNotThrow(() -> ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT.applyAfterShipCreation(ship, "mod_id", 0f));
    }

    @Test
    void theRangeCapLowersAnotherThresholdInsteadOfAddingToIt() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat threshold = stats.getWeaponRangeThreshold();
        MutableStat pastThreshold = stats.getWeaponRangeMultPastThreshold();

        threshold.modifyFlat("safety_overrides", 450f);
        WeaponSkillEffect.NON_MISSILE_WEAPON_RANGE_CAP_FLAT.apply(stats, "cap", 500f);
        assertEquals(450f, threshold.getModifiedValue(), 1e-3f);
        assertEquals(0f, pastThreshold.getModifiedValue(), 1e-6f);

        threshold.modifyFlat("long_range_node", 800f);
        WeaponSkillEffect.NON_MISSILE_WEAPON_RANGE_CAP_FLAT.apply(stats, "cap", 500f);
        assertEquals(500f, threshold.getModifiedValue(), 1e-3f);

        threshold.unmodifyFlat("safety_overrides");
        threshold.unmodifyFlat("long_range_node");
        WeaponSkillEffect.NON_MISSILE_WEAPON_RANGE_CAP_FLAT.apply(stats, "cap", 500f);
        assertEquals(500f, threshold.getModifiedValue(), 1e-3f);
    }

    @Test
    void aFixedShieldArcIsSetToTheMagnitudeAfterTheShipIsBuilt() {
        ShipAPI ship = mock(ShipAPI.class);
        com.fs.starfarer.api.combat.ShieldAPI shield = mock(com.fs.starfarer.api.combat.ShieldAPI.class);
        when(ship.getShield()).thenReturn(shield);
        when(shield.getType()).thenReturn(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT);

        ShieldSkillEffect.SHIELD_ARC_FIXED.applyAfterShipCreation(ship, "mod_id", 100f);

        verify(shield).setArc(100f);
    }

    @Test
    void convertShieldToOmniChangesAnExistingShieldSType() {
        ShipAPI ship = mock(ShipAPI.class);
        com.fs.starfarer.api.combat.ShieldAPI shield = mock(com.fs.starfarer.api.combat.ShieldAPI.class);
        when(ship.getShield()).thenReturn(shield);

        ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI.applyAfterShipCreation(ship, "mod_id", 0f);

        verify(shield).setType(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI);
    }

    @Test
    void resolveDisplayShieldTypeConvertsAnExistingShieldToFront() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI, List.of(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, result);
    }

    @Test
    void resolveDisplayShieldTypeConvertsAnExistingShieldToOmni() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, List.of(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI, result);
    }

    @Test
    void resolveDisplayShieldTypeDoesNothingWhenTheHullHasNoShieldToConvert() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE, List.of(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE, result);
    }

    @Test
    void resolveDisplayShieldTypeRemovesTheShield() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, List.of(ShieldSkillEffect.REMOVE_SHIELD));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE, result);
    }

    @Test
    void resolveDisplayShieldTypeCreatesAFrontShieldWhenTheHullHasNone() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE, List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, result);
    }

    @Test
    void resolveDisplayShieldTypeDoesNotOverrideAnExistingShieldWithTheMakeshiftOne() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI, List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI, result);
    }

    @Test
    void resolveDisplayShieldTypeAppliesEffectsInAllocationOrder() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE,
                List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI, result);
    }

    @Test
    void resolveDisplayShieldTypeIgnoresUnrelatedEffects() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType result = ShieldSkillEffect.resolveDisplayShieldType(
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, List.of(ShieldSkillEffect.SHIELD_ARC_PERCENT));

        assertEquals(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT, result);
    }

    private static final ShipFacts ANY_SHIP = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT)
            .baseArmor(1000f).build();

    private static String shieldBlock(SkillEffect effect, com.fs.starfarer.api.combat.ShieldAPI.ShieldType currentShieldType) {
        return effect.blockAllocationReason(ANY_SHIP, currentShieldType);
    }

    @Test
    void shieldConversionsAreBlockedOnlyWhenTheShipAlreadyHasThatShield() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType front = com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT;
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType omni = com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI;

        assertEquals("Ship already has front shields.", shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT, front));
        assertNull(shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT, omni));
        assertEquals("Ship already has omni-directional shields.", shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI, omni));
        assertNull(shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI, front));
        assertNull(shieldBlock(ShieldSkillEffect.SHIELD_ARC_PERCENT, front));
    }

    @Test
    void removeShieldNeedsAShieldAndThePhaseCloakIsNotOne() {
        assertEquals("Ship has no shields.",
                shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE));
        assertEquals("Ship has no shields.",
                shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, com.fs.starfarer.api.combat.ShieldAPI.ShieldType.PHASE));
        assertNull(shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT));
        assertNull(shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, com.fs.starfarer.api.combat.ShieldAPI.ShieldType.OMNI));
    }

    @Test
    void theRecoveryBonusIsWithheldFromNpcShipsWhileOtherEffectsApply() {
        assertFalse(DefenseSkillEffect.SHIP_RECOVERY_CHANCE_BONUS.appliesToNpcShips());
        assertTrue(DefenseSkillEffect.HULL_PERCENT.appliesToNpcShips());
        assertTrue(DefenseSkillEffect.BREAK_PROBABILITY_PERCENT.appliesToNpcShips());
    }

    @Test
    void minCrewPerFighterBayScalesWithTheShipSOwnBayCount() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getNumFighterBays().setBaseValue(3f);

        LogisticsSkillEffect.MIN_CREW_PER_FIGHTER_BAY.apply(stats, "mod_id", 20f);

        assertEquals(60f, stats.getMinCrewMod().getFlatBonus("mod_id").getValue());
    }

    @Test
    void recoveredHullAndCombatReadinessSpanTwentyPointsAboveTheMagnitude() {
        MutableShipStatsAPI stats = TestStats.create();

        DefenseSkillEffect.RECOVERED_HULL_AND_CR_FLAT.apply(stats, "mod_id", 40f);

        assertEquals(0.4f, stats.getDynamic().getMod("ship_recovery_hull_min").getFlatBonus("mod_id").getValue(), 0.0001f);
        assertEquals(0.6f, stats.getDynamic().getMod("ship_recovery_hull_max").getFlatBonus("mod_id").getValue(), 0.0001f);
        assertEquals(0.4f, stats.getDynamic().getMod("ship_recovery_cr_min").getFlatBonus("mod_id").getValue(), 0.0001f);
        assertEquals(0.6f, stats.getDynamic().getMod("ship_recovery_cr_max").getFlatBonus("mod_id").getValue(), 0.0001f);
        assertFalse(DefenseSkillEffect.RECOVERED_HULL_AND_CR_FLAT.appliesToNpcShips());
    }

    @Test
    void recoveredPilotsAddToTheFleetWidePilotRecoveryMod() {
        MutableShipStatsAPI stats = TestStats.create();

        FighterSkillEffect.FIGHTER_PILOTS_RECOVERED_FLAT.apply(stats, "mod_id", 40f);

        assertEquals(40f, stats.getDynamic().getMod("fighter_pilots_recovered_mod").getFlatBonus("mod_id").getValue());
        assertFalse(FighterSkillEffect.FIGHTER_PILOTS_RECOVERED_FLAT.appliesToNpcShips());
    }

    @Test
    void safetyOverridesCrewLossAndSalaryUseTheVanillaStats() {
        MutableShipStatsAPI stats = TestStats.create();

        LogisticsSkillEffect.PEAK_TIME_CREW_LOSS_FLAT.apply(stats, "mod_id", 40f);
        LogisticsSkillEffect.CREW_SALARY_MULT.apply(stats, "mod_id", 100f);

        assertEquals(0.4f, stats.getDynamic().getMod("so_crew_loss_mod").getFlatBonus("mod_id").getValue(), 0.0001f);
        assertEquals(2f, stats.getDynamic().getStat("ship_crew_salary_mult").getMultStatMod("mod_id").getValue());
    }

    @Test
    void fighterReplacementDecayMultModifiesTheDecreaseMultStat() {
        MutableShipStatsAPI stats = TestStats.create();

        FighterSkillEffect.FIGHTER_REPLACEMENT_DECAY_PERCENT.apply(stats, "mod_id", -15f);

        assertEquals(-15f, stats.getDynamic().getStat("replacement_rate_decrease_mult").getPercentStatMod("mod_id").getValue());
    }

    @Test
    void fighterReplacementRecoveryMultModifiesTheIncreaseMultStat() {
        MutableShipStatsAPI stats = TestStats.create();

        FighterSkillEffect.FIGHTER_REPLACEMENT_RECOVERY_PERCENT.apply(stats, "mod_id", 25f);

        assertEquals(25f, stats.getDynamic().getStat("replacement_rate_increase_mult").getPercentStatMod("mod_id").getValue());
    }

    @Test
    void fighterPdDamageBonusDoesNotTouchTheCarrierStatsDirectly() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);

        FighterSkillEffect.FIGHTER_PD_DAMAGE_BONUS_PERCENT.apply(stats, "mod_id", 50f);

        verifyNoInteractions(stats);
    }

    @Test
    void fighterPdDamageBonusModifiesTheFighterSOwnDamageToFightersAndMissiles() {
        ShipAPI fighter = TestShip.fighter().build();

        FighterSkillEffect.FIGHTER_PD_DAMAGE_BONUS_PERCENT.applyToFighterSpawnedByShip(fighter, mock(ShipAPI.class), "mod_id", 50f);

        assertEquals(50f, fighter.getMutableStats().getDamageToFighters().getPercentStatMod("mod_id").getValue());
        assertEquals(50f, fighter.getMutableStats().getDamageToMissiles().getPercentStatMod("mod_id").getValue());
    }

    @Test
    void beamDamageHardFluxPercentModifiesTheDynamicStat() {
        MutableShipStatsAPI stats = TestStats.create();

        OnHitSkillEffect.BEAM_WEAPON_HARD_FLUX_PERCENT.apply(stats, "mod_id", 50f);

        assertEquals(50f, stats.getDynamic().getMod("exiledSector_beamDamageHardFluxPercent").getFlatBonus("mod_id").getValue());
    }

    @Test
    void beamDamageHardFluxPercentAddsAListenerOnce() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getListeners(any())).thenReturn(List.of());

        OnHitSkillEffect.BEAM_WEAPON_HARD_FLUX_PERCENT.applyAfterShipCreation(ship, "mod_id", 50f);

        verify(ship).addListener(any(DamageDealtModifier.class));
    }

    @Test
    void beamDamageHardFluxPercentDoesNotDuplicateTheListener() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getListeners(any())).thenReturn(List.of(new Object()));

        OnHitSkillEffect.BEAM_WEAPON_HARD_FLUX_PERCENT.applyAfterShipCreation(ship, "mod_id", 50f);

        verify(ship, never()).addListener(any());
    }

    @Test
    void phaseAnchorEmergencyDiveModifiesTheDynamicCrPenaltyStat() {
        MutableShipStatsAPI stats = TestStats.create();

        PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.apply(stats, "mod_id", 100f);

        assertEquals(100f, stats.getDynamic().getMod("exiledSector_phaseAnchorCrPenaltyPercent").getFlatBonus("mod_id").getValue());
    }

    @Test
    void phaseAnchorEmergencyDiveAddsAListenerOnce() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getListeners(any())).thenReturn(List.of());

        PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.applyAfterShipCreation(ship, "mod_id", 100f);

        verify(ship).addListener(any(HullDamageAboutToBeTakenListener.class));
    }

    @Test
    void phaseAnchorEmergencyDiveDoesNotDuplicateTheListener() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getListeners(any())).thenReturn(List.of(new Object()));

        PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.applyAfterShipCreation(ship, "mod_id", 100f);

        verify(ship, never()).addListener(any());
    }

    private static ShipAPI phaseShip() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getPhaseCloak()).thenReturn(mock(ShipSystemAPI.class));
        return ship;
    }

    private List<Object> attachPhaseAnchorDive(ShipAPI ship, float magnitude) {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getDynamic().getMod("exiledSector_phaseAnchorCrPenaltyPercent").modifyFlat("mod_id", magnitude);
        when(ship.getMutableStats()).thenReturn(stats);
        when(ship.getListeners(any())).thenReturn(List.of());
        PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.applyAfterShipCreation(ship, "mod_id", magnitude);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(ship, times(2)).addListener(captor.capture());
        return captor.getAllValues();
    }

    private static <T> T listenerOfType(List<Object> listeners, Class<T> type) {
        return listeners.stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private HullDamageAboutToBeTakenListener captureLethalHitListener(ShipAPI ship, float magnitude) {
        return listenerOfType(attachPhaseAnchorDive(ship, magnitude), HullDamageAboutToBeTakenListener.class);
    }

    @Test
    void phaseAnchorDiveIgnoresNonLethalDamage() {
        ShipAPI ship = phaseShip();
        when(ship.getHitpoints()).thenReturn(100f);
        HullDamageAboutToBeTakenListener listener = captureLethalHitListener(ship, 100f);

        boolean saved = listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 50f);

        assertFalse(saved);
        verify(ship, never()).setHitpoints(anyFloat());
    }

    @Test
    void phaseAnchorDiveSavesTheShipOnLethalDamageAndAppliesTheCrPenalty() {
        ShipAPI ship = phaseShip();
        when(ship.getHitpoints()).thenReturn(100f);
        when(ship.getCurrentCR()).thenReturn(20f);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        RepairTrackerAPI repairTracker = mock(RepairTrackerAPI.class);
        when(member.getDeployCost()).thenReturn(10f);
        when(member.getRepairTracker()).thenReturn(repairTracker);
        when(ship.getFleetMember()).thenReturn(member);
        HullDamageAboutToBeTakenListener listener = captureLethalHitListener(ship, 100f);

        Map<String, Object> customData = game.engine().getCustomData();

        boolean saved = listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 150f);

        assertTrue(saved);
        verify(ship).setHitpoints(1f);
        verify(repairTracker).applyCREvent(-10f, "Emergency phase dive");
        assertEquals(Boolean.TRUE, customData.get("phaseAnchor_canDive"));
    }

    @Test
    void phaseAnchorDiveTreatsAMissingFleetMemberAsZeroDeployCost() {
        ShipAPI ship = phaseShip();
        when(ship.getHitpoints()).thenReturn(100f);
        when(ship.getCurrentCR()).thenReturn(0f);
        when(ship.getFleetMember()).thenReturn(null);
        HullDamageAboutToBeTakenListener listener = captureLethalHitListener(ship, 100f);
        game.combat();

        boolean saved = listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 150f);

        assertTrue(saved);
        verify(ship).setHitpoints(1f);
    }

    @Test
    void phaseAnchorDiveIsBlockedWhenAnotherShipAlreadyDoveThisBattle() {
        ShipAPI ship = phaseShip();
        when(ship.getHitpoints()).thenReturn(100f);
        HullDamageAboutToBeTakenListener listener = captureLethalHitListener(ship, 100f);

        Map<String, Object> customData = game.engine().getCustomData();
        customData.put("phaseAnchor_canDive", Boolean.TRUE);

        boolean saved = listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 150f);

        assertFalse(saved);
        verify(ship, never()).setHitpoints(anyFloat());
    }

    @Test
    void phaseAnchorDiveIsBlockedByInsufficientCombatReadiness() {
        ShipAPI ship = phaseShip();
        when(ship.getHitpoints()).thenReturn(100f);
        when(ship.getCurrentCR()).thenReturn(5f);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getDeployCost()).thenReturn(10f);
        when(ship.getFleetMember()).thenReturn(member);
        HullDamageAboutToBeTakenListener listener = captureLethalHitListener(ship, 100f);
        game.combat();

        boolean saved = listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 150f);

        assertFalse(saved);
        verify(ship, never()).setHitpoints(anyFloat());
    }

    @Test
    void phaseAnchorDiveNeverSavesAShipWithoutAPhaseCloak() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getHitpoints()).thenReturn(100f);
        HullDamageAboutToBeTakenListener listener = captureLethalHitListener(ship, 0f);

        assertFalse(listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 150f));
        assertFalse(listener.notifyAboutToTakeHullDamage(new Object(), ship, mock(Vector2f.class), 150f));
        verify(ship, never()).setHitpoints(anyFloat());
    }

    @Test
    void phaseAnchorEmergencyDiveCanOnlyBeAllocatedOnPhaseHulls() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType phaseCloak = com.fs.starfarer.api.combat.ShieldAPI.ShieldType.PHASE;
        ShipFacts phase = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, phaseCloak).phaseHull(true).baseArmor(500f).build();

        assertNull(PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.blockAllocationReason(phase, phaseCloak));
        assertNotNull(PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.blockAllocationReason(ANY_SHIP,
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.FRONT));
    }

    @Test
    void phaseAnchorDiveAdvanceDoesNothingWhenNotDiving() {
        ShipAPI ship = mock(ShipAPI.class);
        AdvanceableListener listener = listenerOfType(attachPhaseAnchorDive(ship, 100f), AdvanceableListener.class);

        listener.advance(0.1f);

        verify(ship, never()).setRetreating(true, false);
    }

    @Test
    void phaseAnchorDiveMakesTheShipHullInvulnerableAndRetreatingThenRemovesItFromTheBattlefield() {
        ShipAPI ship = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(ship.getHitpoints()).thenReturn(100f);
        when(ship.getHullSize()).thenReturn(ShipAPI.HullSize.CRUISER);
        Vector2f location = new Vector2f(10f, 10f);
        when(ship.getLocation()).thenReturn(location);
        when(ship.getFluxTracker().showFloaty()).thenReturn(true);
        ShipSystemAPI phaseCloak = mock(ShipSystemAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(phaseCloak.getSpecAPI().getEffectColor2()).thenReturn(java.awt.Color.CYAN);
        when(phaseCloak.getChargeUpDur()).thenReturn(1f);
        when(ship.getPhaseCloak()).thenReturn(phaseCloak);
        List<Object> listeners = attachPhaseAnchorDive(ship, 0f);
        MutableStat hullDamageTaken = mock(MutableStat.class);
        when(ship.getMutableStats().getTimeMult()).thenReturn(new MutableStat(1f));
        when(ship.getMutableStats().getHullDamageTakenMult()).thenReturn(hullDamageTaken);

        CombatEngineAPI engine = game.engine();
        SoundPlayerAPI sound = mock(SoundPlayerAPI.class);
        game.settings();
        game.global().when(Global::getSoundPlayer).thenReturn(sound);
        listenerOfType(listeners, HullDamageAboutToBeTakenListener.class).notifyAboutToTakeHullDamage(new Object(), ship, location, 150f);
        AdvanceableListener dive = listenerOfType(listeners, AdvanceableListener.class);

        dive.advance(0.5f);
        verify(hullDamageTaken).modifyMult("mod_id", 0f);
        verify(ship).setRetreating(true, false);
        verify(ship).blockCommandForOneFrame(ShipCommand.USE_SYSTEM);
        verify(phaseCloak).forceState(ShipSystemAPI.SystemState.IN, 0.5f);
        verify(engine).addFloatingTextAlways(eq(location), eq("Emergency dive!"), anyFloat(), any(), eq(ship),
                anyFloat(), anyFloat(), anyFloat(), anyFloat(), anyFloat(), anyFloat());
        assertEquals(new Vector2f(10f, 10f), location);

        dive.advance(0.6f);
        assertEquals(new Vector2f(10f, 10f), location);
        dive.advance(0.5f);

        verify(sound).playSound(eq("phase_anchor_vanish"), eq(1f), eq(1f), eq(location), any());
        verify(engine).addFloatingTextAlways(any(), anyString(), anyFloat(), any(), any(),
                anyFloat(), anyFloat(), anyFloat(), anyFloat(), anyFloat(), anyFloat());
        assertEquals(new Vector2f(0f, -1000000f), location);
    }

    @Test
    void lionsGazeTargetsFlatModifiesTheDynamicStat() {
        MutableShipStatsAPI stats = TestStats.create();

        OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.apply(stats, "mod_id", 1f);

        assertEquals(1f, stats.getDynamic().getMod("exiledSector_beamSplitTargets").getFlatBonus("mod_id").getValue());
    }

    @Test
    void lionsGazeTargetsFlatDescribesTheSplitCount() {
        assertEquals("Beam weapon hits split their damage evenly across the target and up to 1 additional nearby enemy ship. Strikecraft are never chosen. "
                        + "The target acquisition range is half the beam weapon's range.",
                OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.description(1f).plain());
        assertEquals("Beam weapon hits split their damage evenly across the target and up to 3 additional nearby enemy ships. Strikecraft are never chosen. "
                        + "The target acquisition range is half the beam weapon's range.",
                OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.description(3f).plain());
    }

    @Test
    void lionsGazeTargetsFlatAddsAListenerOnce() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getListeners(any())).thenReturn(List.of());

        OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.applyAfterShipCreation(ship, "mod_id", 1f);

        verify(ship).addListener(any(DamageDealtModifier.class));
    }

    @Test
    void lionsGazeTargetsFlatDoesNotDuplicateTheListener() {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getListeners(any())).thenReturn(List.of(new Object()));

        OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.applyAfterShipCreation(ship, "mod_id", 1f);

        verify(ship, never()).addListener(any());
    }

    private DamageDealtModifier captureLionsGazeListener(ShipAPI ship) {
        when(ship.getListeners(any())).thenReturn(List.of());
        OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.applyAfterShipCreation(ship, "mod_id", 1f);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(ship).addListener(captor.capture());
        return (DamageDealtModifier) captor.getValue();
    }

    private ShipAPI mockLionsGazeEnemy(int owner, Vector2f location) {
        ShipAPI enemy = mock(ShipAPI.class);
        when(enemy.getOwner()).thenReturn(owner);
        when(enemy.isAlive()).thenReturn(true);
        when(enemy.isHulk()).thenReturn(false);
        when(enemy.getLocation()).thenReturn(location);
        when(enemy.getFluxTracker()).thenReturn(mock(FluxTrackerAPI.class));
        return enemy;
    }

    @Test
    void lionsGazeListenerIgnoresNonBeamDamageSources() {
        ShipAPI ship = mock(ShipAPI.class);
        DamageDealtModifier listener = captureLionsGazeListener(ship);

        ShipAPI target = mock(ShipAPI.class);
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);

        listener.modifyDamageDealt(new Object(), target, damage, new Vector2f(0f, 0f), false);

        verify(damage.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    @Test
    void lionsGazeListenerIgnoresNonShipTargets() {
        ShipAPI ship = mock(ShipAPI.class);
        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        CombatEntityAPI target = mock(CombatEntityAPI.class);
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);

        listener.modifyDamageDealt(beam, target, damage, new Vector2f(0f, 0f), false);

        verify(damage.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    @Test
    void lionsGazeListenerDoesNothingWhenNoSplitTargetsGranted() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 0f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);

        listener.modifyDamageDealt(beam, target, damage, new Vector2f(0f, 0f), false);

        verify(damage.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    private WeaponAPI mockLionsGazeWeapon(BeamAPI beam, float range) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getRange()).thenReturn(range);
        when(weapon.getDamageType()).thenReturn(DamageType.ENERGY);
        when(beam.getWeapon()).thenReturn(weapon);
        mockLionsGazeDerivedStats(weapon, 100f, 0f);
        return weapon;
    }

    private void mockLionsGazeDerivedStats(WeaponAPI weapon, float dps, float empPerSecond) {
        WeaponAPI.DerivedWeaponStatsAPI derivedStats = mock(WeaponAPI.DerivedWeaponStatsAPI.class);
        when(derivedStats.getDps()).thenReturn(dps);
        when(derivedStats.getEmpPerSecond()).thenReturn(empPerSecond);
        when(weapon.getDerivedStats()).thenReturn(derivedStats);
    }

    @Test
    void lionsGazeListenerSplitsDamageAcrossNearbyEnemies() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 2f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        mockLionsGazeWeapon(beam, 2000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        ShipAPI enemy1 = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        ShipAPI enemy2 = mockLionsGazeEnemy(1, new Vector2f(0f, 100f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemy1, enemy2));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);

            verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 3);
            verify(engine).applyDamage(eq(beam), eq(enemy1), any(Vector2f.class), eq(30f), eq(DamageType.ENERGY),
                    eq(0f), eq(false), eq(true), eq(ship), eq(false));
            verify(engine).applyDamage(eq(beam), eq(enemy2), any(Vector2f.class), eq(30f), eq(DamageType.ENERGY),
                    eq(0f), eq(false), eq(true), eq(ship), eq(false));
        }
    }

    @Test
    void lionsGazeListenerKeepsHardFluxOnSplitHitsFromBeamsThatForceIt() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 1f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        mockLionsGazeWeapon(beam, 2000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);
        ShipAPI enemy = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);
        when(damage.isForceHardFlux()).thenReturn(true);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemy));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            listener.modifyDamageDealt(beam, primaryTarget, damage, new Vector2f(0f, 0f), false);

            verify(engine).applyDamage(eq(beam), eq(enemy), any(Vector2f.class), eq(45f), eq(DamageType.ENERGY),
                    eq(0f), eq(false), eq(false), eq(ship), eq(false));
        }
    }

    @Test
    void lionsGazeAppliesOnlyThisTicksShareOfPerSecondBeamDamageToSplitTargets() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 2f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        mockLionsGazeWeapon(beam, 2000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);
        ShipAPI enemy1 = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        ShipAPI enemy2 = mockLionsGazeEnemy(1, new Vector2f(0f, 100f));
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.isDps()).thenReturn(true);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getDpsDuration()).thenReturn(0.1f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        String returnedModifierId;
        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemy1, enemy2));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            returnedModifierId = listener.modifyDamageDealt(beam, primaryTarget, damage, new Vector2f(0f, 0f), false);

            verify(engine).applyDamage(eq(beam), eq(enemy1), any(Vector2f.class), org.mockito.AdditionalMatchers.eq(3f, 0.0001f), eq(DamageType.ENERGY),
                    anyFloat(), eq(false), eq(true), eq(ship), eq(false));
        }
        verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 3);
        assertEquals("exiledSector_beamSplitShare", returnedModifierId);
    }

    @Test
    void lionsGazeListenerFiresARealBeamFromADroneAtEachSplitTargetAndRemovesItWhenTheSplitEnds() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 1f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        WeaponAPI weapon = mockLionsGazeWeapon(beam, 2000f);
        BeamWeaponSpecAPI spec = mock(BeamWeaponSpecAPI.class);
        when(weapon.getSpec()).thenReturn(spec);
        when(weapon.getSize()).thenReturn(WeaponAPI.WeaponSize.MEDIUM);
        when(spec.getWeaponId()).thenReturn("tachyonlance");

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);
        when(primaryTarget.getShieldCenterEvenIfNoShield()).thenReturn(new Vector2f(0f, 0f));
        ShipAPI enemy = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);

        SettingsAPI settings = game.settings();
        com.fs.starfarer.api.combat.ShipHullSpecAPI hull = mock(com.fs.starfarer.api.combat.ShipHullSpecAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(settings.getHullSpec("exiledSector_split_beam_drone")).thenReturn(hull);
        when(settings.createEmptyVariant("exiledSector_split_beam_drone", hull)).thenReturn(variant);
        com.fs.starfarer.api.FactoryAPI factory = mock(com.fs.starfarer.api.FactoryAPI.class);
        com.fs.starfarer.api.characters.PersonAPI officerCopy = mock(com.fs.starfarer.api.characters.PersonAPI.class);
        when(factory.createPerson()).thenReturn(officerCopy);
        ShipAPI drone = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        when(drone.getAllWeapons()).thenReturn(List.of(droneWeapon));
        when(drone.getLocation()).thenReturn(new Vector2f());
        CombatEngineAPI engine = game.engine();
        game.combat().shipGridOver(List.of(ship, primaryTarget, enemy));
        when(engine.createFXDrone(variant)).thenReturn(drone);
        game.global().when(Global::getFactory).thenReturn(factory);

        String returnedModifierId = listener.modifyDamageDealt(beam, primaryTarget, damage, new Vector2f(0f, 0f), true);
        ArgumentCaptor<Object> droneListeners = ArgumentCaptor.forClass(Object.class);
        verify(drone, Mockito.atLeastOnce()).addListener(droneListeners.capture());
        AdvanceableListener split = droneListeners.getAllValues().stream().filter(AdvanceableListener.class::isInstance)
                .map(AdvanceableListener.class::cast).findFirst().orElseThrow();
        split.advance(0.016f);

        verify(variant).addWeapon("WS MEDIUM", "tachyonlance");
        verify(engine).addEntity(drone);
        verify(drone).setCaptain(officerCopy);
        verify(droneWeapon).setForceFireOneFrame(true);
        verify(engine, never()).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());

        split.advance(1f);
        verify(engine).removeEntity(drone);
        verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 2);
        assertEquals("exiledSector_beamSplitShare", returnedModifierId);
    }

    @Test
    void lionsGazeListenerDoesNotReSplitItsOwnSyntheticHits() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 2f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        mockLionsGazeWeapon(beam, 2000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        ShipAPI enemy1 = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        ShipAPI enemy2 = mockLionsGazeEnemy(1, new Vector2f(0f, 100f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemy1, enemy2));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());
            // Simulate the real engine re-invoking every DamageDealtModifier (including this
            // very listener) when our own applyDamage(beam, ...) calls go through.
            Mockito.doAnswer(invocation -> {
                DamageAPI splitDamage = mock(DamageAPI.class);
                when(splitDamage.getDamage()).thenReturn(invocation.getArgument(3));
                when(splitDamage.getType()).thenReturn(invocation.getArgument(4));
                listener.modifyDamageDealt(invocation.getArgument(0), invocation.getArgument(1), splitDamage,
                        invocation.getArgument(2), false);
                return null;
            }).when(engine).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);

            verify(engine, times(2)).applyDamage(eq(beam), any(), any(), anyFloat(), any(),
                    anyFloat(), anyBoolean(), anyBoolean(), eq(ship), anyBoolean());
        }
    }

    @Test
    void lionsGazeListenerOnlySplitsAcrossEnemiesActuallyInRange() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 2f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        mockLionsGazeWeapon(beam, 2000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        ShipAPI enemyInRange = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        ShipAPI enemyOutOfRange = mockLionsGazeEnemy(1, new Vector2f(5000f, 0f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemyInRange, enemyOutOfRange));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);

            verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 2);
            verify(engine).applyDamage(eq(beam), eq(enemyInRange), any(Vector2f.class), eq(45f), eq(DamageType.ENERGY),
                    eq(0f), eq(false), eq(true), eq(ship), eq(false));
            verify(engine, never()).applyDamage(eq(beam), eq(enemyOutOfRange), any(Vector2f.class), anyFloat(), any(),
                    anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        }
    }

    @Test
    void lionsGazeRadiusIsHalfTheBeamsModifiedRange() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 1f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        // Range 1000 -> split radius 500: an enemy at 600 should be excluded, but included once range doubles.
        mockLionsGazeWeapon(beam, 1000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        ShipAPI enemyJustOutOfHalfRange = mockLionsGazeEnemy(1, new Vector2f(600f, 0f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemyJustOutOfHalfRange));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);
            verify(damage.getModifier(), never()).modifyMult(anyString(), anyFloat());

            when(beam.getWeapon().getRange()).thenReturn(1400f);
            when(engine.getTotalElapsedTime(false)).thenReturn(1f);
            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);
            verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 2);
        }
    }

    @Test
    void lionsGazeListenerSplitsEmpProportionallyAcrossTargets() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 1f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        WeaponAPI weapon = mockLionsGazeWeapon(beam, 2000f);
        // dps=100, emp/sec=20 -> a hit dealing 40 damage should carry 8 emp (40 * 20/100).
        mockLionsGazeDerivedStats(weapon, 100f, 20f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        ShipAPI enemy = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(80f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemy));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);

            verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 2);
            verify(engine).applyDamage(eq(beam), eq(enemy), any(Vector2f.class), eq(40f), eq(DamageType.ENERGY),
                    eq(8f), eq(false), eq(true), eq(ship), eq(false));
        }
    }

    @Test
    void lionsGazeSplitsDealTheBeamsOwnDamageTypeEvenWhenTheMainHitWasAdapted() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 1f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        WeaponAPI weapon = mockLionsGazeWeapon(beam, 2000f);
        mockLionsGazeDerivedStats(weapon, 100f, 20f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        ShipAPI enemy = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(80f);
        when(damage.getType()).thenReturn(DamageType.KINETIC);

        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, enemy));
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);

            verify(damage.getModifier()).modifyMult("exiledSector_beamSplitShare", 1f / 2);
            verify(engine).applyDamage(eq(beam), eq(enemy), any(Vector2f.class), eq(40f), eq(DamageType.ENERGY),
                    eq(8f), eq(false), eq(true), eq(ship), eq(false));
        }
    }

    @Test
    void findNearbyEnemiesExcludesNeutralOwnedShipsEvenThoughTheirOwnerDiffers() {
        ShipAPI ship = TestShip.withDynamic("exiledSector_beamSplitTargets", 1f);

        DamageDealtModifier listener = captureLionsGazeListener(ship);

        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(java.awt.Color.WHITE);
        when(beam.getFringeColor()).thenReturn(java.awt.Color.RED);
        mockLionsGazeWeapon(beam, 2000f);

        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);

        Vector2f point = new Vector2f(0f, 0f);
        // Owner 100 (Misc.OWNER_NEUTRAL) differs from source's owner but is not hostile:
        // a bystander in a 3+ side battle should never be dragged into a split.
        ShipAPI neutralBystander = mockLionsGazeEnemy(100, new Vector2f(100f, 0f));

        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);
        when(damage.getType()).thenReturn(DamageType.ENERGY);

        try (MockedStatic<MagicFakeBeam> ignoredFakeBeam = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            game.combat().shipGridOver(List.of(ship, primaryTarget, neutralBystander));

            listener.modifyDamageDealt(beam, primaryTarget, damage, point, false);

            verify(damage.getModifier(), never()).modifyMult(anyString(), anyFloat());
            verify(engine, never()).applyDamage(eq(beam), eq(neutralBystander), any(Vector2f.class), anyFloat(),
                    any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        }
    }

    @Test
    void shieldConversionsAndMakeshiftShieldsAreRefusedOnPhaseHulls() {
        com.fs.starfarer.api.combat.ShieldAPI.ShieldType phaseCloak = com.fs.starfarer.api.combat.ShieldAPI.ShieldType.PHASE;
        ShipFacts phase = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, phaseCloak).phaseHull(true).baseArmor(500f).build();

        for (SkillEffect effect : List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT,
                ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI)) {
            assertNotNull(effect.blockAllocationReason(phase, phaseCloak), effect.name());
        }
        assertNull(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE.blockAllocationReason(ANY_SHIP,
                com.fs.starfarer.api.combat.ShieldAPI.ShieldType.NONE));
        assertEquals(phaseCloak, ShieldSkillEffect.resolveDisplayShieldType(phaseCloak,
                List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI)));
    }

    @Test
    void makeshiftFrontShieldIsNeverBuiltOnAPhaseHull() {
        ShipAPI ship = mock(ShipAPI.class);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getShieldType()).thenReturn(com.fs.starfarer.api.combat.ShieldAPI.ShieldType.PHASE);
        when(ship.getHullSpec()).thenReturn(hullSpec);

        ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE.applyAfterShipCreation(ship, "mod_id", 1f);

        verify(ship, never()).setShield(any(), anyFloat(), anyFloat(), anyFloat());
    }

    @Test
    void maneuverabilityRaisesEveryMovementStatAndDoublesTurnAccelerationLikeVanilla() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat acceleration = stats.getAcceleration();
        MutableStat deceleration = stats.getDeceleration();
        MutableStat turnAcceleration = stats.getTurnAcceleration();
        MutableStat maxTurnRate = stats.getMaxTurnRate();

        MovementSkillEffect.MANEUVERABILITY_PERCENT.apply(stats, "mod_id", 20f);

        assertEquals(20f, acceleration.getPercentMod(), 1e-4f);
        assertEquals(20f, deceleration.getPercentMod(), 1e-4f);
        assertEquals(40f, turnAcceleration.getPercentMod(), 1e-4f);
        assertEquals(20f, maxTurnRate.getPercentMod(), 1e-4f);
        assertTrue(MovementSkillEffect.MANEUVERABILITY_PERCENT.supportsTemporaryGating());
    }

    @Test
    void commandPointRecoveryIsDescribedAsAPercentage() {
        assertEquals("250% increased command point recovery rate while this ship is the flagship.",
                BattleSkillEffect.COMMAND_POINT_RECOVERY_WHILE_FLAGSHIP.description(250f).plain());
    }
}
