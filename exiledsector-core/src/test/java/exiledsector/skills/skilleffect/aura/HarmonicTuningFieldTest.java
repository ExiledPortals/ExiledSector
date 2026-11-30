package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HarmonicTuningFieldTest {

    private static final float EPSILON = 1e-4f;

    private static ShipAPI ship(int owner, Map<String, Float> magnitudes) {
        return CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(owner).dynamic(magnitudes).alive().at(new Vector2f()).build();
    }

    private static ShipAPI sierra(int owner) {
        ShipAPI ship = ship(owner, Map.of());
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.getId()).thenReturn(SecretsOfTheFrontierCompat.SIERRA_PERSON_ID);
        when(ship.getCaptain()).thenReturn(captain);
        return ship;
    }

    @Test
    void wholeSideGetsTheStrongestTuningWhileSierraIsDeployed() {
        ShipAPI strongShip = ship(0, Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 15f));
        HarmonicTuningListener strong = new HarmonicTuningListener(strongShip);
        ShipAPI weakShip = ship(0, Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 5f));
        HarmonicTuningListener weak = new HarmonicTuningListener(weakShip);
        ShipAPI sierra = sierra(0);
        ShipAPI ally = ship(0, Map.of());
        ShipAPI enemy = ship(1, Map.of());

        Map<ShipAPI, Float> tuning = HarmonicTuningField.strongestPerTarget(List.of(strong, weak), List.of(strongShip, weakShip, sierra, ally, enemy));

        assertEquals(15f, tuning.get(strongShip), EPSILON);
        assertEquals(15f, tuning.get(weakShip), EPSILON);
        assertEquals(15f, tuning.get(sierra), EPSILON);
        assertEquals(15f, tuning.get(ally), EPSILON);
        assertFalse(tuning.containsKey(enemy));
    }

    @Test
    void theSidesFightersAndDronesAreTunedToo() {
        ShipAPI tunedShip = ship(0, Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 15f));
        ShipAPI fighter = ship(0, Map.of());
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI drone = ship(0, Map.of());
        when(drone.isDrone()).thenReturn(true);

        Map<ShipAPI, Float> tuning = HarmonicTuningField.strongestPerTarget(List.of(new HarmonicTuningListener(tunedShip)),
                List.of(tunedShip, sierra(0), fighter, drone));

        assertEquals(15f, tuning.get(fighter), EPSILON);
        assertEquals(15f, tuning.get(drone), EPSILON);
    }

    @Test
    void auraEffectScalesTheTuningWhileAuraRangeChangesNothing() {
        ShipAPI tunedShip = ship(0, Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 10f, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f,
                AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, -100f));
        HarmonicTuningListener tuned = new HarmonicTuningListener(tunedShip);
        ShipAPI distantAlly = CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(0).alive().at(new Vector2f(50000f, 0f)).build();

        Map<ShipAPI, Float> tuning = HarmonicTuningField.strongestPerTarget(List.of(tuned), List.of(tunedShip, sierra(0), distantAlly));

        assertEquals(15f, tuning.get(tunedShip), EPSILON);
        assertEquals(15f, tuning.get(distantAlly), EPSILON);
    }

    @Test
    void noTuningWithoutSierraOnTheSameSide() {
        ShipAPI tunedShip = ship(0, Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 15f));
        HarmonicTuningListener tuned = new HarmonicTuningListener(tunedShip);
        ShipAPI ally = ship(0, Map.of());

        assertTrue(HarmonicTuningField.strongestPerTarget(List.of(tuned), List.of(tunedShip, ally)).isEmpty());
        assertTrue(HarmonicTuningField.strongestPerTarget(List.of(tuned), List.of(tunedShip, ally, sierra(1))).isEmpty());
    }

    @Test
    void tuningReducesShieldAndPhaseUpkeepAndClearsAgain() {
        ShipAPI ally = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat shieldUpkeep = new MutableStat(1f);
        StatBonus phaseUpkeep = new StatBonus();
        when(ally.getMutableStats()).thenReturn(stats);
        when(stats.getShieldUpkeepMult()).thenReturn(shieldUpkeep);
        when(stats.getPhaseCloakUpkeepCostBonus()).thenReturn(phaseUpkeep);

        HarmonicTuningField.apply(ally, 15f);

        assertEquals(0.85f, shieldUpkeep.getModifiedValue(), EPSILON);
        assertEquals(85f, phaseUpkeep.computeEffective(100f), EPSILON);

        HarmonicTuningField.remove(ally);

        assertEquals(1f, shieldUpkeep.getModifiedValue(), EPSILON);
        assertEquals(100f, phaseUpkeep.computeEffective(100f), EPSILON);
    }
}
