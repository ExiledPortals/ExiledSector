package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TimedBonusTest {

    private static final String MOD_ID = "exiledSector_test";
    private static final ScaledBonus BONUS = new ScaledBonus(
            ScaledBonus.fixed(StatTarget.liveStat(MutableShipStatsAPI::getMaxSpeed), StatMode.PERCENT, 20f));

    private MutableStat maxSpeed;
    private TimedBonus timedBonus;

    @BeforeEach
    void setUp() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        maxSpeed = mock(MutableStat.class);
        when(stats.getMaxSpeed()).thenReturn(maxSpeed);
        timedBonus = new TimedBonus(BONUS, stats, MOD_ID);
    }

    @Test
    void startingAppliesTheBonusOnceForItsDuration() {
        timedBonus.start(3f);
        timedBonus.start(3f);

        assertTrue(timedBonus.isRunning());
        assertEquals(1f, timedBonus.share(), 0.0001f);
        verify(maxSpeed, times(1)).modifyPercent(MOD_ID, 20f);
    }

    @Test
    void theBonusComesOffWhenItsTimeRunsOut() {
        timedBonus.start(3f);

        timedBonus.advance(2f);
        verify(maxSpeed, never()).unmodify(anyString());
        assertEquals(1f / 3f, timedBonus.share(), 0.0001f);

        timedBonus.advance(2f);
        assertFalse(timedBonus.isRunning());
        verify(maxSpeed).unmodify(MOD_ID);
    }

    @Test
    void stoppingRemovesTheBonusAtOnce() {
        timedBonus.start(3f);

        timedBonus.stop();

        assertFalse(timedBonus.isRunning());
        verify(maxSpeed).unmodify(MOD_ID);
    }

    @Test
    void advancingWhileIdleTouchesNothing() {
        timedBonus.advance(1f);

        verify(maxSpeed, never()).modifyPercent(anyString(), anyFloat());
        verify(maxSpeed, never()).unmodify(anyString());
    }
}
