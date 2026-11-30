package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

final class KillChainBuffListener implements AdvanceableListener {

    private static final String MOD_ID = "exiledSector_killChainBroadcast";
    private static final StatTarget RATE_OF_FIRE = WeaponStatFamily.RATE_OF_FIRE.target(WeaponScope.ALL);

    private final ShipAPI buffedShip;
    private final Countdown buffTimer = new Countdown();
    private float rateOfFirePercent;

    KillChainBuffListener(ShipAPI buffedShip) {
        this.buffedShip = buffedShip;
    }

    void refresh(float offeredRateOfFirePercent, float seconds) {
        rateOfFirePercent = buffTimer.isRunning() ? Math.max(rateOfFirePercent, offeredRateOfFirePercent) : offeredRateOfFirePercent;
        buffTimer.start(seconds);
        RATE_OF_FIRE.apply(buffedShip.getMutableStats(), MOD_ID, StatMode.PERCENT, rateOfFirePercent);
    }

    @Override
    public void advance(float amount) {
        if (!buffTimer.isRunning()) {
            return;
        }
        buffTimer.advance(amount);
        if (!buffTimer.isRunning()) {
            RATE_OF_FIRE.remove(buffedShip.getMutableStats(), MOD_ID);
            rateOfFirePercent = 0f;
        }
    }
}
