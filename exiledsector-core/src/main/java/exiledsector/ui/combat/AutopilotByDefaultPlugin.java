package exiledsector.ui.combat;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.ModSettings;

import java.util.List;
import java.util.function.Predicate;

public class AutopilotByDefaultPlugin extends BaseEveryFrameCombatPlugin {

    public static final String FIELD_ID = "exiledSector_autopilotByDefault";
    public static final boolean DEFAULT_ENABLED = false;
    static final float SETTLE_SECONDS = 1f;

    private static volatile boolean enabled = DEFAULT_ENABLED;

    private final Predicate<CombatEngineAPI> autopilotSwitch;
    private CombatEngineAPI engine;
    private boolean active;
    private ShipAPI commandedShip;
    private float secondsInCommand;

    public AutopilotByDefaultPlugin() {
        this(PlayerAutopilot::turnOn);
    }

    AutopilotByDefaultPlugin(Predicate<CombatEngineAPI> autopilotSwitch) {
        this.autopilotSwitch = autopilotSwitch;
    }

    public static void reloadSettings() {
        enabled = ModSettings.booleanOr(FIELD_ID, DEFAULT_ENABLED);
    }

    public static void setEnabledForTests(boolean testEnabled) {
        enabled = testEnabled;
    }

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
        active = enabled && Global.getCurrentState() == GameState.COMBAT;
        commandedShip = null;
        secondsInCommand = 0f;
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (!active) {
            return;
        }
        ShipAPI playerShip = engine.getPlayerShip();
        if (playerShip != commandedShip) {
            commandedShip = playerShip;
            secondsInCommand = 0f;
        }
        if (secondsInCommand >= SETTLE_SECONDS) {
            return;
        }
        secondsInCommand += amount;
        if (PlayerAutopilot.needsAutopilot(playerShip)) {
            active = autopilotSwitch.test(engine);
        }
    }
}
