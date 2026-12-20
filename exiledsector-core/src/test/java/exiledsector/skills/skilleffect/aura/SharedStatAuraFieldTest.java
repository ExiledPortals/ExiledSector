package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SharedStatAuraFieldTest {

    private static final float EPSILON = 1e-4f;
    private static final SharedStat DAMAGE = SharedStat.BALLISTIC_WEAPON_DAMAGE;

    private static ShipAPI ship(int owner, Vector2f location, Map<String, Float> magnitudes) {
        return TestShip.ship().owner(owner).dynamic(magnitudes).at(location).build();
    }

    private static SharedStatAuraListener auraSource(ShipAPI sourceShip) {
        return new SharedStatAuraListener(sourceShip);
    }

    private static AuraField.ShipsNear among(ShipAPI... ships) {
        return (source, radius, filter) -> List.of(ships).stream().filter(filter).toList();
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
    void sharedPhaseCostReductionsStopAtZeroAndTheFloorLiftsWhenTheAuraLeaves() {
        ShipAPI target = TestShip.ship().build();
        StatBonus activationCost = target.getMutableStats().getPhaseCloakActivationCostBonus();
        activationCost.modifyPercent("tree", -90f);

        SharedStat.PHASE_CLOAK_ACTIVATION_COST.apply(target, 30f);
        assertEquals(0f, activationCost.computeEffective(100f), EPSILON);

        SharedStat.PHASE_CLOAK_ACTIVATION_COST.remove(target);
        assertEquals(10f, activationCost.computeEffective(100f), EPSILON);
    }

    @Test
    void maneuverabilityRaisesTurnAccelerationMoreThanTheOtherManeuverabilityStats() {
        ShipAPI target = TestShip.ship().stat(MutableShipStatsAPI::getTurnAcceleration, 100f).build();

        SharedStat.MANEUVERABILITY.apply(target, 10f);

        assertTrue(target.getMutableStats().getTurnAcceleration().getModifiedValue() > 110f);
    }

    @Test
    void eachStatOfAnAuraOnlyCountsSourcesThatCarryIt() {
        ShipAPI sourceShip = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));

        Map<ShipAPI, Float> speedBonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(sourceShip)), among(sourceShip),
                SharedStat.BALLISTIC_WEAPON_PROJECTILE_SPEED);

        assertTrue(speedBonuses.isEmpty());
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

    @Test
    void aSourceThatCoversItsOwnStrikecraftReachesThemAtAnyDistanceButNotOtherShipsStrikecraft() {
        ShipAPI carrier = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f, AuraSourceListener.OWN_STRIKECRAFT_AT_ANY_DISTANCE_KEY, 1f));
        ShipAPI ownStrikecraft = TestShip.fighter().at(100000f, 0f).build();
        ShipAPI otherStrikecraft = TestShip.fighter().at(100000f, 0f).build();
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(wing.getWingMembers()).thenReturn(List.of(ownStrikecraft));
        when(carrier.getAllWings()).thenReturn(List.of(wing));

        Map<ShipAPI, Float> bonuses = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(carrier)),
                among(carrier, ownStrikecraft, otherStrikecraft), DAMAGE);

        assertEquals(10f, bonuses.get(ownStrikecraft), EPSILON);
        assertFalse(bonuses.containsKey(otherStrikecraft));
    }

    @Test
    void aStrikecraftCoveredAtAnyDistanceIsReachedOnlyOnceItsCarrierIsMarked() {
        ShipAPI carrier = ship(0, new Vector2f(), Map.of(DAMAGE.magnitudeKey(), 10f));
        ShipAPI farStrikecraft = TestShip.fighter().dynamic(Map.of(AuraSourceListener.OWN_STRIKECRAFT_AT_ANY_DISTANCE_KEY, 1f))
                .at(100000f, 0f).build();
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(wing.getWingMembers()).thenReturn(List.of(farStrikecraft));
        when(carrier.getAllWings()).thenReturn(List.of(wing));

        Map<ShipAPI, Float> unmarked = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(carrier)), among(carrier, farStrikecraft), DAMAGE);
        OwnStrikecraftReach.markCarrier(carrier);
        Map<ShipAPI, Float> marked = SharedStatAuraField.strongestPerCoveredShip(List.of(auraSource(carrier)), among(carrier, farStrikecraft), DAMAGE);

        assertFalse(unmarked.containsKey(farStrikecraft));
        assertEquals(10f, marked.get(farStrikecraft), EPSILON);
    }
}
