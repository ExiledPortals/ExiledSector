package exiledsector.items.drop;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HullItemDropSettingTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private void configure(Integer dropLevel) {
        game.luna().set(HullItemDropSetting.UNLOCK_LEVEL_FIELD_ID, dropLevel);
        HullItemDropSetting.reloadSettings();
    }

    @Test
    void hullItemsDropFromLevelOneByDefault() {
        configure(null);

        assertEquals(1, HullItemDropSetting.unlockLevel());
    }

    @Test
    void keepsTheLevelInsideThePlayerLevelRange() {
        configure(0);
        assertEquals(LevelGateSetting.MIN_LEVEL, HullItemDropSetting.unlockLevel());

        configure(99);
        assertEquals(LevelGateSetting.MAX_LEVEL, HullItemDropSetting.unlockLevel());
    }
}
