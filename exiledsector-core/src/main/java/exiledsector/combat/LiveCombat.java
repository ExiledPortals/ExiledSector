package exiledsector.combat;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;

public final class LiveCombat {

    private LiveCombat() {
    }

    public static CombatEngineAPI engineOrNull() {
        return Global.getSettings() == null || Global.getCurrentState() != GameState.COMBAT ? null : Global.getCombatEngine();
    }

    public static float elapsedSeconds() {
        CombatEngineAPI engine = Global.getCombatEngine();
        return engine == null ? 0f : engine.getTotalElapsedTime(false);
    }
}
