package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.EngineSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FlagshipPaceListenerTest {

    private static final float EPSILON = 1e-4f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI ship(TestShip builder, PersonAPI captain, float hullTopSpeed) {
        ShipAPI ship = builder.hullSize(ShipAPI.HullSize.CRUISER).captain(captain).build();
        EngineSpecAPI engineSpec = mock(EngineSpecAPI.class);
        when(engineSpec.getMaxSpeed()).thenReturn(hullTopSpeed);
        when(ship.getHullSpec().getEngineSpec()).thenReturn(engineSpec);
        return ship;
    }

    private static ShipAPI ship(int owner, PersonAPI captain, float hullTopSpeed) {
        return ship(TestShip.ship().owner(owner), captain, hullTopSpeed);
    }

    private static ShipAPI escort(PersonAPI commander) {
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFleetCommanderForStats()).thenReturn(commander);
        return ship(TestShip.ship().member(member).stat(MutableShipStatsAPI::getMaxSpeed, 60f)
                .dynamic(FlagshipPaceListener.FLAGSHIP_SPEED_SHARE_PERCENT_KEY, 50f), mock(PersonAPI.class), 60f);
    }

    @Test
    void addsHalfTheDeployedFlagshipsHullTopSpeedUntilItIsGone() {
        PersonAPI commander = mock(PersonAPI.class);
        ShipAPI escort = escort(commander);
        MutableStat topSpeed = escort.getMutableStats().getMaxSpeed();
        ShipAPI flagship = ship(0, commander, 30f);
        FlagshipPaceListener listener = new FlagshipPaceListener(escort);
        game.combat().add(escort, flagship, ship(1, commander, 300f));

        listener.advance(FlagshipPaceListener.SCAN_INTERVAL_SECONDS);
        assertEquals(75f, topSpeed.getModifiedValue(), EPSILON);

        game.combat().ships().remove(flagship);
        game.combat().advance(FlagshipPaceListener.SCAN_INTERVAL_SECONDS);
        listener.advance(FlagshipPaceListener.SCAN_INTERVAL_SECONDS);
        assertEquals(60f, topSpeed.getModifiedValue(), EPSILON);
    }

    @Test
    void capsTheBonusByTheEscortsHullSize() {
        PersonAPI commander = mock(PersonAPI.class);
        ShipAPI escort = escort(commander);
        when(escort.getHullSize()).thenReturn(ShipAPI.HullSize.CAPITAL_SHIP);
        ShipAPI flagship = ship(0, commander, 100f);
        game.combat().add(escort, flagship);

        new FlagshipPaceListener(escort).advance(FlagshipPaceListener.SCAN_INTERVAL_SECONDS);
        float capitalCap = Float.parseFloat(FlagshipPaceListener.speedBonusCap(ShipAPI.HullSize.CAPITAL_SHIP));
        assertTrue(capitalCap < 50f);
        assertEquals(60f + capitalCap, escort.getMutableStats().getMaxSpeed().getModifiedValue(), EPSILON);
    }

    @Test
    void theFlagshipItselfGainsNothing() {
        PersonAPI commander = mock(PersonAPI.class);
        ShipAPI flagship = escort(commander);
        when(flagship.getCaptain()).thenReturn(commander);
        game.combat().add(flagship);

        new FlagshipPaceListener(flagship).advance(FlagshipPaceListener.SCAN_INTERVAL_SECONDS);
        assertEquals(60f, flagship.getMutableStats().getMaxSpeed().getModifiedValue(), EPSILON);
    }
}
