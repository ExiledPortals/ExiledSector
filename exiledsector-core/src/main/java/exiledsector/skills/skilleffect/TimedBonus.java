package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;

public final class TimedBonus {

    private final ScaledBonus.Tracker bonus;
    private final MutableShipStatsAPI stats;
    private final String modId;
    private final Countdown timer = new Countdown();

    public TimedBonus(ScaledBonus bonus, MutableShipStatsAPI stats, String modId) {
        this.bonus = bonus.tracker();
        this.stats = stats;
        this.modId = modId;
    }

    public void start(float seconds) {
        timer.start(seconds);
        bonus.apply(stats, modId, 1f);
    }

    public void advance(float amount) {
        if (!timer.isRunning()) {
            return;
        }
        timer.advance(amount);
        if (!timer.isRunning()) {
            bonus.apply(stats, modId, 0f);
        }
    }

    public void stop() {
        timer.stop();
        bonus.apply(stats, modId, 0f);
    }

    public boolean isRunning() {
        return timer.isRunning();
    }

    public float secondsLeft() {
        return timer.secondsLeft();
    }

    public float share() {
        return timer.share();
    }
}
