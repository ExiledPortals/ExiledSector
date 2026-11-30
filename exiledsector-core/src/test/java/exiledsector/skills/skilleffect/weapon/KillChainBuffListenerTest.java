package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KillChainBuffListenerTest {

    private final MutableStat ballisticRateOfFire = new MutableStat(1f);
    private final KillChainBuffListener buff;

    KillChainBuffListenerTest() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        when(stats.getBallisticRoFMult()).thenReturn(ballisticRateOfFire);
        when(stats.getMissileRoFMult()).thenReturn(new MutableStat(1f));
        when(stats.getEnergyRoFMult()).thenReturn(new MutableStat(1f));
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getMutableStats()).thenReturn(stats);
        buff = new KillChainBuffListener(ship);
    }

    @Test
    void theBuffLastsItsDurationThenEnds() {
        buff.refresh(10f, 3f);
        assertEquals(1.1f, ballisticRateOfFire.getModifiedValue(), 1e-5f);

        buff.advance(2.9f);
        assertEquals(1.1f, ballisticRateOfFire.getModifiedValue(), 1e-5f);

        buff.advance(0.2f);
        assertEquals(1f, ballisticRateOfFire.getModifiedValue(), 1e-5f);
    }

    @Test
    void aRefreshRestartsTheTimerAndKeepsTheStrongerOfferWhileRunning() {
        buff.refresh(15f, 3f);
        buff.advance(2f);
        buff.refresh(10f, 3f);
        assertEquals(1.15f, ballisticRateOfFire.getModifiedValue(), 1e-5f);

        buff.advance(2.5f);
        assertEquals(1.15f, ballisticRateOfFire.getModifiedValue(), 1e-5f);

        buff.advance(1f);
        buff.refresh(10f, 3f);
        assertEquals(1.1f, ballisticRateOfFire.getModifiedValue(), 1e-5f);
    }
}
