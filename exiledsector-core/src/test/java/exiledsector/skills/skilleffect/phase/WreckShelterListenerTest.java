package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.StatBonus;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WreckShelterListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final List<Object> gridShips = new ArrayList<>();

    @BeforeEach
    void setUp() {
        game.combat().shipGridOver(gridShips);
    }

    private static ShipAPI ship(float x) {
        ShipAPI ship = TestShip.ship("ship" + x).at(x, 0f).collisionRadius(0f).build();
        when(ship.getMutableStats().getPhaseCloakUpkeepCostBonus()).thenReturn(mock(StatBonus.class));
        return ship;
    }

    private static ShipAPI wreck(float x) {
        ShipAPI wreck = ship(x);
        when(wreck.isAlive()).thenReturn(false);
        when(wreck.isHulk()).thenReturn(true);
        return wreck;
    }

    private static ShipAPI phaseShip(float range) {
        ShipAPI phaseShip = ship(0f);
        when(phaseShip.getPhaseCloak()).thenReturn(mock(ShipSystemAPI.class));
        TestShip.setDynamic(phaseShip, WreckShelterListener.RANGE_KEY, range);
        return phaseShip;
    }

    @Test
    void phaseUpkeepIsFreeOnlyWhileAWreckIsInRange() {
        ShipAPI phaseShip = phaseShip(500f);
        ShipAPI wreck = wreck(400f);
        gridShips.addAll(List.of(phaseShip, wreck));
        StatBonus upkeep = phaseShip.getMutableStats().getPhaseCloakUpkeepCostBonus();
        WreckShelterListener listener = new WreckShelterListener(phaseShip);

        listener.advance(0.3f);
        listener.advance(0.3f);
        verify(upkeep, times(1)).modifyMult("exiledSector_noPhaseUpkeepNearWreck_ship0.0", 0f);

        when(wreck.getLocation()).thenReturn(new Vector2f(600f, 0f));
        listener.advance(0.3f);
        verify(upkeep).unmodifyMult("exiledSector_noPhaseUpkeepNearWreck_ship0.0");
    }

    @Test
    void theCappedShelterLastsFiveSecondsPerPhaseAndResetsOnUnphasing() {
        ShipAPI phaseShip = phaseShip(0f);
        TestShip.setDynamic(phaseShip, WreckShelterListener.CAPPED_RANGE_KEY, 500f);
        when(phaseShip.isPhased()).thenReturn(true);
        gridShips.addAll(List.of(phaseShip, wreck(400f)));
        StatBonus upkeep = phaseShip.getMutableStats().getPhaseCloakUpkeepCostBonus();
        WreckShelterListener listener = new WreckShelterListener(phaseShip);
        int checksInCap = Math.round(WreckShelterListener.CAPPED_SECONDS / 0.25f);

        for (int check = 0; check < checksInCap; check++) {
            listener.advance(0.25f);
        }
        verify(upkeep, times(1)).modifyMult("exiledSector_noPhaseUpkeepNearWreck_ship0.0", 0f);
        verify(upkeep, never()).unmodifyMult(anyString());

        listener.advance(0.25f);
        verify(upkeep).unmodifyMult("exiledSector_noPhaseUpkeepNearWreck_ship0.0");

        when(phaseShip.isPhased()).thenReturn(false);
        listener.advance(0.25f);
        verify(upkeep, times(2)).modifyMult("exiledSector_noPhaseUpkeepNearWreck_ship0.0", 0f);
    }

    @Test
    void livingShipsAndStrikecraftWrecksGiveNoShelter() {
        ShipAPI phaseShip = phaseShip(500f);
        ShipAPI fighterWreck = wreck(100f);
        when(fighterWreck.isFighter()).thenReturn(true);
        gridShips.addAll(List.of(phaseShip, ship(200f), fighterWreck));

        new WreckShelterListener(phaseShip).advance(0.3f);

        verify(phaseShip.getMutableStats().getPhaseCloakUpkeepCostBonus(), never()).modifyMult(anyString(), anyFloat());
    }
}
