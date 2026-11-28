package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ForcedPhase;
import exiledsector.skills.skilleffect.ShipCombatListener;

final class GrandEntranceListener extends ShipCombatListener implements AdvanceableListener {

    static final String SECONDS_KEY = "exiledSector_grandEntranceSeconds";
    static final String TOP_SPEED_KEY = "exiledSector_grandEntranceTopSpeed";
    private static final String MOD_ID = "exiledSector_grandEntrance";

    private boolean started;
    private boolean finished;
    private float realSecondsElapsed;

    GrandEntranceListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static float realSeconds(float shipSeconds, float shipTimeMult, float engineTimeMult) {
        float timeMult = shipTimeMult * engineTimeMult;
        return timeMult > 0f ? shipSeconds / timeMult : shipSeconds;
    }

    @Override
    public void advance(float amount) {
        if (finished) {
            return;
        }
        float seconds = magnitude(SECONDS_KEY);
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        if (!started) {
            started = true;
            if (seconds <= 0f || ownerShip.getParentStation() != null) {
                finished = true;
                return;
            }
            stats.getMaxSpeed().modifyFlat(MOD_ID, magnitude(TOP_SPEED_KEY));
        }
        CombatEngineAPI engine = Global.getCombatEngine();
        float engineTimeMult = engine == null ? 1f : engine.getTimeMult().getModifiedValue();
        realSecondsElapsed += realSeconds(amount, stats.getTimeMult().getModifiedValue(), engineTimeMult);
        if (realSecondsElapsed >= seconds || !ownerIsAliveNotHulk()) {
            finish(stats);
            return;
        }
        ForcedPhase.hold(ownerShip);
    }

    private void finish(MutableShipStatsAPI stats) {
        finished = true;
        stats.getMaxSpeed().unmodify(MOD_ID);
        ForcedPhase.release(ownerShip);
    }
}
