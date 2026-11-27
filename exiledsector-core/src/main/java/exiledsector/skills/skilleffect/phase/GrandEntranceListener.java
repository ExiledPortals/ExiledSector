package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ForcedPhase;
import exiledsector.skills.skilleffect.ShipCombatListener;

final class GrandEntranceListener extends ShipCombatListener implements AdvanceableListener {

    static final String SECONDS_KEY = "exiledSector_grandEntranceSeconds";
    static final float TOP_SPEED_FLAT = 200f;
    static final float TIMEFLOW_PERCENT = 100f;
    private static final String MOD_ID = "exiledSector_grandEntrance";

    private boolean started;
    private boolean finished;
    private float realSecondsElapsed;

    GrandEntranceListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static float realSeconds(float shipSeconds, float timeMult) {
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
            stats.getMaxSpeed().modifyFlat(MOD_ID, TOP_SPEED_FLAT);
            stats.getTimeMult().modifyPercent(MOD_ID, TIMEFLOW_PERCENT);
        }
        realSecondsElapsed += realSeconds(amount, stats.getTimeMult().getModifiedValue());
        if (realSecondsElapsed >= seconds || !ownerIsAliveNotHulk()) {
            finish(stats);
            return;
        }
        ForcedPhase.hold(ownerShip);
    }

    private void finish(MutableShipStatsAPI stats) {
        finished = true;
        stats.getMaxSpeed().unmodify(MOD_ID);
        stats.getTimeMult().unmodify(MOD_ID);
        ForcedPhase.release(ownerShip);
    }
}
