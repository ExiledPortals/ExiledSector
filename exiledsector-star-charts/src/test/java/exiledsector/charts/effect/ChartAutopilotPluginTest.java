package exiledsector.charts.effect;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartAutopilotPluginTest {

    private static final int TOGGLE_KEY = 44;
    private static final int OTHER_KEY = 17;

    @RegisterExtension
    final TestGame game = new TestGame();

    private CombatEngineAPI engine;
    private SettingsAPI settings;

    @BeforeEach
    void setUp() {
        engine = mock(CombatEngineAPI.class);
        when(engine.isInCampaign()).thenReturn(true);
        settings = game.settings();
        when(settings.getBoolean(ChartAutopilotPlugin.TURN_OFF_SETTING)).thenReturn(true);
        when(settings.getControlStringForEnumName(ChartAutopilotPlugin.TOGGLE_CONTROL)).thenReturn("Z");
        when(settings.getCodeFor("Z")).thenReturn(TOGGLE_KEY);
    }

    @Test
    void aForcedAutopilotChartSwallowsTheToggleKeyAndStopsManualControlTurningItOffUntilTheNextBattle() {
        forceAutopilot(true);
        ChartAutopilotPlugin plugin = initialised();
        InputEventAPI toggle = keyDown(TOGGLE_KEY);
        InputEventAPI other = keyDown(OTHER_KEY);

        plugin.processInputPreCoreControls(0f, List.of(toggle, other));

        verify(settings).setBoolean(ChartAutopilotPlugin.TURN_OFF_SETTING, false);
        verify(toggle).consume();
        verify(other, never()).consume();

        forceAutopilot(false);
        initialised();
        initialised();
        verify(settings, times(1)).setBoolean(ChartAutopilotPlugin.TURN_OFF_SETTING, true);
    }

    @Test
    void battlesOutsideAForcedChartLeaveThePlayerInControl() {
        ChartAutopilotPlugin outside = initialised();
        InputEventAPI toggle = keyDown(TOGGLE_KEY);
        outside.processInputPreCoreControls(0f, List.of(toggle));
        outside.advance(0f, List.of());

        verify(toggle, never()).consume();
        verify(engine, never()).getPlayerShip();
        verify(settings, never()).setBoolean(ChartAutopilotPlugin.TURN_OFF_SETTING, false);
    }

    @Test
    void anUnreadableToggleBindingSwallowsNoKey() {
        when(settings.getCodeFor("Z")).thenThrow(new IllegalArgumentException("unknown key"));
        assertEquals(ChartAutopilotPlugin.NO_KEY, ChartAutopilotPlugin.toggleKeyCode(settings));
    }

    private static void forceAutopilot(boolean forced) {
        ChartPlayerModifiers.setBattleRules(new ChartBattleRules(0, false, forced, 0f, 0f, 0f));
    }

    private ChartAutopilotPlugin initialised() {
        ChartAutopilotPlugin plugin = new ChartAutopilotPlugin();
        plugin.init(engine);
        return plugin;
    }

    private static InputEventAPI keyDown(int key) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isKeyDownEvent()).thenReturn(true);
        when(event.getEventValue()).thenReturn(key);
        return event;
    }
}
