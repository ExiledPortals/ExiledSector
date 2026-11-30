package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SharedStatAuraFieldTest {

    private static final float EPSILON = 1e-4f;
    private static final SharedStat DAMAGE = SharedStat.BALLISTIC_WEAPON_DAMAGE;

    private static ShipAPI ship(int owner, Vector2f location, Map<String, Float> magnitudes) {
        return CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(owner).dynamic(magnitudes).alive().at(location).build();
    }

    private static SharedStatAuraListener auraSource(ShipAPI sourceShip) {
        return new SharedStatAuraListener(sourceShip);
    }

    private static AuraField.ShipsNear among(ShipAPI... ships) {
        return (source, radius, filter) -> List.of(ships).stream().filter(filter).toList();
    }

    @Test
    void theStrongestSourceAppliesToItselfAndAlliesInRangeOnly() {
        ShipAPI strongShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));
        ShipAPI weakShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 6f));
        ShipAPI ally = ship(0, new Vector2f(SharedStatAuraListener.RANGE, 0f), Map.of());
        ShipAPI distantAlly = ship(0, new Vector2f(SharedStatAuraListener.RANGE + 1f, 0f), Map.of());
        ShipAPI enemy = ship(1, new Vector2f(), Map.of());
        ShipAPI stationModule = ship(0, new Vector2f(), Map.of());
        when(stationModule.isStationModule()).thenReturn(true);

        Map<ShipAPI, Float> bonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(strongShip), auraSource(weakShip)),
                among(strongShip, weakShip, ally, distantAlly, enemy, stationModule), DAMAGE);

        assertEquals(10f, bonuses.get(strongShip), EPSILON);
        assertEquals(10f, bonuses.get(weakShip), EPSILON);
        assertEquals(10f, bonuses.get(ally), EPSILON);
        assertFalse(bonuses.containsKey(distantAlly));
        assertFalse(bonuses.containsKey(enemy));
        assertFalse(bonuses.containsKey(stationModule));
    }

    @Test
    void increasedAuraEffectMakesASourceTheStrongestOverTheSameAuraWithoutIt() {
        ShipAPI boostedShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 20f));
        ShipAPI plainShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));
        ShipAPI ally = ship(0, new Vector2f(), Map.of());

        Map<ShipAPI, Float> bonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(plainShip), auraSource(boostedShip)),
                among(boostedShip, plainShip, ally), DAMAGE);

        assertEquals(12f, bonuses.get(boostedShip), EPSILON);
        assertEquals(12f, bonuses.get(plainShip), EPSILON);
        assertEquals(12f, bonuses.get(ally), EPSILON);
    }

    @Test
    void fightersAndDronesOfTheSideAreCovered() {
        ShipAPI sourceShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));
        ShipAPI fighter = ship(0, new Vector2f(), Map.of());
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI drone = ship(0, new Vector2f(), Map.of());
        when(drone.isDrone()).thenReturn(true);
        ShipAPI enemyFighter = ship(1, new Vector2f(), Map.of());
        when(enemyFighter.isFighter()).thenReturn(true);

        Map<ShipAPI, Float> bonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(sourceShip)),
                among(fighter, drone, enemyFighter), DAMAGE);

        assertEquals(10f, bonuses.get(fighter), EPSILON);
        assertEquals(10f, bonuses.get(drone), EPSILON);
        assertFalse(bonuses.containsKey(enemyFighter));
    }

    @Test
    void increasedAuraEffectScalesAddedAndExtraDamageAuras() {
        ShipAPI sourceShip = ship(0, new Vector2f(), Map.of(SharedStat.ADDED_HIGH_EXPLOSIVE_DAMAGE.magnitudeKey(), 20f,
                SharedStat.ADDED_KINETIC_DAMAGE.magnitudeKey(), 30f, SharedStat.EXTRA_FRAGMENTATION_DAMAGE.magnitudeKey(), 15f,
                AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f));
        List<SharedStatAuraListener> sources = List.of(auraSource(sourceShip));

        assertEquals(30f, SharedStatAuraField.strongestPerCoveredShip(sources, among(sourceShip), SharedStat.ADDED_HIGH_EXPLOSIVE_DAMAGE)
                .get(sourceShip), EPSILON);
        assertEquals(45f, SharedStatAuraField.strongestPerCoveredShip(sources, among(sourceShip), SharedStat.ADDED_KINETIC_DAMAGE)
                .get(sourceShip), EPSILON);
        assertEquals(22.5f, SharedStatAuraField.strongestPerCoveredShip(sources, among(sourceShip), SharedStat.EXTRA_FRAGMENTATION_DAMAGE)
                .get(sourceShip), EPSILON);
    }

    @Test
    void fluxCapacityIsIncreasedAndRestored() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat fluxCapacity = new MutableStat(1000f);
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getFluxCapacity()).thenReturn(fluxCapacity);

        SharedStat.FLUX_CAPACITY.apply(target, 10f);

        assertEquals(1100f, fluxCapacity.getModifiedValue(), EPSILON);

        SharedStat.FLUX_CAPACITY.remove(target);

        assertEquals(1000f, fluxCapacity.getModifiedValue(), EPSILON);
    }

    @Test
    void armorAndHullDamageTakenAreReducedAndRestored() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat armorDamageTaken = new MutableStat(1f);
        MutableStat hullDamageTaken = new MutableStat(1f);
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getArmorDamageTakenMult()).thenReturn(armorDamageTaken);
        when(stats.getHullDamageTakenMult()).thenReturn(hullDamageTaken);

        SharedStat.ARMOR_DAMAGE_TAKEN.apply(target, 10f);
        SharedStat.HULL_DAMAGE_TAKEN.apply(target, 20f);

        assertEquals(0.9f, armorDamageTaken.getModifiedValue(), EPSILON);
        assertEquals(0.8f, hullDamageTaken.getModifiedValue(), EPSILON);

        SharedStat.ARMOR_DAMAGE_TAKEN.remove(target);
        SharedStat.HULL_DAMAGE_TAKEN.remove(target);

        assertEquals(1f, armorDamageTaken.getModifiedValue(), EPSILON);
        assertEquals(1f, hullDamageTaken.getModifiedValue(), EPSILON);
    }

    @Test
    void phaseCloakCostsAreReducedAndRestored() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus activationCost = new StatBonus();
        StatBonus upkeepCost = new StatBonus();
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getPhaseCloakActivationCostBonus()).thenReturn(activationCost);
        when(stats.getPhaseCloakUpkeepCostBonus()).thenReturn(upkeepCost);

        SharedStat.PHASE_CLOAK_ACTIVATION_COST.apply(target, 20f);
        SharedStat.PHASE_CLOAK_UPKEEP_COST.apply(target, 20f);

        assertEquals(80f, activationCost.computeEffective(100f), EPSILON);
        assertEquals(80f, upkeepCost.computeEffective(100f), EPSILON);

        SharedStat.PHASE_CLOAK_ACTIVATION_COST.remove(target);
        SharedStat.PHASE_CLOAK_UPKEEP_COST.remove(target);

        assertEquals(100f, activationCost.computeEffective(100f), EPSILON);
        assertEquals(100f, upkeepCost.computeEffective(100f), EPSILON);
    }

    @Test
    void hasteRaisesTopSpeedAndEveryManeuverabilityStat() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat topSpeed = new MutableStat(100f);
        MutableStat acceleration = new MutableStat(100f);
        MutableStat deceleration = new MutableStat(100f);
        MutableStat turnAcceleration = new MutableStat(100f);
        MutableStat maxTurnRate = new MutableStat(100f);
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getMaxSpeed()).thenReturn(topSpeed);
        when(stats.getAcceleration()).thenReturn(acceleration);
        when(stats.getDeceleration()).thenReturn(deceleration);
        when(stats.getTurnAcceleration()).thenReturn(turnAcceleration);
        when(stats.getMaxTurnRate()).thenReturn(maxTurnRate);

        SharedStat.TOP_SPEED.apply(target, 10f);
        SharedStat.MANEUVERABILITY.apply(target, 10f);

        assertEquals(110f, topSpeed.getModifiedValue(), EPSILON);
        assertEquals(110f, acceleration.getModifiedValue(), EPSILON);
        assertEquals(110f, deceleration.getModifiedValue(), EPSILON);
        assertEquals(110f, maxTurnRate.getModifiedValue(), EPSILON);
        assertTrue(turnAcceleration.getModifiedValue() > 110f);
    }

    @Test
    void eachStatOfAnAuraOnlyCountsSourcesThatCarryIt() {
        ShipAPI sourceShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));

        Map<ShipAPI, Float> speedBonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(sourceShip)), among(sourceShip),
                SharedStat.BALLISTIC_WEAPON_PROJECTILE_SPEED);

        assertTrue(speedBonuses.isEmpty());
    }

    @Test
    void aRetreatingSourceGrantsNothing() {
        ShipAPI sourceShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));
        when(sourceShip.isRetreating()).thenReturn(true);

        assertTrue(SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(sourceShip)), among(sourceShip), DAMAGE).isEmpty());
    }

    @Test
    void auraEffectAndFlatAndIncreasedAreaOfEffectScaleStrengthAndReach() {
        ShipAPI sourceShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f,
                AuraSourceListener.AURA_AREA_OF_EFFECT_FLAT_KEY, 200f, AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 50f));
        float scaledRange = (SharedStatAuraListener.RANGE + 200f) * 1.5f;
        ShipAPI reachedAlly = ship(0, new Vector2f(scaledRange, 0f), Map.of());
        ShipAPI unreachedAlly = ship(0, new Vector2f(scaledRange + 1f, 0f), Map.of());

        Map<ShipAPI, Float> bonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(sourceShip)), among(reachedAlly, unreachedAlly), DAMAGE);

        assertEquals(15f, bonuses.get(reachedAlly), EPSILON);
        assertFalse(bonuses.containsKey(unreachedAlly));
    }

    @Test
    void nonBeamEnergyRangeIsOffsetOnBeamsSoTheirPooledPercentStaysUnchanged() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        StatBonus energyRange = new StatBonus();
        StatBonus beamRange = new StatBonus();
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getEnergyWeaponRangeBonus()).thenReturn(energyRange);
        when(stats.getBeamWeaponRangeBonus()).thenReturn(beamRange);

        SharedStat.NON_BEAM_ENERGY_WEAPON_RANGE.apply(target, 10f);

        assertEquals(10f, energyRange.getPercentMod(), EPSILON);
        assertEquals(0f, energyRange.getPercentMod() + beamRange.getPercentMod(), EPSILON);

        SharedStat.NON_BEAM_ENERGY_WEAPON_RANGE.remove(target);

        assertEquals(0f, energyRange.getPercentMod(), EPSILON);
        assertEquals(0f, beamRange.getPercentMod(), EPSILON);
    }

    @Test
    void energyDamageTakenIsReducedAndRestored() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat hullAndArmor = new MutableStat(1f);
        MutableStat shields = new MutableStat(1f);
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getEnergyDamageTakenMult()).thenReturn(hullAndArmor);
        when(stats.getEnergyShieldDamageTakenMult()).thenReturn(shields);

        SharedStat.ENERGY_DAMAGE_TAKEN.apply(target, 5f);

        assertEquals(0.95f, hullAndArmor.getModifiedValue(), EPSILON);
        assertEquals(0.95f, shields.getModifiedValue(), EPSILON);

        SharedStat.ENERGY_DAMAGE_TAKEN.remove(target);

        assertEquals(1f, hullAndArmor.getModifiedValue(), EPSILON);
        assertEquals(1f, shields.getModifiedValue(), EPSILON);
    }

    @Test
    void beamHardFluxGrantsTheShareAndTheBeamListener() {
        ShipAPI target = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        StatBonus hardFluxPercent = new StatBonus();
        when(target.getMutableStats()).thenReturn(stats);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getMod(anyString())).thenReturn(hardFluxPercent);

        SharedStat.BEAM_WEAPON_HARD_FLUX.apply(target, 5f);

        assertEquals(5f, hardFluxPercent.computeEffective(0f), EPSILON);
        verify(target).addListener(any(DamageDealtModifier.class));

        SharedStat.BEAM_WEAPON_HARD_FLUX.remove(target);

        assertEquals(0f, hardFluxPercent.computeEffective(0f), EPSILON);
    }
}
