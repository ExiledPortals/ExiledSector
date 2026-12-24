package exiledsector.ui.combat;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.ApiMember;
import exiledsector.compat.OptionalApi;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;

import java.util.List;

public final class PlayerAutopilot {

    static final ApiMember SET_AUTOPILOT = ApiMember.instanceMethod("com.fs.starfarer.combat.CombatState", "setAutopilot", "void",
            ApiMember.BOOLEAN);
    private static final OptionalApi COMBAT_UI_API = new OptionalApi(List.of(SET_AUTOPILOT), Logger.getLogger(PlayerAutopilot.class),
            Level.ERROR, ExiledSector.LOG_PREFIX + "Turning on the player ship's autopilot failed; Exiled Sector stops turning it on until the game restarts",
            OptionalApi.RuntimeFailure.DISABLE);

    private PlayerAutopilot() {
    }

    public static boolean needsAutopilot(ShipAPI playerShip) {
        return playerShip != null && !playerShip.isShuttlePod() && !playerShip.isHulk() && playerShip.getShipAI() == null;
    }

    public static boolean turnOn(CombatEngineAPI engine) {
        return COMBAT_UI_API.call(api -> {
            api.handle(SET_AUTOPILOT).invoke(engine.getCombatUI(), true);
            return true;
        }, false);
    }
}
