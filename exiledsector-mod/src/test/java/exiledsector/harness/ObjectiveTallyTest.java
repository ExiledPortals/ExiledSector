package exiledsector.harness;

import com.fs.starfarer.api.combat.BattleObjectiveAPI;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ObjectiveTallyTest {

    private static final int NEUTRAL = 100;

    private static BattleObjectiveAPI objective(int owner) {
        BattleObjectiveAPI objective = mock(BattleObjectiveAPI.class);
        when(objective.getOwner()).thenReturn(owner);
        return objective;
    }

    @Test
    void holdingsAreCountedInObjectiveSecondsAndSharedOverEveryObjectiveForTheWholeRecord() throws Exception {
        ObjectiveTally objectiveTally = new ObjectiveTally();

        objectiveTally.watch(List.of(objective(NEUTRAL), objective(NEUTRAL), objective(NEUTRAL)), 100f);
        objectiveTally.watch(List.of(objective(CombatShips.PLAYER_SIDE), objective(CombatShips.ENEMY_SIDE), objective(NEUTRAL)), 110f);
        objectiveTally.watch(List.of(objective(CombatShips.PLAYER_SIDE), objective(CombatShips.ENEMY_SIDE), objective(CombatShips.PLAYER_SIDE)), 120f);

        JSONObject objectives = objectiveTally.toJson(20f);
        assertEquals(3, objectives.getInt("count"));
        assertEquals(2, objectives.getInt("playerSideHeldAtEnd"));
        assertEquals(1, objectives.getInt("enemySideHeldAtEnd"));
        assertEquals(30.0, objectives.getDouble("playerSideHeldSeconds"), 1e-4);
        assertEquals(20.0, objectives.getDouble("enemySideHeldSeconds"), 1e-4);
        assertEquals(10.0, objectives.getDouble("neutralSeconds"), 1e-4);
        assertEquals(0.5, objectives.getDouble("playerSideShare"), 1e-4);
        assertEquals(1.0 / 3.0, objectives.getDouble("enemySideShare"), 1e-4);
    }

    @Test
    void aMapWithoutObjectivesSharesNothing() throws Exception {
        ObjectiveTally objectiveTally = new ObjectiveTally();

        objectiveTally.watch(List.of(), 0f);
        objectiveTally.watch(List.of(), 5f);

        JSONObject objectives = objectiveTally.toJson(5f);
        assertEquals(0, objectives.getInt("count"));
        assertEquals(0.0, objectives.getDouble("playerSideShare"), 1e-4);
    }
}
