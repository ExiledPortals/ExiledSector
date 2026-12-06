package exiledsector.skills.npc.level;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcEliteTest {

    private static final float TOLERANCE = 0.0001f;

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void theTreeSizeRangeMovesFromTheRegularRangeToTheEliteRangeWithTheShare() {
        assertEquals(new NpcTreeSize.PercentRange(80, 120), NpcElite.treeSizeRange(0f));
        assertEquals(new NpcTreeSize.PercentRange(95, 130), NpcElite.treeSizeRange(0.5f));
        assertEquals(new NpcTreeSize.PercentRange(110, 140), NpcElite.treeSizeRange(1f));
        assertEquals(new NpcTreeSize.PercentRange(110, 140), NpcElite.treeSizeRange(3f));
    }

    @Test
    void aSwappedEliteRangeIsPutInOrder() {
        game.luna().set(NpcElite.TREE_SIZE_MIN_PERCENT_FIELD_ID, 200).set(NpcElite.TREE_SIZE_MAX_PERCENT_FIELD_ID, 150);

        assertEquals(new NpcTreeSize.PercentRange(150, 200), NpcElite.treeSizeRange(1f));
    }

    @Test
    void theOtherShipChanceMovesFromTheRegularChanceToTheEliteChance() {
        assertEquals(0.3f, NpcElite.otherShipChance(0f), TOLERANCE);
        assertEquals(0.65f, NpcElite.otherShipChance(0.5f), TOLERANCE);
        assertEquals(1f, NpcElite.otherShipChance(1f), TOLERANCE);
    }

    @Test
    void theBonusMultiplierMovesFromOneToTheEliteMultiplierAndNeverDropsBelowOne() {
        assertEquals(1f, NpcElite.bonusMultiplier(0f, 1.3f), TOLERANCE);
        assertEquals(1.15f, NpcElite.bonusMultiplier(0.5f, 1.3f), TOLERANCE);
        assertEquals(1.3f, NpcElite.bonusMultiplier(1f, 1.3f), TOLERANCE);
        assertEquals(1.3f, NpcElite.configuredBonusMultiplier(), TOLERANCE);
        game.luna().set(NpcElite.BONUS_MULTIPLIER_FIELD_ID, 0.5f);
        assertEquals(1f, NpcElite.configuredBonusMultiplier(), TOLERANCE);
    }
}
