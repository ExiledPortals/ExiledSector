package exiledsector.skills.progression;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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
    void difficultyOnlyEverAddsXpByTheBonusAboveOneTimesTheStrengthUpToTheCap() {
        assertEquals(1f, ShipLevelSystem.difficultyMultiplier(0.5f, 1f, 6f));
        assertEquals(2.5f, ShipLevelSystem.difficultyMultiplier(2.5f, 1f, 6f));
        assertEquals(2f, ShipLevelSystem.difficultyMultiplier(3f, 0.5f, 6f));
        assertEquals(2f, ShipLevelSystem.difficultyMultiplier(4f, 1f, 2f));
        assertEquals(1f, ShipLevelSystem.difficultyMultiplier(4f, 0f, 6f));
    }

    @Test
    void xpToReachNextLevelGrowsExponentiallyWithLevel() {
        assertEquals(100f, curve(NO_GROWTH_CUTOFF, 50).xpToReachNextLevel(0));
        assertEquals(200f, curve(NO_GROWTH_CUTOFF, 50).xpToReachNextLevel(1));
        assertEquals(400f, curve(NO_GROWTH_CUTOFF, 50).xpToReachNextLevel(2));
    }

    @Test
    void xpToReachNextLevelLocksToTheCutoffTransitionCostFromThatLevelOnward() {
        assertEquals(400f, curve(3, 50).xpToReachNextLevel(2));
        assertEquals(400f, curve(3, 50).xpToReachNextLevel(3));
        assertEquals(400f, curve(3, 50).xpToReachNextLevel(10));
    }

    @Test
    void aCutoffOfZeroKeepsTheXpGrowingAtEveryLevel() {
        assertEquals(100f, curve(0, 50).xpToReachNextLevel(0));
        assertEquals(102400f, curve(0, 50).xpToReachNextLevel(10));
    }

    @Test
    void xpToReachNextLevelBeforeTheCutoffIsUnaffected() {
        assertEquals(100f, curve(3, 50).xpToReachNextLevel(0));
        assertEquals(200f, curve(3, 50).xpToReachNextLevel(1));
    }

    @Test
    void theGrowthRampAddsOneStepToTheGrowthAtTheStartLevelAndAnotherAtEachLevelAfter() {
        ShipLevelSystem.LevelCurve rampedCurve = new ShipLevelSystem.LevelCurve(100f, 1.1f, 0, 0.05f, 3, 50);

        assertEquals(121f, rampedCurve.xpToReachNextLevel(2), 0.01f);
        assertEquals(121f * 1.15f, rampedCurve.xpToReachNextLevel(3), 0.01f);
        assertEquals(121f * 1.15f * 1.2f, rampedCurve.xpToReachNextLevel(4), 0.01f);
    }

    @Test
    void theGrowthCutoffAlsoFreezesARampedCurve() {
        ShipLevelSystem.LevelCurve rampedCurve = new ShipLevelSystem.LevelCurve(100f, 1.1f, 5, 0.05f, 3, 50);

        assertEquals(rampedCurve.xpToReachNextLevel(4), rampedCurve.xpToReachNextLevel(12));
    }

    @Test
    void theDefaultCurveGrowsSteadilyUntilTheRampThenEachLevelOutgrowsTheOneBefore() {
        float defaultGrowth = 1f + ShipLevelConfig.DEFAULT_XP_GROWTH_PERCENT / 100f;
        ShipLevelSystem.LevelCurve defaultCurve = new ShipLevelSystem.LevelCurve(ShipLevelConfig.DEFAULT_XP_BASE,
                defaultGrowth, ShipLevelConfig.DEFAULT_XP_GROWTH_CUTOFF_LEVEL,
                ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_PERCENT / 100f, ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_START_LEVEL,
                ShipLevelConfig.DEFAULT_MAX_LEVEL);
        int rampStart = ShipLevelConfig.DEFAULT_XP_GROWTH_RAMP_START_LEVEL;

        for (int level = 1; level < rampStart; level++) {
            assertEquals(defaultGrowth, defaultCurve.xpToReachNextLevel(level) / defaultCurve.xpToReachNextLevel(level - 1), 1e-4f);
        }
        float previousGrowth = defaultGrowth;
        for (int level = rampStart; level < ShipLevelConfig.DEFAULT_MAX_LEVEL; level++) {
            float growth = defaultCurve.xpToReachNextLevel(level) / defaultCurve.xpToReachNextLevel(level - 1);
            assertTrue(growth > previousGrowth, "level " + level);
            previousGrowth = growth;
        }
    }

    @Test
    void aNonFiniteDifficultyInputFallsBackToNoBonus() {
        assertEquals(1f, ShipLevelSystem.difficultyMultiplier(Float.NaN, 1f, 6f));
        assertEquals(1f, ShipLevelSystem.difficultyMultiplier(0.5f, Float.POSITIVE_INFINITY, 6f));
        assertEquals(1f, ShipLevelSystem.difficultyMultiplier(3f, 1f, Float.NaN));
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
    void awardXpBelowTheThresholdOnlyAccumulatesXpWithoutLevelingUp() {
        ShipSkillData data = new ShipSkillData();

        ShipLevelSystem.awardXp(data, 50f, curve(NO_GROWTH_CUTOFF, 50), List.of());

        assertEquals(0, data.getLevel());
        assertEquals(50f, data.getXp());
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
    void awardXpBanksACreditWhenNothingIsEligibleToConvert() {
        ShipSkillData data = new ShipSkillData();

        ShipLevelSystem.awardXp(data, XP_BASE, curve(NO_GROWTH_CUTOFF, 50), List.of());

        assertEquals(1, data.getLevel());
        assertEquals(1, data.getBankedFreeAllocations());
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
    void awardXpUsesTheFlatCutoffCostPastTheCutoffLevel() {
        ShipSkillData data = new ShipSkillData();

        ShipLevelSystem.awardXp(data, 100f + 200f + 400f, curve(3, 50), List.of());
        assertEquals(3, data.getLevel());
        assertEquals(0f, data.getXp());

        ShipLevelSystem.awardXp(data, 400f, curve(3, 50), List.of());
        assertEquals(4, data.getLevel());
        assertEquals(0f, data.getXp());
    }

    @Test
    void awardXpDoesNotLevelPastTheConfiguredMaxLevel() {
        ShipSkillData data = new ShipSkillData();

        ShipLevelSystem.awardXp(data, 100000f, curve(NO_GROWTH_CUTOFF, 2), List.of());

        assertEquals(2, data.getLevel());
    }

    @Test
    void awardXpDoesNothingWhenAlreadyAtMaxLevel() {
        ShipSkillData data = new ShipSkillData();
        ShipLevelSystem.awardXp(data, XP_BASE, curve(NO_GROWTH_CUTOFF, 1), List.of());
        assertEquals(1, data.getLevel());
        assertEquals(0f, data.getXp());

        ShipLevelSystem.awardXp(data, 50f, curve(NO_GROWTH_CUTOFF, 1), List.of());

        assertEquals(1, data.getLevel());
        assertEquals(0f, data.getXp());
    }

    @Test
    void awardXpToFleetAwardsXpToEveryMember() {
        game.sector();

        ShipLevelSystem.awardXpToFleet(TestFleet.of(member("ship-a"), member("ship-b")), 40f);

        assertEquals(40f, ShipSkillDataManager.get("ship-a").getXp());
        assertEquals(40f, ShipSkillDataManager.get("ship-b").getXp());
    }

    @Test
    void awardXpToMemberAwardsXpToThatShipOnly() {
        game.sector();

        ShipLevelSystem.awardXpToMember(member("ship-a"), 40f);

        assertEquals(40f, ShipSkillDataManager.get("ship-a").getXp());
        assertEquals(0f, ShipSkillDataManager.get("ship-b").getXp());
    }

    @Test
    void awardXpToFleetDoesNothingWhenFleetIsNull() {
        assertDoesNotThrow(() -> ShipLevelSystem.awardXpToFleet(null, 40f));
    }

    @Test
    void shipsBelowTheFleetsHighestLevelShipEarnCatchUpXp() {
        game.sector();
        ShipLevelSystem.raiseToLevel(ShipSkillDataManager.get("veteran"), 20, List.of());
        ShipLevelSystem.raiseToLevel(ShipSkillDataManager.get("middling"), 15, List.of());

        float highest = ShipLevelSystem.awardXpToFleet(TestFleet.of(member("veteran"), member("middling"), member("fresh")), 10f);

        assertEquals(10f, ShipSkillDataManager.get("veteran").getXp(), 0.001f);
        assertEquals(15f, ShipSkillDataManager.get("middling").getXp(), 0.001f);
        assertEquals(30f, ShipSkillDataManager.get("fresh").getXp(), 0.001f);
        assertEquals(3f, highest, 0.001f);
    }

    @Test
    void aShipAboveTheMaxLevelSetsTheCatchUpAsIfItWereAtTheMax() {
        game.sector();
        ShipSkillData overLevelled = ShipSkillDataManager.get("captured");
        for (int level = 0; level < ShipLevelConfig.DEFAULT_MAX_LEVEL + 9; level++) {
            overLevelled.incrementLevel();
        }
        ShipLevelSystem.raiseToLevel(ShipSkillDataManager.get("middling"), ShipLevelConfig.DEFAULT_MAX_LEVEL - 5, List.of());

        ShipLevelSystem.awardXpToFleet(TestFleet.of(member("captured"), member("middling")), 10f);

        assertEquals(15f, ShipSkillDataManager.get("middling").getXp(), 0.001f);
    }

    @Test
    void catchUpGrowsPerLevelBehindUpToItsCap() {
        assertEquals(1f, ShipLevelSystem.catchUpMultiplier(0, 0.1f, 4f));
        assertEquals(1f, ShipLevelSystem.catchUpMultiplier(-5, 0.1f, 4f));
        assertEquals(2f, ShipLevelSystem.catchUpMultiplier(10, 0.1f, 4f), 0.0001f);
        assertEquals(4f, ShipLevelSystem.catchUpMultiplier(45, 0.1f, 4f));
        assertEquals(1f, ShipLevelSystem.catchUpMultiplier(10, 0f, 4f));
        assertEquals(1f, ShipLevelSystem.catchUpMultiplier(10, -1f, 4f));
        assertEquals(1f, ShipLevelSystem.catchUpMultiplier(10, Float.NaN, 4f));
        assertEquals(1f, ShipLevelSystem.catchUpMultiplier(10, 0.1f, 0.5f));
    }

    @Test
    void theLevelFloorIsAPercentageOfThePlayersLevelCappedAtTheMaxLevel() {
        assertEquals(15, ShipLevelSystem.levelFloor(15, 100, 50));
        assertEquals(7, ShipLevelSystem.levelFloor(15, 50, 50));
        assertEquals(0, ShipLevelSystem.levelFloor(15, 0, 50));
        assertEquals(15, ShipLevelSystem.levelFloor(15, 250, 50));
        assertEquals(0, ShipLevelSystem.levelFloor(15, -10, 50));
        assertEquals(10, ShipLevelSystem.levelFloor(15, 100, 10));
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

    private static FleetMemberAPI member(String id) {
        return TestMember.member(id).hullSize(HullSize.FRIGATE).build();
    }
}
