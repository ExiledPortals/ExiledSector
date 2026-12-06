package exiledsector;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class LiveCombatTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void theEngineIsOnlyGivenOutWhileTheGameIsInCombat() {
        CombatEngineAPI engine = game.engine();
        assertNull(LiveCombat.engineOrNull());

        game.settings();
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        assertNull(LiveCombat.engineOrNull());

        game.global().when(Global::getCurrentState).thenReturn(GameState.COMBAT);
        assertSame(engine, LiveCombat.engineOrNull());
    }

    @Test
    void theClockReadsZeroWithoutAnEngine() {
        assertEquals(0f, LiveCombat.elapsedSeconds());

        game.combat().elapsed(12.5f);
        assertEquals(12.5f, LiveCombat.elapsedSeconds());
    }
}
