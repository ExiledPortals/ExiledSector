package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KillChainBuffListenerTest {

    private final MutableStat ballisticRateOfFire;
    private final KillChainBuffListener buff;

    KillChainBuffListenerTest() {
        ShipAPI ship = TestShip.create();
        ballisticRateOfFire = ship.getMutableStats().getBallisticRoFMult();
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
