package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PanopticMeshListenerTest {

    private static ShipAPI ship(int owner, float rangePercent) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getOwner()).thenReturn(owner);
        when(ship.isAlive()).thenReturn(true);
        when(ship.isFighter()).thenReturn(false);
        when(ship.getParentStation()).thenReturn(null);
        when(ship.getVariant().hasTag(anyString())).thenReturn(false);
        when(ship.getMutableStats().getDynamic().getValue(PanopticMeshListener.RANGE_PERCENT_KEY, 0f)).thenReturn(rangePercent);
        return ship;
    }

    @Test
    void countsOnlyOtherLiveAlliedShipsWithTheMesh() {
        ShipAPI owner = ship(0, 5f);
        ShipAPI meshedAlly = ship(0, 5f);
        ShipAPI plainAlly = ship(0, 0f);
        ShipAPI meshedEnemy = ship(1, 5f);
        ShipAPI deadAlly = ship(0, 5f);
        when(deadAlly.isAlive()).thenReturn(false);
        ShipAPI fighter = ship(0, 5f);
        when(fighter.isFighter()).thenReturn(true);

        assertEquals(1, PanopticMeshListener.meshedAllies(owner, List.of(owner, meshedAlly, plainAlly, meshedEnemy, deadAlly, fighter)));
    }

    @Test
    void theCountStopsAtTheCap() {
        ShipAPI owner = ship(0, 5f);
        List<ShipAPI> ships = new ArrayList<>(List.of(owner));
        for (int i = 0; i < PanopticMeshListener.MAX_MESHED_SHIPS + 3; i++) {
            ships.add(ship(0, 5f));
        }

        assertEquals(PanopticMeshListener.MAX_MESHED_SHIPS, PanopticMeshListener.meshedAllies(owner, ships));
    }
}
