package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;

class MalfunctionAuraFieldTest {

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).build();
    }

    private static MalfunctionAuraListener auraSource(String id, float percent) {
        return new MalfunctionAuraListener(ship(id, 0, Map.of(MalfunctionAuraListener.MALFUNCTION_PERCENT_KEY, percent)));
    }

    @Test
    void malfunctionAuraTakesTheStrongestSourceRatherThanStacking() {
        ShipAPI enemy = ship("enemy", 1, Map.of());
        ShipAPI ally = ship("ally", 0, Map.of());
        GravityDragField.ShipsNear everyone = (source, radius, filter) -> List.of(enemy, ally).stream().filter(filter).toList();

        Map<ShipAPI, Float> malfunctions = MalfunctionAuraField.strongestPerTarget(List.of(auraSource("a", 5f), auraSource("b", 3f), auraSource("c", 5f)),
                everyone);

        assertEquals(5f, malfunctions.get(enemy), 0.001f);
        assertFalse(malfunctions.containsKey(ally));
    }

    @Test
    void enemyFightersAndDronesCanMalfunctionToo() {
        ShipAPI fighter = ship("fighter", 1, Map.of());
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI drone = ship("drone", 1, Map.of());
        when(drone.isDrone()).thenReturn(true);
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(fighter, drone).stream().filter(filter).toList();

        Map<ShipAPI, Float> malfunctions = MalfunctionAuraField.strongestPerTarget(List.of(auraSource("a", 5f)), everyone);

        assertEquals(5f, malfunctions.get(fighter), 0.001f);
        assertEquals(5f, malfunctions.get(drone), 0.001f);
    }

    @Test
    void auraEffectAndAuraRangeScaleTheChanceAndItsReach() {
        MalfunctionAuraListener scaledSource = auraSource(Map.of(MalfunctionAuraListener.MALFUNCTION_PERCENT_KEY, 4f,
                AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 25f, AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 20f));
        ShipAPI enemyBeyondBaseRange = enemyAt(MalfunctionAuraField.RANGE * 1.15f);
        ShipAPI enemyBeyondScaledRange = enemyAt(MalfunctionAuraField.RANGE * 1.25f);
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(enemyBeyondBaseRange, enemyBeyondScaledRange).stream().filter(filter).toList();

        Map<ShipAPI, Float> malfunctions = MalfunctionAuraField.strongestPerTarget(List.of(scaledSource), everyone);

        assertEquals(5f, malfunctions.get(enemyBeyondBaseRange), 0.001f);
        assertFalse(malfunctions.containsKey(enemyBeyondScaledRange));
    }

    private static MalfunctionAuraListener auraSource(Map<String, Float> magnitudes) {
        return new MalfunctionAuraListener(ship("source", 0, magnitudes));
    }

    private static ShipAPI enemyAt(float distance) {
        return TestShip.ship("enemy" + distance).owner(1)
                .at(distance, 0f).build();
    }
}
