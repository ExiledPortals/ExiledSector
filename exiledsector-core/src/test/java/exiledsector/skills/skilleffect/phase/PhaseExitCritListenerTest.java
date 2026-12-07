package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class PhaseExitCritListenerTest {

    private static final String AMBUSH_MOD_ID = "exiledSector_phaseExitCriticalStrikeChance_afflictor";

    private static ShipAPI phaseShip(float chancePercent) {
        return TestShip.ship("afflictor").dynamic(PhaseExitCritListener.CHANCE_PERCENT_KEY, chancePercent).build();
    }

    private static StatBonus critChance(ShipAPI ship) {
        return CriticalHits.Stat.CHANCE.bonus(ship.getMutableStats(), WeaponScope.ALL);
    }

    private static PhaseExitCritListener leftPhase(ShipAPI ship) {
        PhaseExitCritListener listener = new PhaseExitCritListener(ship);
        when(ship.isPhased()).thenReturn(true);
        listener.advance(0.1f);
        when(ship.isPhased()).thenReturn(false);
        listener.advance(0f);
        return listener;
    }

    @Test
    void leavingPhaseRaisesCritChanceForTheWholeWindowThenDropsIt() {
        ShipAPI ship = phaseShip(50f);
        PhaseExitCritListener listener = new PhaseExitCritListener(ship);

        when(ship.isPhased()).thenReturn(true);
        listener.advance(0.1f);
        assertNull(critChance(ship).getPercentBonus(AMBUSH_MOD_ID));

        when(ship.isPhased()).thenReturn(false);
        listener.advance(0f);
        assertEquals(50f, critChance(ship).getPercentBonus(AMBUSH_MOD_ID).getValue(), 1e-4f);

        listener.advance(PhaseExitCritListener.WINDOW_SECONDS - 0.1f);
        assertNotNull(critChance(ship).getPercentBonus(AMBUSH_MOD_ID));

        listener.advance(0.1f);
        listener.advance(0f);
        assertNull(critChance(ship).getPercentBonus(AMBUSH_MOD_ID));
    }

    @Test
    void aDestroyedShipLosesTheBonusAtOnce() {
        ShipAPI ship = phaseShip(50f);
        PhaseExitCritListener listener = leftPhase(ship);

        when(ship.isAlive()).thenReturn(false);
        listener.advance(0.1f);

        assertNull(critChance(ship).getPercentBonus(AMBUSH_MOD_ID));
    }
}
