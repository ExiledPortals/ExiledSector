package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HarmonicTuningFieldTest {

    private static final float EPSILON = 1e-4f;

    private static ShipAPI ship(int owner, Vector2f location, Map<String, Float> magnitudes) {
        return CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(owner).dynamic(magnitudes).alive().at(location).build();
    }

    @Test
    void onlyAlliesInRangeGetTheStrongestTuning() {
        ShipAPI strongShip = ship(0, new Vector2f(), Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 15f));
        HarmonicTuningListener strong = new HarmonicTuningListener(strongShip);
        HarmonicTuningListener weak = new HarmonicTuningListener(ship(0, new Vector2f(), Map.of(HarmonicTuningListener.UPKEEP_PERCENT_KEY, 5f)));
        ShipAPI ally = ship(0, new Vector2f(HarmonicTuningField.RANGE, 0f), Map.of());
        ShipAPI distantAlly = ship(0, new Vector2f(HarmonicTuningField.RANGE + 1f, 0f), Map.of());
        ShipAPI enemy = ship(1, new Vector2f(100f, 0f), Map.of());
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(strongShip, ally, distantAlly, enemy).stream().filter(filter).toList();

        Map<ShipAPI, Float> tuning = HarmonicTuningField.strongestPerTarget(List.of(strong, weak), everyone);

        assertEquals(15f, tuning.get(ally), EPSILON);
        assertEquals(5f, tuning.get(strongShip), EPSILON);
        assertFalse(tuning.containsKey(distantAlly));
        assertFalse(tuning.containsKey(enemy));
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
