package exiledsector.ui.combat;

import com.fs.starfarer.api.combat.CombatUIAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.skills.skilleffect.aura.AuraVisuals;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.input.Keyboard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuraVisualsHotkeyPluginTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private final CombatUIAPI combatUI = mock(CombatUIAPI.class);
    private AuraVisualsHotkeyPlugin plugin;

    private static InputEventAPI keyDown(int keyCode) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isKeyDownEvent()).thenReturn(true);
        when(event.getEventValue()).thenReturn(keyCode);
        return event;
    }

    private void bindKey(int keyCode) {
        game.luna().set(AuraVisuals.TOGGLE_KEY_FIELD_ID, keyCode);
        AuraVisuals.reloadSettings();
    }

    @BeforeEach
    void setUp() {
        when(game.engine().getCombatUI()).thenReturn(combatUI);
        plugin = new AuraVisualsHotkeyPlugin();
        plugin.init(game.engine());
    }

    @Test
    void theBoundKeyHidesAuraVisualsAndConsumesThePress() {
        bindKey(Keyboard.KEY_J);
        InputEventAPI press = keyDown(Keyboard.KEY_J);

        plugin.advance(0.1f, List.of(press));

        verify(press).consume();
        verify(combatUI).addMessage(anyInt(), any(), any());
        assertTrue(AuraVisuals.toggleShown());
    }

    @Test
    void pressingTheKeyTwiceShowsThemAgain() {
        bindKey(Keyboard.KEY_J);

        plugin.advance(0.1f, List.of(keyDown(Keyboard.KEY_J)));
        plugin.advance(0.1f, List.of(keyDown(Keyboard.KEY_J)));

        verify(combatUI, times(2)).addMessage(anyInt(), any(), any());
        assertFalse(AuraVisuals.toggleShown());
    }

    @Test
    void otherKeysAndAnUnboundKeyLeaveTheVisualsAlone() {
        bindKey(Keyboard.KEY_J);
        InputEventAPI otherKey = keyDown(Keyboard.KEY_K);
        plugin.advance(0.1f, List.of(otherKey));
        bindKey(Keyboard.KEY_NONE);
        InputEventAPI unboundPress = keyDown(Keyboard.KEY_NONE);
        plugin.advance(0.1f, List.of(unboundPress));

        verify(otherKey, never()).consume();
        verify(unboundPress, never()).consume();
        assertFalse(AuraVisuals.toggleShown());
    }
}
