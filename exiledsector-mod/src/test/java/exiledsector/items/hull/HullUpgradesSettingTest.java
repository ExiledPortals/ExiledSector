package exiledsector.items.hull;

import exiledsector.items.drop.LevelGateSetting;
import exiledsector.items.subroutine.UniqueSubroutinesSetting;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HullUpgradesSettingTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private void configure(Integer hullUpgradesLevel, Integer uniqueSubroutinesLevel) {
        game.luna().set(HullUpgradesSetting.UNLOCK_LEVEL_FIELD_ID, hullUpgradesLevel).set(UniqueSubroutinesSetting.UNLOCK_LEVEL_FIELD_ID, uniqueSubroutinesLevel);
        HullUpgradesSetting.reloadSettings();
        UniqueSubroutinesSetting.reloadSettings();
    }

    @Test
    void hullItemsDropFromLevelOneAndUniqueSubroutinesFromLevelFifteenByDefault() {
        configure(null, null);

        assertEquals(1, HullUpgradesSetting.unlockLevel());
        assertEquals(15, UniqueSubroutinesSetting.unlockLevel());
    }

    @Test
    void readsEachLevelOnItsOwn() {
        configure(3, 9);

        assertEquals(3, HullUpgradesSetting.unlockLevel());
        assertEquals(9, UniqueSubroutinesSetting.unlockLevel());
    }

    @Test
    void keepsTheLevelsInsideThePlayerLevelRange() {
        configure(0, 99);

        assertEquals(LevelGateSetting.MIN_LEVEL, HullUpgradesSetting.unlockLevel());
        assertEquals(LevelGateSetting.MAX_LEVEL, UniqueSubroutinesSetting.unlockLevel());
    }
}
