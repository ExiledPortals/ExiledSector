package exiledsector.ui.combat;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AutopilotByDefaultPluginTest {

    private CombatEngineAPI engine;
    private int switchCalls;
    private Predicate<CombatEngineAPI> autopilotSwitch;

    @BeforeEach
    void setUp() {
        engine = mock(CombatEngineAPI.class);
        switchCalls = 0;
        autopilotSwitch = combatEngine -> {
            switchCalls++;
            return true;
        };
        AutopilotByDefaultPlugin.setEnabledForTests(true);
    }

    @AfterEach
    void tearDown() {
        AutopilotByDefaultPlugin.setEnabledForTests(AutopilotByDefaultPlugin.DEFAULT_ENABLED);
    }

    @Test
    void eachNewlyCommandedShipGetsTheAutopilotTurnedOnUntilItSettlesThenThePlayerMayTurnItOff() {
        ShipAPI flagship = mock(ShipAPI.class);
        when(engine.getPlayerShip()).thenReturn(flagship);
        AutopilotByDefaultPlugin plugin = initialised(GameState.COMBAT);

        plugin.advance(0f, List.of());
        plugin.advance(AutopilotByDefaultPlugin.SETTLE_SECONDS, List.of());
        plugin.advance(0.1f, List.of());
        assertEquals(2, switchCalls);

        ShipAPI transferredTo = mock(ShipAPI.class);
        when(engine.getPlayerShip()).thenReturn(transferredTo);
        plugin.advance(0.1f, List.of());
        assertEquals(3, switchCalls);
    }

    @Test
    void theSwitchedOffSettingAndTheTitleScreenLeaveThePlayerInControl() {
        when(engine.getPlayerShip()).thenReturn(mock(ShipAPI.class));

        initialised(GameState.TITLE).advance(0.1f, List.of());
        AutopilotByDefaultPlugin.setEnabledForTests(false);
        initialised(GameState.COMBAT).advance(0.1f, List.of());

        assertEquals(0, switchCalls);
    }

    private AutopilotByDefaultPlugin initialised(GameState state) {
        AutopilotByDefaultPlugin plugin = new AutopilotByDefaultPlugin(autopilotSwitch);
        try (MockedStatic<Global> globalMock = Mockito.mockStatic(Global.class)) {
            globalMock.when(Global::getCurrentState).thenReturn(state);
            plugin.init(engine);
        }
        return plugin;
    }
}
