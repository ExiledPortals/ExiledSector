package exiledsector.skills.unlock;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockConditionOverridesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void defaultsToNotDisabledWhenNoSettingIsConfigured() {
        assertFalse(UnlockConditionOverrides.isDisabled(UnlockConditionType.BLUEPRINT));
        assertFalse(UnlockConditionOverrides.isDisabled(UnlockConditionType.CHARACTER_STAT));
        assertFalse(UnlockConditionOverrides.isDisabled(UnlockConditionType.MIN_SHIP_LEVEL));
        assertFalse(UnlockConditionOverrides.isDisabled(UnlockConditionType.MEMORY_FLAG));
    }

    @Test
    void readsEachConditionTypesOwnSettingIndependently() {
        game.luna()
                .set("exiledSector_disableBlueprintUnlock", true)
                .set("exiledSector_disableCharacterStatUnlock", false)
                .set("exiledSector_disableMemoryFlagUnlock", true);

        assertTrue(UnlockConditionOverrides.isDisabled(UnlockConditionType.BLUEPRINT));
        assertFalse(UnlockConditionOverrides.isDisabled(UnlockConditionType.CHARACTER_STAT));
        assertFalse(UnlockConditionOverrides.isDisabled(UnlockConditionType.MIN_SHIP_LEVEL));
        assertTrue(UnlockConditionOverrides.isDisabled(UnlockConditionType.MEMORY_FLAG));
    }
}
