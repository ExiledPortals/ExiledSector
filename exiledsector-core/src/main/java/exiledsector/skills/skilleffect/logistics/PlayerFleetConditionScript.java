package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.skills.skilleffect.TickTimer;

public final class PlayerFleetConditionScript implements EveryFrameScript {

    static final float CHECK_SECONDS = 0.25f;

    private static boolean playerFleetSynced = true;

    private final TickTimer checkTimer = TickTimer.dueOnFirstAdvance(CHECK_SECONDS);
    private CampaignFleetAPI conditionedFleet;
    private boolean conditionedSlowMoving;
    private boolean conditionedHalfFueled;

    public static void markPlayerFleetSynced() {
        playerFleetSynced = true;
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }

    @Override
    public void advance(float amount) {
        if (!checkTimer.advance(amount)) {
            return;
        }
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet == null) {
            return;
        }
        boolean slowMoving = Misc.isSlowMoving(playerFleet);
        boolean halfFueled = FleetWideEffects.isHalfFueled(playerFleet);
        if (!playerFleetSynced && playerFleet == conditionedFleet && slowMoving == conditionedSlowMoving
                && halfFueled == conditionedHalfFueled) {
            return;
        }
        playerFleetSynced = false;
        conditionedFleet = playerFleet;
        conditionedSlowMoving = slowMoving;
        conditionedHalfFueled = halfFueled;
        FleetWideEffects.applyPlayerFleetConditions(playerFleet, slowMoving, halfFueled);
    }
}
