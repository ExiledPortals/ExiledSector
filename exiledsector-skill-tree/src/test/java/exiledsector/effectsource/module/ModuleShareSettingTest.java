package exiledsector.effectsource.module;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModuleShareSettingTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private float shareFor(Integer setting) {
        game.luna().set(ModuleShareSetting.FIELD_ID, setting);
        return ModuleShareSetting.shareFor(false);
    }

    @Test
    void defaultsToTheFullBonusAndClampsToZeroThroughOneHundredPercent() {
        assertEquals(1f, shareFor(null), 1e-6f);
        assertEquals(0.3f, shareFor(30), 1e-6f);
        assertEquals(1f, shareFor(150), 1e-6f);
        assertEquals(0f, shareFor(-5), 1e-6f);
    }

    @Test
    void stationsUseTheirOwnShareThatDefaultsToTheFullBonus() {
        game.luna().set(ModuleShareSetting.FIELD_ID, 30);
        assertEquals(1f, ModuleShareSetting.shareFor(true), 1e-6f);
        assertEquals(0.3f, ModuleShareSetting.shareFor(false), 1e-6f);

        game.luna().set(ModuleShareSetting.STATION_FIELD_ID, 150);
        assertEquals(100, ModuleShareSetting.stationPercent());
        game.luna().set(ModuleShareSetting.STATION_FIELD_ID, 40);
        assertEquals(0.4f, ModuleShareSetting.shareFor(true), 1e-6f);
    }
}
