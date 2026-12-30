package exiledsector.compat;

import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import org.apache.log4j.Logger;

import java.util.List;

public final class AbsoluteMovementCompat extends BaseEveryFrameCombatPlugin {

    public static final String MOD_ID = "AbsoluteMovement";
    public static final List<String> TESTED_VERSIONS = List.of("1.1.0");
    public static final CompatTarget TARGET = new CompatTarget("Absolute Movement", List.of(MOD_ID), TESTED_VERSIONS,
            AbsoluteMovementCompat::missingFeatures);
    static final String MOVEMENT_PLUGIN_CLASS = "data.AbsoluteWASDCombatPlugin";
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

    /*
     * @sps absolute-movement.find-plugin
     * @what Locate the Absolute Movement plugin by its runtime class name without loading the optional mod.
     * @params engine - Combat engine supplying the current plugins, or null before initialization.
     * @returns The first matching instance, or null when the plugin or plugin list is unavailable.
     * @sideEffects Reads the engine's plugins and logs a warning if the lookup fails.
     */
    private static Object findMovementPlugin(CombatEngineAPI engine) {
        if (engine == null) {
            return null;
        }
        List<?> plugins;
        try {
            plugins = engine.getPlugins();
        } catch (RuntimeException e) {
            Logger.getLogger(AbsoluteMovementCompat.class).warn("[ExiledSector] Cannot check for Absolute Movement's combat plugin", e);
            return null;
        }
        if (plugins == null) {
            return null;
        }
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
