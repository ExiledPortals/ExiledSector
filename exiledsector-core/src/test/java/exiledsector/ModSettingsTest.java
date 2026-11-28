package exiledsector;

import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ModSettingsTest {

    @Test
    void aPercentSettingIsClampedToZeroToOneHundredAndFallsBackWhenUnset() {
        try (MockedStatic<LunaSettings> luna = Mockito.mockStatic(LunaSettings.class)) {
            luna.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, "high")).thenReturn(150);
            luna.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, "low")).thenReturn(-5);
            luna.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, "inside")).thenReturn(40);
            luna.when(() -> LunaSettings.getInt(ExiledSector.MOD_ID, "unset")).thenReturn(null);

            assertEquals(100, ModSettings.percentOr("high", 50));
            assertEquals(0, ModSettings.percentOr("low", 50));
            assertEquals(40, ModSettings.percentOr("inside", 50));
            assertEquals(50, ModSettings.percentOr("unset", 50));
        }
    }

    @Test
    void anotherModsSettingFallsBackWhenLunaLibFailsToAnswer() {
        try (MockedStatic<LunaSettings> luna = Mockito.mockStatic(LunaSettings.class)) {
            luna.when(() -> LunaSettings.getBoolean("other", "broken")).thenThrow(new NoSuchMethodError("getBoolean"));
            luna.when(() -> LunaSettings.getString("other", "failing")).thenThrow(new IllegalStateException("not loaded"));

            assertFalse(ModSettings.otherModBooleanOr("other", "broken", false));
            assertEquals("fallback", ModSettings.otherModStringOr("other", "failing", "fallback"));
        }
    }
}
