package exiledsector.skills;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.function.Executable;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkillEffectTest {

    private static final String SPLIT_TARGETS_KEY = "exiledSector_beamSplitTargets";

    @RegisterExtension
    final TestGame game = new TestGame();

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

    /*
     * @sps stats.writes
     * @what Build an isolated check of a named effect and all the stat changes it should make.
     * @params effectName - Registry key and heading for failures.
     * @params magnitude - Value to apply under the test modifier ID.
     * @params statWrites - Expected stat targets, modifier kinds and values.
     * @sideEffects none
     * @returns A check that applies the effect to fresh stats and reports mismatched writes.
     */
    private static Executable writes(String effectName, float magnitude, StatWrite... statWrites) {
        return () -> assertAll(effectName, () -> {
            MutableShipStatsAPI stats = TestStats.create();
            SkillEffect.byName(effectName).apply(stats, "mod_id", magnitude);

            for (StatWrite write : statWrites) {
                assertEquals(write.expected(), write.actual(stats), 1e-4f, effectName);
            }
        });
    }

    /*
     * @sps stats.durabilityAndFlux
     * @what Check the stat targets and magnitudes of durability, shield and flux effects.
     * @params none
     * @sideEffects Applies each effect to isolated ship stats.
     * @throws AssertionError - A named effect fails its expected stat writes.
     */
    @Test
    void durabilityAndFluxEffectsWriteTheirVanillaStats() {
        assertAll(
                writes("HULL_PERCENT", 10f, percent(MutableShipStatsAPI::getHullBonus, 10f)),
                writes("HULL_FLAT", 250f, flat(MutableShipStatsAPI::getHullBonus, 250f)),
                writes("HULL_MULT", 2f, mult(MutableShipStatsAPI::getHullBonus, 1.02f)),
                writes("ARMOR_PERCENT", 10f, percent(MutableShipStatsAPI::getArmorBonus, 10f)),
                writes("FLUX_CAPACITY_PERCENT", 1f, percent(MutableShipStatsAPI::getFluxCapacity, 1f)),
                writes("FLUX_DISSIPATION_PERCENT", 10f, percent(MutableShipStatsAPI::getFluxDissipation, 10f)),
                writes("SHIELD_ARC_PERCENT", 20f, percent(MutableShipStatsAPI::getShieldArcBonus, 20f)),
                writes("SHIELD_UPKEEP_PERCENT", -15f, percent(MutableShipStatsAPI::getShieldUpkeepMult, -15f)),
                writes("SHIELD_ABSORPTION_PERCENT", -10f, percent(MutableShipStatsAPI::getShieldAbsorptionMult, -10f)),
                writes("SHIELD_TURN_RATE_PERCENT", 15f, percent(MutableShipStatsAPI::getShieldTurnRateMult, 15f)),
                writes("SHIELD_RAISE_RATE_PERCENT", 15f, percent(MutableShipStatsAPI::getShieldUnfoldRateMult, 15f)),
                writes("WEAPON_DURABILITY_PERCENT", 20f, percent(MutableShipStatsAPI::getWeaponHealthBonus, 20f)),
                writes("ENGINE_DURABILITY_PERCENT", 15f, percent(MutableShipStatsAPI::getEngineHealthBonus, 15f)),
                writes("REPAIR_TIME_PERCENT", -20f,
                        percent(MutableShipStatsAPI::getCombatWeaponRepairTimeMult, -20f),
                        percent(MutableShipStatsAPI::getCombatEngineRepairTimeMult, -20f)),
                writes("OVERLOAD_DURATION_PERCENT", -15f, percent(MutableShipStatsAPI::getOverloadTimeMod, -15f)),
                writes("ENERGY_DAMAGE_TAKEN_PERCENT", -10f,
                        percent(MutableShipStatsAPI::getEnergyDamageTakenMult, -10f),
                        percent(MutableShipStatsAPI::getEnergyShieldDamageTakenMult, -10f)),
                writes("ZERO_FLUX_BOOST_FLUX_LEVEL_PERCENT", 10f, flat(MutableShipStatsAPI::getZeroFluxMinimumFluxLevel, 0.1f)));
    }

    /*
     * @sps stats.logisticsAndSensors
     * @what Check the stat targets and magnitudes of capacity, sensor and campaign effects.
     * @params none
     * @sideEffects Applies each effect to isolated ship stats.
     * @throws AssertionError - A named effect fails its expected stat writes.
     */
    @Test
    void logisticsAndSensorEffectsWriteTheirVanillaStats() {
        assertAll(
                writes("FUEL_CAPACITY_PERCENT", 20f, percent(MutableShipStatsAPI::getFuelMod, 20f)),
                writes("CARGO_CAPACITY_PERCENT", 20f, percent(MutableShipStatsAPI::getCargoMod, 20f)),
                writes("CREW_CAPACITY_PERCENT", 20f, percent(MutableShipStatsAPI::getMaxCrewMod, 20f)),
                writes("FUEL_CAPACITY_MULT", 1f, mult(MutableShipStatsAPI::getFuelMod, 1.01f)),
                writes("CARGO_CAPACITY_MULT", 1f, mult(MutableShipStatsAPI::getCargoMod, 1.01f)),
                writes("CREW_CAPACITY_MULT", 1f, mult(MutableShipStatsAPI::getMaxCrewMod, 1.01f)),
                writes("SENSOR_PROFILE_PERCENT", -10f, percent(MutableShipStatsAPI::getSensorProfile, -10f)),
                writes("SENSOR_STRENGTH_PERCENT", 20f, percent(MutableShipStatsAPI::getSensorStrength, 20f)),
                writes("COMBAT_VISION", 1000f, flat(MutableShipStatsAPI::getSightRadiusMod, 1000f)),
                writes("CORONA_RESISTANCE_MULT", -25f, mult(stats -> stats.getDynamic().getStat(Stats.CORONA_EFFECT_MULT), 0.75f)),
                writes("CREW_LOSS_PERCENT", -15f, percent(MutableShipStatsAPI::getCrewLossMult, -15f)),
                writes("CREW_SALARY_MULT", 100f, mult(stats -> stats.getDynamic().getStat("ship_crew_salary_mult"), 2f)));
    }

    /*
     * @sps stats.weapon
     * @what Check the stat targets and magnitudes of weapon and missile effects.
     * @params none
     * @sideEffects Applies each effect to isolated ship stats.
     * @throws AssertionError - A named effect fails its expected stat writes.
     */
    @Test
    void weaponEffectsWriteTheirVanillaStats() {
        assertAll(
                writes("BALLISTIC_WEAPON_DAMAGE_PERCENT", 5f, percent(MutableShipStatsAPI::getBallisticWeaponDamageMult, 5f)),
                writes("MISSILE_WEAPON_DAMAGE_PERCENT", 5f, percent(MutableShipStatsAPI::getMissileWeaponDamageMult, 5f)),
                writes("MISSILE_WEAPON_FLIGHT_MANEUVERABILITY_PERCENT", -30f,
                        percent(MutableShipStatsAPI::getMissileAccelerationBonus, -30f),
                        percent(MutableShipStatsAPI::getMissileMaxTurnRateBonus, -30f),
                        percent(MutableShipStatsAPI::getMissileTurnAccelerationBonus, -30f)),
                writes("BALLISTIC_WEAPON_RANGE_PERCENT", 15f, percent(MutableShipStatsAPI::getBallisticWeaponRangeBonus, 15f)),
                writes("ENERGY_WEAPON_RANGE_PERCENT", 15f, percent(MutableShipStatsAPI::getEnergyWeaponRangeBonus, 15f)),
                writes("BEAM_WEAPON_RANGE_PERCENT", 15f, percent(MutableShipStatsAPI::getBeamWeaponRangeBonus, 15f)),
                writes("BALLISTIC_WEAPON_AMMO_PERCENT", 20f, percent(MutableShipStatsAPI::getBallisticAmmoBonus, 20f)),
                writes("ENERGY_WEAPON_AMMO_PERCENT", 20f, percent(MutableShipStatsAPI::getEnergyAmmoBonus, 20f)),
                writes("MISSILE_WEAPON_AMMO_PERCENT", 25f, percent(MutableShipStatsAPI::getMissileAmmoBonus, 25f)),
                writes("WEAPON_TURN_RATE_PERCENT", 20f,
                        percent(MutableShipStatsAPI::getWeaponTurnRateBonus, 20f),
                        percent(MutableShipStatsAPI::getBeamWeaponTurnRateBonus, 20f)),
                writes("WEAPON_RANGE_FALLOFF_PERCENT", -15f, percent(MutableShipStatsAPI::getWeaponRangeMultPastThreshold, -15f)),
                writes("MISSILE_WEAPON_GUIDANCE_FLAT", 1f, flat(MutableShipStatsAPI::getMissileGuidance, 1f)),
                writes("BEAM_WEAPON_HARD_FLUX_PERCENT", 50f,
                        flat(stats -> stats.getDynamic().getMod("exiledSector_beamDamageHardFluxPercent"), 50f)));
    }

    /*
     * @sps stats.movementAndReadiness
     * @what Check the stat targets and magnitudes of movement, objective and readiness effects.
     * @params none
     * @sideEffects Applies each effect to isolated ship stats.
     * @throws AssertionError - A named effect fails its expected stat writes.
     */
    @Test
    void movementAndReadinessEffectsWriteTheirVanillaStats() {
        assertAll(
                writes("TIMEFLOW_PERCENT", 10f, percent(MutableShipStatsAPI::getTimeMult, 10f)),
                writes("TOP_SPEED_PERCENT", 15f, percent(MutableShipStatsAPI::getMaxSpeed, 15f)),
                writes("PEAK_CR_DURATION_PERCENT", 20f, percent(MutableShipStatsAPI::getPeakCRDuration, 20f)),
                writes("CR_RECOVERY_RATE_PERCENT", 15f, percent(MutableShipStatsAPI::getBaseCRRecoveryRatePercentPerDay, 15f)),
                writes("MAX_COMBAT_READINESS_PERCENT", 5f, flat(MutableShipStatsAPI::getMaxCombatReadiness, 0.05f)),
                writes("OBJECTIVE_CAPTURE_RATE_MULT", 50f, mult(stats -> stats.getDynamic().getStat(Stats.SHIP_OBJECTIVE_CAP_RATE_MULT), 1.5f)),
                writes("PEAK_TIME_CREW_LOSS_FLAT", 40f, flat(stats -> stats.getDynamic().getMod("so_crew_loss_mod"), 0.4f)),
                writes("PHASE_ANCHOR_EMERGENCY_DIVE", 100f,
                        flat(stats -> stats.getDynamic().getMod("exiledSector_phaseAnchorCrPenaltyPercent"), 100f)),
                writes("MANEUVERABILITY_PERCENT", 20f,
                        percent(MutableShipStatsAPI::getAcceleration, 20f),
                        percent(MutableShipStatsAPI::getDeceleration, 20f),
                        percent(MutableShipStatsAPI::getTurnAcceleration, 40f),
                        percent(MutableShipStatsAPI::getMaxTurnRate, 20f)));
    }

    /*
     * @sps stats.fighter
     * @what Check the stat targets and magnitudes of fighter bay, pilot and replacement effects.
     * @params none
     * @sideEffects Applies each effect to isolated ship stats.
     * @throws AssertionError - A named effect fails its expected stat writes.
     */
    @Test
    void fighterEffectsWriteTheirVanillaStats() {
        assertAll(
                writes("FIGHTER_BAYS_FLAT", 1f, flat(MutableShipStatsAPI::getNumFighterBays, 1f)),
                writes("FIGHTER_PILOTS_RECOVERED_FLAT", 40f, flat(stats -> stats.getDynamic().getMod("fighter_pilots_recovered_mod"), 40f)),
                writes("FIGHTER_REPLACEMENT_DECAY_PERCENT", -15f,
                        percent(stats -> stats.getDynamic().getStat("replacement_rate_decrease_mult"), -15f)),
                writes("FIGHTER_REPLACEMENT_RECOVERY_PERCENT", 25f,
                        percent(stats -> stats.getDynamic().getStat("replacement_rate_increase_mult"), 25f)));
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

    /*
     * @sps skill-effect-test.lions-gaze-stats
     * @what Supply a fixed damage rate and configurable EMP rate for the Lion's Gaze beam fixture.
     * @params weapon - Mockito weapon whose derived stats will be stubbed.
     * @params empPerSecond - EMP rate to report alongside the fixed damage rate.
     * @sideEffects Stubs getDerivedStats on the weapon to return a new mock reporting 100 DPS and the supplied EMP rate.
     */
    private static void mockLionsGazeDerivedStats(WeaponAPI weapon, float empPerSecond) {
        WeaponAPI.DerivedWeaponStatsAPI derivedStats = mock(WeaponAPI.DerivedWeaponStatsAPI.class);
        when(derivedStats.getDps()).thenReturn(100f);
        when(derivedStats.getEmpPerSecond()).thenReturn(empPerSecond);
        when(weapon.getDerivedStats()).thenReturn(derivedStats);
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
}
