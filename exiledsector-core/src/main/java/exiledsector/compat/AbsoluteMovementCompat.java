package exiledsector.compat;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;

import java.util.List;

public final class AbsoluteMovementCompat extends BaseEveryFrameCombatPlugin {

    public static final String MOD_ID = "AbsoluteMovement";
    public static final List<String> TESTED_VERSIONS = List.of("1.1.0");
    public static final CompatTarget TARGET = new CompatTarget("Absolute Movement", List.of(MOD_ID), TESTED_VERSIONS,
            AbsoluteMovementCompat::missingFeatures);
    static final String MOVEMENT_PLUGIN_CLASS = "data.AbsoluteWASDCombatPlugin";
    static final ApiMember GET_PLUGINS = ApiMember.instanceMethod("com.fs.starfarer.api.combat.CombatEngineAPI", "getPlugins", "java.util.List");
    private static final OptionalApi ENGINE_PLUGINS = new OptionalApi(List.of(GET_PLUGINS), Logger.getLogger(AbsoluteMovementCompat.class),
            Level.WARN, ExiledSector.LOG_PREFIX + "Finding Absolute Movement's combat plugin failed, so it can steer the player ship while the AI flies it",
            OptionalApi.RuntimeFailure.DISABLE);
    private static final PrivateField<Object> ABSOLUTE_MODE = PrivateField.named(MOVEMENT_PLUGIN_CLASS, "absoluteMode", boolean.class,
            "Absolute Movement's mode switch is unreachable, so it can steer the player ship while the AI flies it");

    private CombatEngineAPI engine;
    private boolean searched;
    private Object movementPlugin;
    private boolean switchedOff;

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
        searched = false;
        movementPlugin = null;
        switchedOff = false;
    }

    @Override
    public void processInputPreCoreControls(float amount, List<InputEventAPI> events) {
        if (!searched) {
            searched = true;
            movementPlugin = TARGET.isEnabled() ? findMovementPlugin(engine) : null;
        }
        if (movementPlugin == null) {
            return;
        }
        if (aiFliesPlayerShip(engine.getPlayerShip())) {
            if (Boolean.TRUE.equals(ABSOLUTE_MODE.read(movementPlugin)) && ABSOLUTE_MODE.write(movementPlugin, false)) {
                switchedOff = true;
            }
        } else if (switchedOff) {
            switchedOff = false;
            ABSOLUTE_MODE.write(movementPlugin, true);
        }
    }

    static boolean aiFliesPlayerShip(ShipAPI playerShip) {
        return playerShip != null && playerShip.getShipAI() != null;
    }

    private static Object findMovementPlugin(CombatEngineAPI engine) {
        List<?> plugins = ENGINE_PLUGINS.call(api -> (List<?>) api.handle(GET_PLUGINS).invoke(engine), List.of());
        for (Object plugin : plugins) {
            if (plugin != null && MOVEMENT_PLUGIN_CLASS.equals(plugin.getClass().getName())) {
                return plugin;
            }
        }
        return null;
    }

    static List<String> missingFeatures() {
        if (ABSOLUTE_MODE.reachable()) {
            return List.of();
        }
        return List.of("its absolute movement switch (" + MOVEMENT_PLUGIN_CLASS + ".absoluteMode), which Exiled Sector turns off while the AI flies "
                + "the player ship, such as under a Star Chart's forced autopilot or Ram Pilot");
    }
}
