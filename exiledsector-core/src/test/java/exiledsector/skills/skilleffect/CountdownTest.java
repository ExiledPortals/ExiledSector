package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat timeMult = new MutableStat(1f);
        when(stats.getTimeMult()).thenReturn(timeMult);
        ScaledBonus bonus = new ScaledBonus(ScaledBonus.fixed(StatTarget.liveStat(MutableShipStatsAPI::getTimeMult), StatMode.PERCENT, 40f));
        TaperedBonus tapered = new TaperedBonus(bonus, stats, "taper");

        tapered.start(4f);
        tapered.advance(1f);
        assertEquals(1.3f, timeMult.getModifiedValue(), EPSILON);

        tapered.stop();
        assertEquals(1f, timeMult.getModifiedValue(), EPSILON);
    }
}
