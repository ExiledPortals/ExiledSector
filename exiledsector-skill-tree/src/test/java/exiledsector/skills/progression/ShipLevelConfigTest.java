package exiledsector.skills.progression;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShipLevelConfigTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void fallsBackToTheDocumentedDefaultsWhenNoSettingIsConfigured() {
        assertEquals(ShipLevelConfig.DEFAULT_MAX_LEVEL, ShipLevelConfig.maxLevel());
        assertEquals(ShipLevelConfig.DEFAULT_XP_BASE, ShipLevelConfig.xpBase());
        assertEquals(1.13f, ShipLevelConfig.xpGrowth(), 1e-6f);
        assertEquals(ShipLevelConfig.DEFAULT_XP_GROWTH_CUTOFF_LEVEL, ShipLevelConfig.xpGrowthCutoffLevel());
        assertEquals(35, ShipLevelConfig.xpGrowthRampStartLevel());
        assertEquals(0.0075f, ShipLevelConfig.xpGrowthRamp(), 1e-6f);
        assertEquals(0f, ShipLevelConfig.xpDifficultyStrength());
        assertEquals(ShipLevelConfig.DEFAULT_XP_PER_DEPLOYMENT_POINT, ShipLevelConfig.xpPerDeploymentPoint());
        assertEquals(ShipLevelConfig.DEFAULT_XP_LOSS_MULTIPLIER, ShipLevelConfig.xpLossMultiplier());
        assertEquals(ShipLevelConfig.DEFAULT_XP_DIFFICULTY_STRENGTH, ShipLevelConfig.xpDifficultyStrength());
        assertEquals(ShipLevelConfig.DEFAULT_XP_DIFFICULTY_MAX_MULTIPLIER, ShipLevelConfig.xpDifficultyMaxMultiplier());
        assertEquals(ShipLevelConfig.DEFAULT_MAX_ALLOCATED_NODES, ShipLevelConfig.maxAllocatedNodes());
        assertEquals(0.1f, ShipLevelConfig.catchUpPerLevel(), 1e-6f);
    }

    @Test
    void usesTheConfiguredLunaLibSettingWhenPresent() {
        game.luna()
                .set(ShipLevelConfig.MAX_LEVEL_FIELD_ID, 80)
                .set(ShipLevelConfig.XP_GROWTH_PERCENT_FIELD_ID, 50)
                .set(ShipLevelConfig.XP_GROWTH_CUTOFF_LEVEL_FIELD_ID, 30)
                .set(ShipLevelConfig.XP_GROWTH_RAMP_START_LEVEL_FIELD_ID, 20)
                .set(ShipLevelConfig.XP_GROWTH_RAMP_PERCENT_FIELD_ID, 2f)
                .set(ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID, 30)
                .set(ShipLevelConfig.CATCH_UP_PERCENT_PER_LEVEL_FIELD_ID, 25)
                .set(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, 0.5f)
                .set(ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID, 3f);

        assertEquals(80, ShipLevelConfig.maxLevel());
        assertEquals(1.5f, ShipLevelConfig.xpGrowth());
        assertEquals(30, ShipLevelConfig.xpGrowthCutoffLevel());
        assertEquals(20, ShipLevelConfig.xpGrowthRampStartLevel());
        assertEquals(0.02f, ShipLevelConfig.xpGrowthRamp(), 1e-6f);
        assertEquals(30, ShipLevelConfig.maxAllocatedNodes());
        assertEquals(0.25f, ShipLevelConfig.catchUpPerLevel(), 1e-6f);
        assertEquals(0.5f, ShipLevelConfig.xpDifficultyStrength());
        assertEquals(3f, ShipLevelConfig.xpDifficultyMaxMultiplier());
    }
}
