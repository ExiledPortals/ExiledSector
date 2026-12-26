package exiledsector.skills.skilleffect;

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
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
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
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;
import org.magiclib.util.MagicFakeBeam;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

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

@RecordedKitMocks
class SkillEffectTest {

    private static final String SPLIT_TARGETS_KEY = "exiledSector_beamSplitTargets";
    private static final String SPLIT_SHARE_ID = "exiledSector_beamSplitShare";

    @RegisterExtension
    final TestGame game = new TestGame();

    private static void assertUnmodified(MutableStat stat) {
        assertTrue(stat.getFlatMods().isEmpty() && stat.getPercentMods().isEmpty() && stat.getMultMods().isEmpty());
    }

    private enum ModKind { FLAT, PERCENT, MULT }

    private record StatWrite(Function<MutableShipStatsAPI, Object> stat, ModKind kind, float expected) {

        float actual(MutableShipStatsAPI stats) {
            Object target = stat.apply(stats);
            MutableStat.StatMod mod;
            if (target instanceof StatBonus bonus) {
                mod = switch (kind) {
                    case FLAT -> bonus.getFlatBonus("mod_id");
                    case PERCENT -> bonus.getPercentBonus("mod_id");
                    case MULT -> bonus.getMultBonus("mod_id");
                };
            } else {
                MutableStat mutableStat = (MutableStat) target;
                mod = switch (kind) {
                    case FLAT -> mutableStat.getFlatStatMod("mod_id");
                    case PERCENT -> mutableStat.getPercentStatMod("mod_id");
                    case MULT -> mutableStat.getMultStatMod("mod_id");
                };
            }
            return mod.getValue();
        }
    }

    private static StatWrite flat(Function<MutableShipStatsAPI, Object> stat, float expected) {
        return new StatWrite(stat, ModKind.FLAT, expected);
    }

    private static StatWrite percent(Function<MutableShipStatsAPI, Object> stat, float expected) {
        return new StatWrite(stat, ModKind.PERCENT, expected);
    }

    private static StatWrite mult(Function<MutableShipStatsAPI, Object> stat, float expected) {
        return new StatWrite(stat, ModKind.MULT, expected);
    }

    private static Arguments writes(String effectName, float magnitude, StatWrite... statWrites) {
        return Arguments.of(effectName, magnitude, List.of(statWrites));
    }

