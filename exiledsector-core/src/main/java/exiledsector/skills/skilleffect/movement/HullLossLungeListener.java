package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.TimedBonus;

import java.util.function.Predicate;

import static exiledsector.skills.skilleffect.ScaledBonus.percent;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;

final class HullLossLungeListener extends ShipCombatListener implements AdvanceableListener {

    static final String SPEED_PERCENT_KEY = "exiledSector_hullLossLungeSpeedPercent";
    static final float HULL_LOSS_PERCENT = 10f;
    static final float BURST_SECONDS = 4f;
    static final float COOLDOWN_SECONDS = 10f;
    private static final String MOD_ID_PREFIX = "exiledSector_hullLossLungeSpeed_";
    private static final ScaledBonus SPEED_BURST = new ScaledBonus(
            percent(liveStat(MutableShipStatsAPI::getMaxSpeed), SPEED_PERCENT_KEY),
            percent(Maneuverability.target(), SPEED_PERCENT_KEY));

    private final TimedBonus speedBurst;
    private final Predicate<ShipAPI> mantleLunging;
    private float highestHullLevel = Float.NaN;
    private final Countdown cooldown = new Countdown();

    HullLossLungeListener(ShipAPI ownerShip) {
        this(ownerShip, MantleLunge::isLunging);
    }

    HullLossLungeListener(ShipAPI ownerShip, Predicate<ShipAPI> mantleLunging) {
        super(ownerShip, MOD_ID_PREFIX);
        this.mantleLunging = mantleLunging;
        speedBurst = new TimedBonus(SPEED_BURST, ownerShip.getMutableStats(), modId);
    }

    boolean bursting() {
        return speedBurst.isRunning();
    }

    @Override
    public void advance(float amount) {
        if (!ownerIsAliveNotHulk()) {
            speedBurst.stop();
            return;
        }
        speedBurst.advance(amount);
        if (cooldown.isRunning()) {
            cooldown.advance(amount);
            return;
        }
        float hullLevel = ownerShip.getHullLevel();
        highestHullLevel = Float.isNaN(highestHullLevel) ? hullLevel : Math.max(highestHullLevel, hullLevel);
        if (hullLevel <= highestHullLevel - HULL_LOSS_PERCENT / 100f && !mantleLunging.test(ownerShip)) {
            startBurst(hullLevel);
        }
    }

    private void startBurst(float hullLevel) {
        highestHullLevel = hullLevel;
        speedBurst.start(BURST_SECONDS);
        cooldown.start(COOLDOWN_SECONDS);
    }
}
