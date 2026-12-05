package exiledsector.skills.npc.level;

import exiledsector.ExiledSector;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcEliteTest {

    private static final float TOLERANCE = 0.0001f;

    private MockedStatic<LunaSettings> lunaSettingsMock;

    @BeforeEach
    void setUp() {
        lunaSettingsMock = Mockito.mockStatic(LunaSettings.class, invocation -> null);
    }

    @AfterEach
    void tearDown() {
        lunaSettingsMock.close();
    }

    @Test
    void theTreeSizeRangeMovesFromTheRegularRangeToTheEliteRangeWithTheShare() {
        assertEquals(new NpcTreeSize.PercentRange(80, 120), NpcElite.treeSizeRange(0f));
        assertEquals(new NpcTreeSize.PercentRange(95, 130), NpcElite.treeSizeRange(0.5f));
        assertEquals(new NpcTreeSize.PercentRange(110, 140), NpcElite.treeSizeRange(1f));
        assertEquals(new NpcTreeSize.PercentRange(110, 140), NpcElite.treeSizeRange(3f));
    }

    @Test
    void aSwappedEliteRangeIsPutInOrder() {
        lunaSettingsMock.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, NpcElite.TREE_SIZE_MIN_PERCENT_FIELD_ID)).thenReturn(200);
        lunaSettingsMock.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, NpcElite.TREE_SIZE_MAX_PERCENT_FIELD_ID)).thenReturn(150);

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
        lunaSettingsMock.when(() -> LunaSettings.getFloat(ExiledSector.MOD_ID, NpcElite.BONUS_MULTIPLIER_FIELD_ID)).thenReturn(0.5f);
        assertEquals(1f, NpcElite.configuredBonusMultiplier(), TOLERANCE);
    }
}
