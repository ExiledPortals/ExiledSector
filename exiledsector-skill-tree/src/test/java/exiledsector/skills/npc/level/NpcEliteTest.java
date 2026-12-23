package exiledsector.skills.npc.level;

import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcEliteTest {

    private static final float TOLERANCE = 0.0001f;

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void theTreeSizeRangeMovesFromTheRegularRangeToTheEliteRangeWithTheShare() {
        NpcTreeSize.PercentRange regularRange = new NpcTreeSize.PercentRange(NpcTreeSize.DEFAULT_MIN_PERCENT, NpcTreeSize.DEFAULT_MAX_PERCENT);
        NpcTreeSize.PercentRange eliteRange = new NpcTreeSize.PercentRange(NpcElite.DEFAULT_TREE_SIZE_MIN_PERCENT, NpcElite.DEFAULT_TREE_SIZE_MAX_PERCENT);
        NpcTreeSize.PercentRange halfwayRange = new NpcTreeSize.PercentRange(Math.round((regularRange.min() + eliteRange.min()) / 2f),
                Math.round((regularRange.max() + eliteRange.max()) / 2f));

        assertEquals(regularRange, NpcElite.treeSizeRange(0f));
        assertEquals(halfwayRange, NpcElite.treeSizeRange(0.5f));
        assertEquals(eliteRange, NpcElite.treeSizeRange(1f));
        assertEquals(eliteRange, NpcElite.treeSizeRange(3f));
    }

    @Test
    void aSwappedEliteRangeIsPutInOrder() {
        game.luna().set(NpcElite.TREE_SIZE_MIN_PERCENT_FIELD_ID, 200).set(NpcElite.TREE_SIZE_MAX_PERCENT_FIELD_ID, 150);

        assertEquals(new NpcTreeSize.PercentRange(150, 200), NpcElite.treeSizeRange(1f));
    }

    @Test
    void theOtherShipChanceMovesFromTheRegularChanceToTheEliteChance() {
        float regularChance = NpcTreeConfig.DEFAULT_OTHER_SHIP_CHANCE_PERCENT / 100f;
        float eliteChance = NpcElite.DEFAULT_OTHER_SHIP_CHANCE_PERCENT / 100f;

        assertEquals(regularChance, NpcElite.otherShipChance(0f), TOLERANCE);
        assertEquals((regularChance + eliteChance) / 2f, NpcElite.otherShipChance(0.5f), TOLERANCE);
        assertEquals(eliteChance, NpcElite.otherShipChance(1f), TOLERANCE);
    }

    @Test
    void theNodeCapMovesFromTheRegularCapToTheBonusAboveYourNodeCapAndNeverDropsBelowTheRegularCap() {
        assertEquals(50, NpcElite.nodeCap(50, 59, 25, 0f));
        assertEquals(62, NpcElite.nodeCap(50, 59, 25, 0.5f));
        assertEquals(74, NpcElite.nodeCap(50, 59, 25, 1f));
        assertEquals(50, NpcElite.nodeCap(50, 30, 0, 1f));
        assertEquals(50, NpcElite.nodeCap(50, 0f));
        assertEquals(Math.round(ShipLevelConfig.maxAllocatedNodesBesidesRoot() * (1f + NpcElite.DEFAULT_NODE_CAP_BONUS_PERCENT / 100f)),
                NpcElite.nodeCap(50, 1f));
    }

    @Test
    void theBonusMultiplierMovesFromOneToTheEliteMultiplierAndNeverDropsBelowOne() {
        float eliteMultiplier = 1.4f;

        assertEquals(1f, NpcElite.bonusMultiplier(0f, eliteMultiplier), TOLERANCE);
        assertEquals((1f + eliteMultiplier) / 2f, NpcElite.bonusMultiplier(0.5f, eliteMultiplier), TOLERANCE);
        assertEquals(eliteMultiplier, NpcElite.bonusMultiplier(1f, eliteMultiplier), TOLERANCE);
        assertEquals(NpcElite.DEFAULT_BONUS_MULTIPLIER, NpcElite.configuredBonusMultiplier(), TOLERANCE);
        game.luna().set(NpcElite.BONUS_MULTIPLIER_FIELD_ID, 0.5f);
        assertEquals(1f, NpcElite.configuredBonusMultiplier(), TOLERANCE);
    }

    @Test
    void aChartBossTreeGrowsFromTheChartRollTowardTheEliteTreeSizeAndNeverShrinks() {
        game.luna().set(NpcElite.TREE_SIZE_MIN_PERCENT_FIELD_ID, 150).set(NpcElite.TREE_SIZE_MAX_PERCENT_FIELD_ID, 150);
        Random random = new Random(3L);

        assertEquals(40, NpcElite.chartNodeCount(40, 0f, 100, random));
        assertEquals(60, NpcElite.chartNodeCount(40, 1f, 100, random));
        assertEquals(50, NpcElite.chartNodeCount(40, 0.5f, 100, random));
        assertEquals(55, NpcElite.chartNodeCount(40, 1f, 55, random));
        assertEquals(40, NpcElite.chartNodeCount(40, 1f, 30, random));
    }
}
