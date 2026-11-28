package exiledsector;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class LiveCombatTest {

    @Test
    void theEngineIsOnlyGivenOutWhileTheGameIsInCombat() {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        try (MockedStatic<Global> global = mockStatic(Global.class)) {
            global.when(Global::getCombatEngine).thenReturn(engine);
            assertNull(LiveCombat.engineOrNull());

            global.when(Global::getSettings).thenReturn(mock(SettingsAPI.class));
            global.when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
            assertNull(LiveCombat.engineOrNull());

            global.when(Global::getCurrentState).thenReturn(GameState.COMBAT);
            assertSame(engine, LiveCombat.engineOrNull());
        }
    }

    @Test
    void theClockReadsZeroWithoutAnEngine() {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        when(engine.getTotalElapsedTime(false)).thenReturn(12.5f);
        try (MockedStatic<Global> global = mockStatic(Global.class)) {
            assertEquals(0f, LiveCombat.elapsedSeconds());

            global.when(Global::getCombatEngine).thenReturn(engine);
            assertEquals(12.5f, LiveCombat.elapsedSeconds());
        }
    }
}
