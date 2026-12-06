package exiledsector.ui.combat;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AutopilotByDefaultPluginTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private int switchCalls;
    private Predicate<CombatEngineAPI> autopilotSwitch;

    @BeforeEach
    void setUp() {
        switchCalls = 0;
        autopilotSwitch = combatEngine -> {
            switchCalls++;
            return true;
        };
        game.luna().set(AutopilotByDefaultPlugin.FIELD_ID, true);
        AutopilotByDefaultPlugin.reloadSettings();
    }

    @Test
    void eachNewlyCommandedShipGetsTheAutopilotTurnedOnUntilItSettlesThenThePlayerMayTurnItOff() {
        game.combat().playerShip(TestShip.create());
        AutopilotByDefaultPlugin plugin = initialised(GameState.COMBAT);

        plugin.advance(0f, List.of());
        plugin.advance(AutopilotByDefaultPlugin.SETTLE_SECONDS, List.of());
        plugin.advance(0.1f, List.of());
        assertEquals(2, switchCalls);

        game.combat().playerShip(TestShip.create());
        plugin.advance(0.1f, List.of());
        assertEquals(3, switchCalls);
    }

    @Test
    void theSwitchedOffSettingAndTheTitleScreenLeaveThePlayerInControl() {
        game.combat().playerShip(TestShip.create());

        initialised(GameState.TITLE).advance(0.1f, List.of());
        game.luna().set(AutopilotByDefaultPlugin.FIELD_ID, false);
        AutopilotByDefaultPlugin.reloadSettings();
        initialised(GameState.COMBAT).advance(0.1f, List.of());

        assertEquals(0, switchCalls);
    }

    private AutopilotByDefaultPlugin initialised(GameState state) {
        AutopilotByDefaultPlugin plugin = new AutopilotByDefaultPlugin(autopilotSwitch);
        game.global().when(Global::getCurrentState).thenReturn(state);
        plugin.init(game.engine());
        return plugin;
    }
}
