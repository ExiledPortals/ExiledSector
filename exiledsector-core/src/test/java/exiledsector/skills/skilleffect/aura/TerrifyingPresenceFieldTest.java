package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import exiledsector.skills.skilleffect.CombatTestShips.ShipBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TerrifyingPresenceFieldTest {

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();

    private static TerrifyingPresenceListener source(float penaltyPercent) {
        ShipAPI ship = CombatTestShips.ship().dynamic(TerrifyingPresenceListener.ACCURACY_PENALTY_PERCENT_KEY, penaltyPercent).alive().at(new Vector2f()).build();
        return new TerrifyingPresenceListener(ship);
    }

    private static ShipAPI shipAt(Vector2f location, int owner, MutableStat accuracy) {
        ShipBuilder ship = CombatTestShips.ship().alive().owner(owner).at(location);
        when(ship.stats().getAutofireAimAccuracy()).thenReturn(accuracy);
        return ship.build();
    }

    private static AuraField.ShipsNear among(List<ShipAPI> ships) {
        return (sourceShip, radius, filter) -> ships.stream().filter(filter).toList();
    }

    @Test
    void penaltiesFromSeveralSourcesStackOnEnemiesInRangeOnly() {
        ShipAPI enemy = shipAt(new Vector2f(500f, 0f), 1, mock(MutableStat.class));
        ShipAPI farEnemy = shipAt(new Vector2f(TerrifyingPresenceField.RANGE + 100f, 0f), 1, mock(MutableStat.class));
        ShipAPI ally = shipAt(new Vector2f(100f, 0f), 0, mock(MutableStat.class));

        Map<ShipAPI, Float> penalties = TerrifyingPresenceField.penaltyPerTarget(List.of(source(25f), source(10f)),
                among(List.of(enemy, farEnemy, ally)));

        assertEquals(0.35f, penalties.get(enemy), 0.0001f);
        assertFalse(penalties.containsKey(farEnemy));
        assertFalse(penalties.containsKey(ally));
    }

    @Test
    void aRangeBonusWidensTheSourcesReach() {
        TerrifyingPresenceListener widened = source(25f);
        when(widened.source().getMutableStats().getDynamic().getValue(TerrifyingPresenceListener.RANGE_PERCENT_KEY, 0f)).thenReturn(50f);
        ShipAPI enemy = shipAt(new Vector2f(TerrifyingPresenceField.RANGE * 1.4f, 0f), 1, mock(MutableStat.class));
        ShipAPI farEnemy = shipAt(new Vector2f(TerrifyingPresenceField.RANGE * 1.6f, 0f), 1, mock(MutableStat.class));

        Map<ShipAPI, Float> penalties = TerrifyingPresenceField.penaltyPerTarget(List.of(widened), among(List.of(enemy, farEnemy)));

        assertEquals(0.25f, penalties.get(enemy), 0.0001f);
        assertFalse(penalties.containsKey(farEnemy));
        assertTrue(TerrifyingPresenceField.penaltyPerTarget(List.of(source(25f)), among(List.of(enemy))).isEmpty());
    }

    @Test
    void auraRangePoolsWithItsOwnRangeBonusAndAuraEffectScalesThePenalty() {
        TerrifyingPresenceListener scaled = source(20f);
        when(scaled.source().getMutableStats().getDynamic().getValue(TerrifyingPresenceListener.RANGE_PERCENT_KEY, 0f)).thenReturn(30f);
        when(scaled.source().getMutableStats().getDynamic().getValue(AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 0f)).thenReturn(20f);
        when(scaled.source().getMutableStats().getDynamic().getValue(AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 0f)).thenReturn(50f);
        ShipAPI enemy = shipAt(new Vector2f(TerrifyingPresenceField.RANGE * 1.45f, 0f), 1, mock(MutableStat.class));
        ShipAPI farEnemy = shipAt(new Vector2f(TerrifyingPresenceField.RANGE * 1.55f, 0f), 1, mock(MutableStat.class));

        Map<ShipAPI, Float> penalties = TerrifyingPresenceField.penaltyPerTarget(List.of(scaled), among(List.of(enemy, farEnemy)));

        assertEquals(0.3f, penalties.get(enemy), 0.0001f);
        assertFalse(penalties.containsKey(farEnemy));
    }

    @Test
    void aRetreatingSourceTerrifiesNoOne() {
        TerrifyingPresenceListener retreating = source(25f);
        when(retreating.source().isRetreating()).thenReturn(true);
        ShipAPI enemy = shipAt(new Vector2f(500f, 0f), 1, mock(MutableStat.class));

        assertTrue(TerrifyingPresenceField.penaltyPerTarget(List.of(retreating), among(List.of(enemy))).isEmpty());
    }

    @Test
    void theFieldLowersEnemyAccuracyAndRestoresItWhenTheyLeave() {
        Vector2f enemyLocation = new Vector2f(500f, 0f);
        MutableStat accuracy = mock(MutableStat.class);
        ShipAPI enemy = shipAt(enemyLocation, 1, accuracy);
        combat.shipGridOver(List.of(enemy));
        TerrifyingPresenceField field = new TerrifyingPresenceField();
        field.sources.add(source(25f));

        field.update(0.25f);
        verify(accuracy).modifyFlat(TerrifyingPresenceField.MOD_ID, -0.25f);

        enemyLocation.set(TerrifyingPresenceField.RANGE + 100f, 0f);
        field.update(0.25f);
        verify(accuracy).unmodify(TerrifyingPresenceField.MOD_ID);
    }
}
