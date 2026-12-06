package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.BattleObjectiveAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefensiveCompactTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final float EPSILON = 1e-4f;
    private static final int PLAYER_SIDE = 0;
    private static final int ENEMY_SIDE = 1;

    private static BattleObjectiveAPI objective(int owner, float x) {
        BattleObjectiveAPI objective = mock(BattleObjectiveAPI.class);
        when(objective.getOwner()).thenReturn(owner);
        when(objective.getLocation()).thenReturn(new Vector2f(x, 0f));
        return objective;
    }

    private static CombatEngineAPI engine(BattleObjectiveAPI... objectives) {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        when(engine.getObjectives()).thenReturn(List.of(objectives));
        return engine;
    }

    private static ShipAPI ship(MutableStat hullDamageTaken, MutableStat armorDamageTaken, MutableStat shieldDamageTaken) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getOwner()).thenReturn(PLAYER_SIDE);
        when(ship.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(ship.getMutableStats().getHullDamageTakenMult()).thenReturn(hullDamageTaken);
        when(ship.getMutableStats().getArmorDamageTakenMult()).thenReturn(armorDamageTaken);
        when(ship.getMutableStats().getShieldDamageTakenMult()).thenReturn(shieldDamageTaken);
        return ship;
    }

    private static ShipAPI ship() {
        return ship(new MutableStat(1f), new MutableStat(1f), new MutableStat(1f));
    }

    @Test
    void onlyAnObjectiveHeldByTheShipsOwnSideWithinRangeCounts() {
        ShipAPI ship = ship();

        assertTrue(HeldObjective.isNearby(ship, engine(objective(PLAYER_SIDE, HeldObjective.RANGE))));
        assertFalse(HeldObjective.isNearby(ship, engine(objective(PLAYER_SIDE, HeldObjective.RANGE + 1f))));
        assertFalse(HeldObjective.isNearby(ship, engine(objective(ENEMY_SIDE, 100f))));
        assertTrue(HeldObjective.isNearby(ship, engine(objective(ENEMY_SIDE, 100f), objective(PLAYER_SIDE, 900f))));
        assertFalse(HeldObjective.isNearby(ship, engine()));
        assertFalse(HeldObjective.isNearby(ship, null));
    }

    @Test
    void theRangeBonusEffectExtendsTheRangeOfAHeldObjective() {
        ShipAPI ship = ship();
        StatBonus rangeBonusMod = new StatBonus();
        when(ship.getMutableStats().getDynamic().getMod(HeldObjective.RANGE_BONUS_KEY)).thenReturn(rangeBonusMod);
        when(ship.getMutableStats().getDynamic().getValue(HeldObjective.RANGE_BONUS_KEY, 0f))
                .thenAnswer(invocation -> rangeBonusMod.computeEffective(0f));
        float rangeBonus = 1000f;
        float extendedRange = HeldObjective.RANGE + rangeBonus;
        CombatEngineAPI farObjective = engine(objective(PLAYER_SIDE, extendedRange));

        assertFalse(HeldObjective.isNearby(ship, farObjective));

        DefenseSkillEffect.DAMAGE_TAKEN_NEAR_HELD_OBJECTIVE_RANGE_FLAT.apply(ship.getMutableStats(), "mod_id", rangeBonus);

        assertEquals(extendedRange, HeldObjective.range(ship), EPSILON);
        assertTrue(HeldObjective.isNearby(ship, farObjective));
        assertFalse(HeldObjective.isNearby(ship, engine(objective(PLAYER_SIDE, extendedRange + 1f))));
    }
}