    static Stream<Arguments> statWrites() {
        return Stream.of(
                writes("HULL_PERCENT", 10f, percent(MutableShipStatsAPI::getHullBonus, 10f)),
                writes("HULL_FLAT", 250f, flat(MutableShipStatsAPI::getHullBonus, 250f)),
                writes("HULL_MULT", 2f, mult(MutableShipStatsAPI::getHullBonus, 1.02f)),
                writes("ARMOR_PERCENT", 10f, percent(MutableShipStatsAPI::getArmorBonus, 10f)),
                writes("FLUX_CAPACITY_PERCENT", 1f, percent(MutableShipStatsAPI::getFluxCapacity, 1f)),
                writes("FLUX_DISSIPATION_PERCENT", 10f, percent(MutableShipStatsAPI::getFluxDissipation, 10f)),
                writes("BALLISTIC_WEAPON_DAMAGE_PERCENT", 5f, percent(MutableShipStatsAPI::getBallisticWeaponDamageMult, 5f)),
                writes("MISSILE_WEAPON_DAMAGE_PERCENT", 5f, percent(MutableShipStatsAPI::getMissileWeaponDamageMult, 5f)),
                writes("FUEL_CAPACITY_PERCENT", 20f, percent(MutableShipStatsAPI::getFuelMod, 20f)),
                writes("CARGO_CAPACITY_PERCENT", 20f, percent(MutableShipStatsAPI::getCargoMod, 20f)),
                writes("CREW_CAPACITY_PERCENT", 20f, percent(MutableShipStatsAPI::getMaxCrewMod, 20f)),
                writes("FUEL_CAPACITY_MULT", 1f, mult(MutableShipStatsAPI::getFuelMod, 1.01f)),
                writes("CARGO_CAPACITY_MULT", 1f, mult(MutableShipStatsAPI::getCargoMod, 1.01f)),
                writes("CREW_CAPACITY_MULT", 1f, mult(MutableShipStatsAPI::getMaxCrewMod, 1.01f)),
                writes("MISSILE_WEAPON_FLIGHT_MANEUVERABILITY_PERCENT", -30f,
                        percent(MutableShipStatsAPI::getMissileAccelerationBonus, -30f),
                        percent(MutableShipStatsAPI::getMissileMaxTurnRateBonus, -30f),
                        percent(MutableShipStatsAPI::getMissileTurnAccelerationBonus, -30f)),
                writes("SENSOR_PROFILE_PERCENT", -10f, percent(MutableShipStatsAPI::getSensorProfile, -10f)),
                writes("TIMEFLOW_PERCENT", 10f, percent(MutableShipStatsAPI::getTimeMult, 10f)),
                writes("SENSOR_STRENGTH_PERCENT", 20f, percent(MutableShipStatsAPI::getSensorStrength, 20f)),
                writes("COMBAT_VISION", 1000f, flat(MutableShipStatsAPI::getSightRadiusMod, 1000f)),
                writes("CORONA_RESISTANCE_MULT", -25f, mult(stats -> stats.getDynamic().getStat(Stats.CORONA_EFFECT_MULT), 0.75f)),
                writes("BALLISTIC_WEAPON_RANGE_PERCENT", 15f, percent(MutableShipStatsAPI::getBallisticWeaponRangeBonus, 15f)),
                writes("ENERGY_WEAPON_RANGE_PERCENT", 15f, percent(MutableShipStatsAPI::getEnergyWeaponRangeBonus, 15f)),
                writes("BEAM_WEAPON_RANGE_PERCENT", 15f, percent(MutableShipStatsAPI::getBeamWeaponRangeBonus, 15f)),
                writes("BALLISTIC_WEAPON_AMMO_PERCENT", 20f, percent(MutableShipStatsAPI::getBallisticAmmoBonus, 20f)),
                writes("ENERGY_WEAPON_AMMO_PERCENT", 20f, percent(MutableShipStatsAPI::getEnergyAmmoBonus, 20f)),
                writes("MISSILE_WEAPON_AMMO_PERCENT", 25f, percent(MutableShipStatsAPI::getMissileAmmoBonus, 25f)),
                writes("WEAPON_TURN_RATE_PERCENT", 20f,
                        percent(MutableShipStatsAPI::getWeaponTurnRateBonus, 20f),
                        percent(MutableShipStatsAPI::getBeamWeaponTurnRateBonus, 20f)),
                writes("SHIELD_ARC_PERCENT", 20f, percent(MutableShipStatsAPI::getShieldArcBonus, 20f)),
                writes("SHIELD_UPKEEP_PERCENT", -15f, percent(MutableShipStatsAPI::getShieldUpkeepMult, -15f)),
                writes("SHIELD_ABSORPTION_PERCENT", -10f, percent(MutableShipStatsAPI::getShieldAbsorptionMult, -10f)),
                writes("SHIELD_TURN_RATE_PERCENT", 15f, percent(MutableShipStatsAPI::getShieldTurnRateMult, 15f)),
                writes("SHIELD_RAISE_RATE_PERCENT", 15f, percent(MutableShipStatsAPI::getShieldUnfoldRateMult, 15f)),
                writes("WEAPON_DURABILITY_PERCENT", 20f, percent(MutableShipStatsAPI::getWeaponHealthBonus, 20f)),
                writes("ENGINE_DURABILITY_PERCENT", 15f, percent(MutableShipStatsAPI::getEngineHealthBonus, 15f)),
                writes("TOP_SPEED_PERCENT", 15f, percent(MutableShipStatsAPI::getMaxSpeed, 15f)),
                writes("PEAK_CR_DURATION_PERCENT", 20f, percent(MutableShipStatsAPI::getPeakCRDuration, 20f)),
                writes("WEAPON_RANGE_FALLOFF_PERCENT", -15f, percent(MutableShipStatsAPI::getWeaponRangeMultPastThreshold, -15f)),
                writes("REPAIR_TIME_PERCENT", -20f,
                        percent(MutableShipStatsAPI::getCombatWeaponRepairTimeMult, -20f),
                        percent(MutableShipStatsAPI::getCombatEngineRepairTimeMult, -20f)),
                writes("MISSILE_WEAPON_GUIDANCE_FLAT", 1f, flat(MutableShipStatsAPI::getMissileGuidance, 1f)),
                writes("CR_RECOVERY_RATE_PERCENT", 15f, percent(MutableShipStatsAPI::getBaseCRRecoveryRatePercentPerDay, 15f)),
                writes("MAX_COMBAT_READINESS_PERCENT", 5f, flat(MutableShipStatsAPI::getMaxCombatReadiness, 0.05f)),
                writes("OVERLOAD_DURATION_PERCENT", -15f, percent(MutableShipStatsAPI::getOverloadTimeMod, -15f)),
                writes("OBJECTIVE_CAPTURE_RATE_MULT", 50f, mult(stats -> stats.getDynamic().getStat(Stats.SHIP_OBJECTIVE_CAP_RATE_MULT), 1.5f)),
                writes("CREW_LOSS_PERCENT", -15f, percent(MutableShipStatsAPI::getCrewLossMult, -15f)),
                writes("ENERGY_DAMAGE_TAKEN_PERCENT", -10f,
                        percent(MutableShipStatsAPI::getEnergyDamageTakenMult, -10f),
                        percent(MutableShipStatsAPI::getEnergyShieldDamageTakenMult, -10f)),
                writes("FIGHTER_BAYS_FLAT", 1f, flat(MutableShipStatsAPI::getNumFighterBays, 1f)),
                writes("ZERO_FLUX_BOOST_FLUX_LEVEL_PERCENT", 10f, flat(MutableShipStatsAPI::getZeroFluxMinimumFluxLevel, 0.1f)),
                writes("FIGHTER_PILOTS_RECOVERED_FLAT", 40f, flat(stats -> stats.getDynamic().getMod("fighter_pilots_recovered_mod"), 40f)),
                writes("PEAK_TIME_CREW_LOSS_FLAT", 40f, flat(stats -> stats.getDynamic().getMod("so_crew_loss_mod"), 0.4f)),
                writes("CREW_SALARY_MULT", 100f, mult(stats -> stats.getDynamic().getStat("ship_crew_salary_mult"), 2f)),
                writes("FIGHTER_REPLACEMENT_DECAY_PERCENT", -15f,
                        percent(stats -> stats.getDynamic().getStat("replacement_rate_decrease_mult"), -15f)),
                writes("FIGHTER_REPLACEMENT_RECOVERY_PERCENT", 25f,
                        percent(stats -> stats.getDynamic().getStat("replacement_rate_increase_mult"), 25f)),
                writes("BEAM_WEAPON_HARD_FLUX_PERCENT", 50f,
                        flat(stats -> stats.getDynamic().getMod("exiledSector_beamDamageHardFluxPercent"), 50f)),
                writes("PHASE_ANCHOR_EMERGENCY_DIVE", 100f,
                        flat(stats -> stats.getDynamic().getMod("exiledSector_phaseAnchorCrPenaltyPercent"), 100f)),
                writes("MANEUVERABILITY_PERCENT", 20f,
                        percent(MutableShipStatsAPI::getAcceleration, 20f),
                        percent(MutableShipStatsAPI::getDeceleration, 20f),
                        percent(MutableShipStatsAPI::getTurnAcceleration, 40f),
                        percent(MutableShipStatsAPI::getMaxTurnRate, 20f)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statWrites")
    void aSimpleStatEffectWritesItsVanillaStat(String effectName, float magnitude, List<StatWrite> statWrites) {
        MutableShipStatsAPI stats = TestStats.create();

        SkillEffect.byName(effectName).apply(stats, "mod_id", magnitude);

        for (StatWrite statWrite : statWrites) {
            assertEquals(statWrite.expected(), statWrite.actual(stats), 1e-4f, effectName);
        }
    }

    @Test
    void phaseHullSensorProfileOnlyAppliesToPhaseHulls() {
        MutableShipStatsAPI phaseStats = statsForHull(true);
        MutableShipStatsAPI shieldedStats = statsForHull(false);

        LogisticsSkillEffect.PHASE_HULL_SENSOR_PROFILE_PERCENT.apply(phaseStats, "mod_id", -25f);
        LogisticsSkillEffect.PHASE_HULL_SENSOR_PROFILE_PERCENT.apply(shieldedStats, "mod_id", -25f);

        assertEquals(-25f, phaseStats.getSensorProfile().getPercentStatMod("mod_id").getValue());
        assertUnmodified(shieldedStats.getSensorProfile());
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

        assertEquals(-100f, fluxDissipation.getFlatStatMod("mod_id").getValue());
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

    static Stream<Arguments> fighterOnlyEffects() {
        List<Function<MutableShipStatsAPI, MutableStat>> weaponDamage = List.of(
                MutableShipStatsAPI::getBallisticWeaponDamageMult, MutableShipStatsAPI::getMissileWeaponDamageMult,
                MutableShipStatsAPI::getEnergyWeaponDamageMult);
        return Stream.of(
                Arguments.of(FighterSkillEffect.FIGHTER_WEAPON_DAMAGE_PERCENT, weaponDamage,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getBeamWeaponDamageMult)),
                Arguments.of(FighterSkillEffect.FIGHTER_TOP_SPEED_PERCENT,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getMaxSpeed), List.of()),
                Arguments.of(FighterSkillEffect.FIGHTER_PD_DAMAGE_BONUS_PERCENT,
                        List.<Function<MutableShipStatsAPI, MutableStat>>of(MutableShipStatsAPI::getDamageToFighters,
                                MutableShipStatsAPI::getDamageToMissiles), List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fighterOnlyEffects")
    void aFighterOnlyEffectSkipsTheCarrierAndRaisesTheFightersOwnStats(FighterSkillEffect effect,
            List<Function<MutableShipStatsAPI, MutableStat>> raised, List<Function<MutableShipStatsAPI, MutableStat>> untouched) {
        MutableShipStatsAPI carrierStats = mock(MutableShipStatsAPI.class);
        ShipAPI fighter = TestShip.fighter().build();
        MutableShipStatsAPI fighterStats = fighter.getMutableStats();

        effect.apply(carrierStats, "mod_id", 15f);
        effect.applyToFighterSpawnedByShip(fighter, mock(ShipAPI.class), "mod_id", 15f);

        verifyNoInteractions(carrierStats);
        for (Function<MutableShipStatsAPI, MutableStat> stat : raised) {
            assertEquals(15f, stat.apply(fighterStats).getPercentStatMod("mod_id").getValue());
        }
        for (Function<MutableShipStatsAPI, MutableStat> stat : untouched) {
            assertUnmodified(stat.apply(fighterStats));
        }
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
        ShipFacts builtInWingsOnly = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, ShieldType.FRONT).baseArmor(1000f).onlyBuiltInWings(true).build();

        assertNull(FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS.blockAllocationReason(builtInWingsOnly, ShieldType.FRONT));
        assertNotNull(FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS.blockAllocationReason(ANY_SHIP, ShieldType.FRONT));
    }

    @Test
    void convertedHangarAddsTheExtraBayVastHangarGrants() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getDynamic().getMod(Stats.CONVERTED_HANGAR_MOD).modifyFlat("vast_hangar", 1f);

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

    private static BiConsumer<ShipAPI, ShieldAPI> setsShield(ShieldType type, float upkeep, float efficiency, float arc) {
        return (ship, shield) -> verify(ship).setShield(type, upkeep, efficiency, arc);
    }

    private static BiConsumer<ShipAPI, ShieldAPI> setsShieldType(ShieldType type) {
        return (ship, shield) -> verify(shield).setType(type);
    }

    private static BiConsumer<ShipAPI, ShieldAPI> changesNothing() {
        return (ship, shield) -> {
            verify(ship, never()).setShield(any(), anyFloat(), anyFloat(), anyFloat());
            verify(shield, never()).setType(any());
        };
    }

    static Stream<Arguments> shieldsAfterShipCreation() {
        return Stream.of(
                Arguments.of("REMOVE_SHIELD takes the shield away", ShieldSkillEffect.REMOVE_SHIELD, false, ShieldType.FRONT,
                        setsShield(ShieldType.NONE, 0f, 1f, 1f)),
                Arguments.of("CREATE_FRONT_SHIELD_IF_NONE on an unshielded ship", ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, false, ShieldType.NONE,
                        setsShield(ShieldType.FRONT, ShieldSkillEffect.MAKESHIFT_SHIELD_UPKEEP, ShieldSkillEffect.MAKESHIFT_SHIELD_EFFICIENCY,
                                ShieldSkillEffect.MAKESHIFT_SHIELD_ARC)),
                Arguments.of("CREATE_FRONT_SHIELD_IF_NONE on a shielded ship", ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, true, ShieldType.FRONT,
                        changesNothing()),
                Arguments.of("CREATE_FRONT_SHIELD_IF_NONE on a phase hull", ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, false, ShieldType.PHASE,
                        changesNothing()),
                Arguments.of("CONVERT_SHIELD_TO_FRONT on a shielded ship", ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT, true, ShieldType.OMNI,
                        setsShieldType(ShieldType.FRONT)),
                Arguments.of("CONVERT_SHIELD_TO_FRONT on an unshielded ship", ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT, false, ShieldType.NONE,
                        changesNothing()),
                Arguments.of("CONVERT_SHIELD_TO_OMNI on a shielded ship", ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI, true, ShieldType.FRONT,
                        setsShieldType(ShieldType.OMNI)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shieldsAfterShipCreation")
    void shieldEffectsReshapeTheShieldAfterShipCreation(String scenario, ShieldSkillEffect effect, boolean hasShield,
            ShieldType hullShieldType, BiConsumer<ShipAPI, ShieldAPI> expected) {
        ShipAPI ship = mock(ShipAPI.class);
        ShieldAPI shield = mock(ShieldAPI.class);
        when(ship.getShield()).thenReturn(hasShield ? shield : null);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getShieldType()).thenReturn(hullShieldType);
        when(ship.getHullSpec()).thenReturn(hullSpec);

        effect.applyAfterShipCreation(ship, "mod_id", 0f);

        expected.accept(ship, shield);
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
        ShieldAPI shield = mock(ShieldAPI.class);
        when(ship.getShield()).thenReturn(shield);
        when(shield.getType()).thenReturn(ShieldType.FRONT);

        ShieldSkillEffect.SHIELD_ARC_FIXED.applyAfterShipCreation(ship, "mod_id", 100f);

        verify(shield).setArc(100f);
    }

    static Stream<Arguments> displayShieldTypes() {
        return Stream.of(
                Arguments.of("an existing shield converts to front", ShieldType.OMNI, List.of(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT), ShieldType.FRONT),
                Arguments.of("an existing shield converts to omni", ShieldType.FRONT, List.of(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI), ShieldType.OMNI),
                Arguments.of("no shield has nothing to convert", ShieldType.NONE, List.of(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT), ShieldType.NONE),
                Arguments.of("the shield is removed", ShieldType.FRONT, List.of(ShieldSkillEffect.REMOVE_SHIELD), ShieldType.NONE),
                Arguments.of("an unshielded hull gets a front shield", ShieldType.NONE, List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE), ShieldType.FRONT),
                Arguments.of("the makeshift shield never overrides an existing one", ShieldType.OMNI,
                        List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE), ShieldType.OMNI),
                Arguments.of("effects apply in allocation order", ShieldType.NONE,
                        List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI), ShieldType.OMNI),
                Arguments.of("unrelated effects are ignored", ShieldType.FRONT, List.of(ShieldSkillEffect.SHIELD_ARC_PERCENT), ShieldType.FRONT),
                Arguments.of("a phase hull keeps its phase cloak", ShieldType.PHASE,
                        List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI), ShieldType.PHASE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("displayShieldTypes")
    void resolveDisplayShieldTypeFollowsTheShieldEffects(String scenario, ShieldType hullShieldType, List<SkillEffect> effects, ShieldType expected) {
        assertEquals(expected, ShieldSkillEffect.resolveDisplayShieldType(hullShieldType, effects));
    }

    private static final ShipFacts ANY_SHIP = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, ShieldType.FRONT)
            .baseArmor(1000f).build();

    private static String shieldBlock(SkillEffect effect, ShieldType currentShieldType) {
        return effect.blockAllocationReason(ANY_SHIP, currentShieldType);
    }

    @Test
    void shieldConversionsAreBlockedOnlyWhenTheShipAlreadyHasThatShield() {
        assertEquals("Ship already has front shields.", shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT, ShieldType.FRONT));
        assertNull(shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT, ShieldType.OMNI));
        assertEquals("Ship already has omni-directional shields.", shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI, ShieldType.OMNI));
        assertNull(shieldBlock(ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI, ShieldType.FRONT));
        assertNull(shieldBlock(ShieldSkillEffect.SHIELD_ARC_PERCENT, ShieldType.FRONT));
    }

    @Test
    void removeShieldNeedsAShieldAndThePhaseCloakIsNotOne() {
        assertEquals("Ship has no shields.", shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, ShieldType.NONE));
        assertEquals("Ship has no shields.", shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, ShieldType.PHASE));
        assertNull(shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, ShieldType.FRONT));
        assertNull(shieldBlock(ShieldSkillEffect.REMOVE_SHIELD, ShieldType.OMNI));
    }

    @Test
    void shieldConversionsAndMakeshiftShieldsAreRefusedOnPhaseHulls() {
        ShipFacts phase = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, ShieldType.PHASE).phaseHull(true).baseArmor(500f).build();

        for (SkillEffect effect : List.of(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE, ShieldSkillEffect.CONVERT_SHIELD_TO_FRONT,
                ShieldSkillEffect.CONVERT_SHIELD_TO_OMNI)) {
            assertNotNull(effect.blockAllocationReason(phase, ShieldType.PHASE), effect.name());
        }
        assertNull(ShieldSkillEffect.CREATE_FRONT_SHIELD_IF_NONE.blockAllocationReason(ANY_SHIP, ShieldType.NONE));
    }

    @Test
    void minCrewPerFighterBayScalesWithTheShipSOwnBayCount() {
        MutableShipStatsAPI stats = TestStats.create();
        stats.getNumFighterBays().setBaseValue(3f);

        LogisticsSkillEffect.MIN_CREW_PER_FIGHTER_BAY.apply(stats, "mod_id", 20f);

        assertEquals(60f, stats.getMinCrewMod().getFlatBonus("mod_id").getValue());
    }

    @Test
    void recoveredHullAndCombatReadinessSpanOneFixedRangeAboveTheMagnitude() {
        MutableShipStatsAPI stats = TestStats.create();

        DefenseSkillEffect.RECOVERED_HULL_AND_CR_FLAT.apply(stats, "mod_id", 40f);

        float hullMin = stats.getDynamic().getMod("ship_recovery_hull_min").getFlatBonus("mod_id").getValue();
        float hullMax = stats.getDynamic().getMod("ship_recovery_hull_max").getFlatBonus("mod_id").getValue();
        float crMin = stats.getDynamic().getMod("ship_recovery_cr_min").getFlatBonus("mod_id").getValue();
        float crMax = stats.getDynamic().getMod("ship_recovery_cr_max").getFlatBonus("mod_id").getValue();
        assertEquals(0.4f, hullMin, 0.0001f);
        assertEquals(0.4f, crMin, 0.0001f);
        assertTrue(hullMax > hullMin);
        assertEquals(hullMax - hullMin, crMax - crMin, 0.0001f);
        assertFalse(DefenseSkillEffect.RECOVERED_HULL_AND_CR_FLAT.appliesToNpcShips());
        assertFalse(FighterSkillEffect.FIGHTER_PILOTS_RECOVERED_FLAT.appliesToNpcShips());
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
        ShipFacts phase = ShipFactsFixture.of(ShipAPI.HullSize.CRUISER, ShieldType.PHASE).phaseHull(true).baseArmor(500f).build();

        assertNull(PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.blockAllocationReason(phase, ShieldType.PHASE));
        assertNotNull(PhaseSkillEffect.PHASE_ANCHOR_EMERGENCY_DIVE.blockAllocationReason(ANY_SHIP, ShieldType.FRONT));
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
        when(phaseCloak.getSpecAPI().getEffectColor2()).thenReturn(Color.CYAN);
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

    private DamageDealtModifier captureLionsGazeListener(ShipAPI ship) {
        when(ship.getListeners(any())).thenReturn(List.of());
        OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT.applyAfterShipCreation(ship, "mod_id", 1f);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(ship).addListener(captor.capture());
        return (DamageDealtModifier) captor.getValue();
    }

    private static ShipAPI mockLionsGazeEnemy(int owner, Vector2f location) {
        ShipAPI enemy = mock(ShipAPI.class);
        when(enemy.getOwner()).thenReturn(owner);
        when(enemy.isAlive()).thenReturn(true);
        when(enemy.isHulk()).thenReturn(false);
        when(enemy.getLocation()).thenReturn(location);
        when(enemy.getFluxTracker()).thenReturn(mock(FluxTrackerAPI.class));
        return enemy;
    }

    private static WeaponAPI mockLionsGazeWeapon(BeamAPI beam, float range) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getRange()).thenReturn(range);
        when(weapon.getDamageType()).thenReturn(DamageType.ENERGY);
        when(beam.getWeapon()).thenReturn(weapon);
        mockLionsGazeDerivedStats(weapon, 0f);
        return weapon;
    }

    private static void mockLionsGazeDerivedStats(WeaponAPI weapon, float empPerSecond) {
        WeaponAPI.DerivedWeaponStatsAPI derivedStats = mock(WeaponAPI.DerivedWeaponStatsAPI.class);
        when(derivedStats.getDps()).thenReturn(100f);
        when(derivedStats.getEmpPerSecond()).thenReturn(empPerSecond);
        when(weapon.getDerivedStats()).thenReturn(derivedStats);
    }

    private record SplitBeam(ShipAPI ship, DamageDealtModifier listener, BeamAPI beam, WeaponAPI weapon, ShipAPI primaryTarget, DamageAPI damage) {
    }

    private SplitBeam splitBeam(float targetsGranted, float damageAmount, DamageType hitType) {
        ShipAPI ship = TestShip.withDynamic(SPLIT_TARGETS_KEY, targetsGranted);
        DamageDealtModifier listener = captureLionsGazeListener(ship);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWidth()).thenReturn(10f);
        when(beam.getCoreColor()).thenReturn(Color.WHITE);
        when(beam.getFringeColor()).thenReturn(Color.RED);
        WeaponAPI weapon = mockLionsGazeWeapon(beam, 2000f);
        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);
        when(primaryTarget.isAlive()).thenReturn(true);
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(damageAmount);
        when(damage.getType()).thenReturn(hitType);
        return new SplitBeam(ship, listener, beam, weapon, primaryTarget, damage);
    }

    private void withFakeBeams(SplitBeam split, List<ShipAPI> enemies, Consumer<CombatEngineAPI> body) {
        try (MockedStatic<MagicFakeBeam> fakeBeamMock = Mockito.mockStatic(MagicFakeBeam.class);
             MockedStatic<MagicFakeBeamPlugin> ignoredFakeBeamPlugin = Mockito.mockStatic(MagicFakeBeamPlugin.class)) {
            CombatEngineAPI engine = game.engine();
            List<ShipAPI> gridShips = new ArrayList<>(List.of(split.ship(), split.primaryTarget()));
            gridShips.addAll(enemies);
            game.combat().shipGridOver(gridShips);
            fakeBeamMock.when(() -> MagicFakeBeam.getShipCollisionPoint(any(), any(), any(), anyFloat()))
                    .thenAnswer(invocation -> ((ShipAPI) invocation.getArgument(2)).getLocation());
            body.accept(engine);
        }
    }

    static Stream<Arguments> hitsLionsGazeLeavesAlone() {
        return Stream.of(
                Arguments.of("a non-beam damage source", new Object(), mock(ShipAPI.class), 1f),
                Arguments.of("a target that is not a ship", mock(BeamAPI.class), mock(CombatEntityAPI.class), 1f),
                Arguments.of("no split targets granted", mock(BeamAPI.class), mock(ShipAPI.class), 0f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hitsLionsGazeLeavesAlone")
    void lionsGazeLeavesTheHitAlone(String scenario, Object source, CombatEntityAPI target, float targetsGranted) {
        DamageDealtModifier listener = captureLionsGazeListener(TestShip.withDynamic(SPLIT_TARGETS_KEY, targetsGranted));
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);

        listener.modifyDamageDealt(source, target, damage, new Vector2f(0f, 0f), false);

        verify(damage.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    @Test
    void findNearbyEnemiesExcludesNeutralOwnedShipsEvenThoughTheirOwnerDiffers() {
        SplitBeam split = splitBeam(1f, 90f, DamageType.ENERGY);
        ShipAPI neutralBystander = mockLionsGazeEnemy(100, new Vector2f(100f, 0f));

        withFakeBeams(split, List.of(neutralBystander), engine -> {
            split.listener().modifyDamageDealt(split.beam(), split.primaryTarget(), split.damage(), new Vector2f(0f, 0f), false);

            verify(split.damage().getModifier(), never()).modifyMult(anyString(), anyFloat());
            verify(engine, never()).applyDamage(eq(split.beam()), eq(neutralBystander), any(Vector2f.class), anyFloat(),
                    any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        });
    }

    private record SplitCase(String scenario, float targetsGranted, float damageAmount, DamageType hitType, boolean dps,
                             boolean forceHardFlux, float empPerSecond, int enemyCount, float expectedShare, float expectedDamage,
                             Float expectedEmp, boolean expectedSoftFlux) {

        @Override
        public String toString() {
            return scenario;
        }
    }

    static Stream<SplitCase> splitHits() {
        return Stream.of(
                new SplitCase("two split targets share a hit three ways", 2f, 90f, DamageType.ENERGY, false, false, 0f, 2,
                        1f / 3, 30f, 0f, true),
                new SplitCase("a beam that forces hard flux keeps it on split hits", 1f, 90f, DamageType.ENERGY, false, true, 0f, 1,
                        1f / 2, 45f, 0f, false),
                new SplitCase("a per-second beam applies only this tick's share", 2f, 90f, DamageType.ENERGY, true, false, 0f, 2,
                        1f / 3, 3f, null, true),
                new SplitCase("split hits deal the beam's own damage type and its emp share", 1f, 80f, DamageType.KINETIC, false, false, 20f, 1,
                        1f / 2, 40f, 8f, true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("splitHits")
    void lionsGazeSplitsAHitAcrossNearbyEnemies(SplitCase splitCase) {
        SplitBeam split = splitBeam(splitCase.targetsGranted(), splitCase.damageAmount(), splitCase.hitType());
        mockLionsGazeDerivedStats(split.weapon(), splitCase.empPerSecond());
        when(split.damage().isForceHardFlux()).thenReturn(splitCase.forceHardFlux());
        if (splitCase.dps()) {
            when(split.damage().isDps()).thenReturn(true);
            when(split.damage().getDpsDuration()).thenReturn(0.1f);
        }
        List<Vector2f> enemyLocations = List.of(new Vector2f(100f, 0f), new Vector2f(0f, 100f));
        List<ShipAPI> enemies = enemyLocations.subList(0, splitCase.enemyCount()).stream()
                .map(location -> mockLionsGazeEnemy(1, location)).toList();

        withFakeBeams(split, enemies, engine -> {
            String returnedModifierId = split.listener().modifyDamageDealt(split.beam(), split.primaryTarget(), split.damage(),
                    new Vector2f(0f, 0f), false);

            assertEquals(SPLIT_SHARE_ID, returnedModifierId);
            verify(split.damage().getModifier()).modifyMult(SPLIT_SHARE_ID, splitCase.expectedShare());
            for (ShipAPI enemy : enemies) {
                verify(engine).applyDamage(eq(split.beam()), eq(enemy), any(Vector2f.class),
                        org.mockito.AdditionalMatchers.eq(splitCase.expectedDamage(), 0.0001f), eq(DamageType.ENERGY),
                        splitCase.expectedEmp() == null ? anyFloat() : eq(splitCase.expectedEmp()),
                        eq(false), eq(splitCase.expectedSoftFlux()), eq(split.ship()), eq(false));
            }
        });
    }

    @Test
    void lionsGazeListenerHandsTheSplitToADroneInsteadOfApplyingDamageWhenTheHitIsReal() {
        ShipAPI ship = TestShip.withDynamic(SPLIT_TARGETS_KEY, 1f);
        DamageDealtModifier listener = captureLionsGazeListener(ship);
        BeamAPI beam = mock(BeamAPI.class);
        WeaponAPI weapon = mockLionsGazeWeapon(beam, 2000f);
        BeamWeaponSpecAPI spec = mock(BeamWeaponSpecAPI.class);
        when(weapon.getSpec()).thenReturn(spec);
        when(weapon.getSize()).thenReturn(WeaponAPI.WeaponSize.MEDIUM);
        when(spec.getWeaponId()).thenReturn("tachyonlance");
        ShipAPI primaryTarget = mock(ShipAPI.class);
        when(primaryTarget.getOwner()).thenReturn(1);
        when(primaryTarget.isAlive()).thenReturn(true);
        when(primaryTarget.getShieldCenterEvenIfNoShield()).thenReturn(new Vector2f(0f, 0f));
        ShipAPI enemy = mockLionsGazeEnemy(1, new Vector2f(100f, 0f));
        DamageAPI damage = mock(DamageAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(90f);

        SettingsAPI settings = game.settings();
        ShipHullSpecAPI hull = mock(ShipHullSpecAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(settings.getHullSpec("exiledSector_split_beam_drone")).thenReturn(hull);
        when(settings.createEmptyVariant("exiledSector_split_beam_drone", hull)).thenReturn(variant);
        com.fs.starfarer.api.FactoryAPI factory = mock(com.fs.starfarer.api.FactoryAPI.class);
        when(factory.createPerson()).thenReturn(mock(com.fs.starfarer.api.characters.PersonAPI.class));
        ShipAPI drone = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(drone.getAllWeapons()).thenReturn(List.of(mock(WeaponAPI.class)));
        when(drone.getLocation()).thenReturn(new Vector2f());
        CombatEngineAPI engine = game.engine();
        game.combat().shipGridOver(List.of(ship, primaryTarget, enemy));
        when(engine.createFXDrone(variant)).thenReturn(drone);
        game.global().when(Global::getFactory).thenReturn(factory);

        listener.modifyDamageDealt(beam, primaryTarget, damage, new Vector2f(0f, 0f), true);

        verify(engine).addEntity(drone);
        verify(engine, never()).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void lionsGazeListenerDoesNotReSplitItsOwnSyntheticHits() {
        SplitBeam split = splitBeam(2f, 90f, DamageType.ENERGY);
        List<ShipAPI> enemies = List.of(mockLionsGazeEnemy(1, new Vector2f(100f, 0f)), mockLionsGazeEnemy(1, new Vector2f(0f, 100f)));

        withFakeBeams(split, enemies, engine -> {
            Mockito.doAnswer(invocation -> {
                DamageAPI splitDamage = mock(DamageAPI.class);
                when(splitDamage.getDamage()).thenReturn(invocation.getArgument(3));
                when(splitDamage.getType()).thenReturn(invocation.getArgument(4));
                split.listener().modifyDamageDealt(invocation.getArgument(0), invocation.getArgument(1), splitDamage,
                        invocation.getArgument(2), false);
                return null;
            }).when(engine).applyDamage(any(), any(), any(), anyFloat(), any(), anyFloat(), anyBoolean(), anyBoolean(), any(), anyBoolean());

            split.listener().modifyDamageDealt(split.beam(), split.primaryTarget(), split.damage(), new Vector2f(0f, 0f), false);

            verify(engine, times(2)).applyDamage(eq(split.beam()), any(), any(), anyFloat(), any(),
                    anyFloat(), anyBoolean(), anyBoolean(), eq(split.ship()), anyBoolean());
        });
    }

    @Test
    void lionsGazeRadiusIsHalfTheBeamsModifiedRange() {
        SplitBeam split = splitBeam(1f, 90f, DamageType.ENERGY);
        when(split.weapon().getRange()).thenReturn(1000f);
        ShipAPI enemyJustOutOfHalfRange = mockLionsGazeEnemy(1, new Vector2f(600f, 0f));

        withFakeBeams(split, List.of(enemyJustOutOfHalfRange), engine -> {
            Vector2f point = new Vector2f(0f, 0f);
            split.listener().modifyDamageDealt(split.beam(), split.primaryTarget(), split.damage(), point, false);
            verify(split.damage().getModifier(), never()).modifyMult(anyString(), anyFloat());

            when(split.weapon().getRange()).thenReturn(1400f);
            when(engine.getTotalElapsedTime(false)).thenReturn(1f);
            split.listener().modifyDamageDealt(split.beam(), split.primaryTarget(), split.damage(), point, false);
            verify(split.damage().getModifier()).modifyMult(SPLIT_SHARE_ID, 1f / 2);
        });
    }
}
