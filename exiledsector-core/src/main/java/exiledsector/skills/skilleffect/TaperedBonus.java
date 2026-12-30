package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;

public final class TaperedBonus {

    private final ScaledBonus.Tracker bonus;
    private final MutableShipStatsAPI stats;
    private final String modId;
    private final Countdown taper = new Countdown();

    public TaperedBonus(ScaledBonus bonus, MutableShipStatsAPI stats, String modId) {
        this.bonus = bonus.tracker();
        this.stats = stats;
        this.modId = modId;
    }

    /*
     * @sps tapered-bonus.start
     * @what Start or restart the countdown used to scale the bonus on subsequent updates.
     * @params taperSeconds - Duration in seconds to use for both the full and remaining taper time.
     * @sideEffects Resets the countdown without applying a modifier to the ship stats.
     */
    public void start(float taperSeconds) {
        taper.start(taperSeconds);
    }

    public void advance(float amount) {
        taper.advance(amount);
        bonus.apply(stats, modId, taper.share());
    }

    public void stop() {
        taper.stop();
        bonus.apply(stats, modId, 0f);
    }
}
