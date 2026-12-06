package exiledsector;

import exiledsector.testkit.TestGame;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ModSettingsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void aPercentSettingIsClampedToZeroToOneHundredAndFallsBackWhenUnset() {
        game.luna().set("high", 150).set("low", -5).set("inside", 40);

        assertEquals(100, ModSettings.percentOr("high", 50));
        assertEquals(0, ModSettings.percentOr("low", 50));
        assertEquals(40, ModSettings.percentOr("inside", 50));
        assertEquals(50, ModSettings.percentOr("unset", 50));
    }

    @Test
    void anotherModsSettingFallsBackWhenLunaLibFailsToAnswer() {
        game.luna().mock().when(() -> LunaSettings.getBoolean("other", "broken")).thenThrow(new NoSuchMethodError("getBoolean"));
        game.luna().mock().when(() -> LunaSettings.getString("other", "failing")).thenThrow(new IllegalStateException("not loaded"));

        assertFalse(ModSettings.otherModBooleanOr("other", "broken", false));
        assertEquals("fallback", ModSettings.otherModStringOr("other", "failing", "fallback"));
    }
}
