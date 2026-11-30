package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.skills.skilleffect.CombatTestShips;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PhaseExitCritListenerTest {

    private static final String AMBUSH_MOD_ID = "exiledSector_phaseExitCriticalStrikeChance_afflictor";

    private static ShipAPI phaseShip(float chancePercent) {
        return CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).id("afflictor").alive().dynamic(PhaseExitCritListener.CHANCE_PERCENT_KEY, chancePercent).build();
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
        verify(critChance(ship), never()).modifyPercent(anyString(), anyFloat());

        when(ship.isPhased()).thenReturn(false);
        listener.advance(0f);
        verify(critChance(ship)).modifyPercent(AMBUSH_MOD_ID, 50f);

        listener.advance(PhaseExitCritListener.WINDOW_SECONDS - 0.1f);
        verify(critChance(ship), never()).unmodify(AMBUSH_MOD_ID);

        listener.advance(0.1f);
        listener.advance(0f);
        verify(critChance(ship)).unmodify(AMBUSH_MOD_ID);
    }

    @Test
    void aDestroyedShipLosesTheBonusAtOnce() {
        ShipAPI ship = phaseShip(50f);
        PhaseExitCritListener listener = leftPhase(ship);

        when(ship.isAlive()).thenReturn(false);
        listener.advance(0.1f);

        verify(critChance(ship)).unmodify(AMBUSH_MOD_ID);
    }
}
