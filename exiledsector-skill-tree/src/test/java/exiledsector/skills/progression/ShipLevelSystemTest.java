package exiledsector.skills.progression;

import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipLevelSystemTest {

    private static final float XP_BASE = 100f;
    private static final float XP_GROWTH = 2f;
    private static final int NO_GROWTH_CUTOFF = 50;
    private static final int OP_COST_PER_NODE = 3;

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipLevelSystem.LevelCurve curve(int growthCutoffLevel, int maxLevel) {
        return new ShipLevelSystem.LevelCurve(XP_BASE, XP_GROWTH, growthCutoffLevel, 0f, 1, maxLevel);
    }

    private static SkillNode node(String id) {
        return TestTrees.unregistered(id, TestTrees.type(id, id, SkillTier.SMALL).build());
    }

    @Test
    void aNonFiniteXpAwardIsIgnoredSoItCannotCorruptTheShipsLevel() {
        ShipSkillData data = new ShipSkillData();
        data.addXp(10f);

        ShipLevelSystem.awardXp(data, Float.NaN, curve(NO_GROWTH_CUTOFF, 50), List.of());
        ShipLevelSystem.awardXp(data, Float.POSITIVE_INFINITY, curve(NO_GROWTH_CUTOFF, 50), List.of());

        assertEquals(0, data.getLevel());
        assertEquals(10f, data.getXp());
    }

    @Test
    void awardXpAtTheThresholdLevelsUpAndConvertsTheMostRecentAllocationToFree() {
        ShipSkillData data = new ShipSkillData();
        SkillNode a = node("a");
        ShipTrees.allocate(data, a, OP_COST_PER_NODE);

        ShipLevelSystem.awardXp(data, XP_BASE, curve(NO_GROWTH_CUTOFF, 50), List.of(a));

        assertEquals(1, data.getLevel());
        assertEquals(0f, data.getXp());
        assertTrue(data.isFreeNode("a"));
        assertEquals(0, ShipTrees.getSpentOp(data, OP_COST_PER_NODE));
    }

    @Test
    void awardXpCanTriggerMultipleLevelUpsFromASingleAward() {
        ShipSkillData data = new ShipSkillData();
        SkillNode a = node("a");
        SkillNode b = node("b");
        ShipTrees.allocate(data, a, OP_COST_PER_NODE);
        ShipTrees.allocate(data, b, OP_COST_PER_NODE);

        ShipLevelSystem.awardXp(data, 300f, curve(NO_GROWTH_CUTOFF, 50), List.of(a, b));

        assertEquals(2, data.getLevel());
        assertEquals(0f, data.getXp());
        assertTrue(data.isFreeNode("a"));
        assertTrue(data.isFreeNode("b"));
    }

    @Test
    void awardXpDoesNotLevelPastTheConfiguredMaxLevel() {
        ShipSkillData data = new ShipSkillData();

        ShipLevelSystem.awardXp(data, 100000f, curve(NO_GROWTH_CUTOFF, 2), List.of());

        assertEquals(2, data.getLevel());
    }

    @Test
    void raisingToALevelGrantsEachLevelUpWithoutTouchingXp() {
        SkillNode paid = node("paid");
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, paid, OP_COST_PER_NODE);
        data.addXp(12f);

        assertTrue(ShipLevelSystem.raiseToLevel(data, 3, List.of(paid)));

        assertEquals(3, data.getLevel());
        assertTrue(data.isFreeNode("paid"));
        assertEquals(2, data.getBankedFreeAllocations());
        assertEquals(12f, data.getXp());
        assertFalse(ShipLevelSystem.raiseToLevel(data, 3, List.of(paid)));
        assertFalse(ShipLevelSystem.raiseToLevel(data, 1, List.of(paid)));
        assertEquals(3, data.getLevel());
    }
}
