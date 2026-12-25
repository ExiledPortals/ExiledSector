package exiledsector.combat;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import exiledsector.testkit.TestStats;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.TaperedBonus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CountdownTest {

    private static final float EPSILON = 1e-6f;

    @Test
    void theShareFallsEvenlyFromFullToNothing() {
        Countdown countdown = new Countdown();
        countdown.start(4f);
        assertEquals(1f, countdown.share(), EPSILON);

        countdown.advance(2f);
        assertEquals(0.5f, countdown.share(), EPSILON);
        assertTrue(countdown.isRunning());

        countdown.advance(5f);
        assertEquals(0f, countdown.share(), EPSILON);
        assertFalse(countdown.isRunning());
    }

    @Test
    void anUnstartedOrStoppedCountdownHasNoShare() {
        Countdown countdown = new Countdown();
        assertEquals(0f, countdown.share(), EPSILON);

        countdown.start(3f);
        countdown.stop();

        assertEquals(0f, countdown.share(), EPSILON);
        assertFalse(countdown.isRunning());
    }

    @Test
    void startingAgainRestartsAtFull() {
        Countdown countdown = new Countdown();
        countdown.start(4f);
        countdown.advance(3f);

        countdown.start(2f);

        assertEquals(1f, countdown.share(), EPSILON);
        countdown.advance(1f);
        assertEquals(0.5f, countdown.share(), EPSILON);
    }

    @Test
    void advancingStopsAtZeroAndSaysHowLongItRan() {
        Countdown countdown = new Countdown();
        countdown.start(1f);

        assertEquals(0.4f, countdown.advance(0.4f), EPSILON);
        assertEquals(0.6f, countdown.secondsLeft(), EPSILON);
        assertEquals(0.6f, countdown.advance(2f), EPSILON);
        assertEquals(0f, countdown.secondsLeft(), EPSILON);
        assertEquals(0f, countdown.advance(2f), EPSILON);
    }

    @Test
    void aTaperedBonusAppliesItsShareEachAdvanceAndNothingOnceStopped() {
        MutableShipStatsAPI stats = TestStats.create();
        MutableStat timeMult = stats.getTimeMult();
        ScaledBonus bonus = new ScaledBonus(ScaledBonus.fixed(StatTarget.liveStat(MutableShipStatsAPI::getTimeMult), StatMode.PERCENT, 40f));
        TaperedBonus tapered = new TaperedBonus(bonus, stats, "taper");

        tapered.start(4f);
        tapered.advance(1f);
        assertEquals(1.3f, timeMult.getModifiedValue(), EPSILON);

        tapered.stop();
        assertEquals(1f, timeMult.getModifiedValue(), EPSILON);
    }
}
