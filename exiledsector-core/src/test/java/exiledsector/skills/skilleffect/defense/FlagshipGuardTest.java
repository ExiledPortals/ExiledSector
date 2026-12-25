package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FlagshipGuardTest {

    private static final float EPSILON = 1e-4f;
    private static final String MOD_ID = "guard";

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI ship(int owner, PersonAPI captain, float x) {
        return TestShip.ship().owner(owner).captain(captain).at(x, 0f).build();
    }

    private static ShipAPI guard(PersonAPI commander) {
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFleetCommanderForStats()).thenReturn(commander);
        return TestShip.ship().captain(mock(PersonAPI.class)).member(member).build();
    }

    private static void guardFor(ShipAPI guard) {
        DefenseSkillEffect.DAMAGE_TAKEN_NEAR_FLAGSHIP_MULT.advanceInCombat(guard, MOD_ID, -10f);
    }

    private static void assertDamageTaken(ShipAPI guard, float expected) {
        assertEquals(expected, guard.getMutableStats().getHullDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(expected, guard.getMutableStats().getArmorDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(expected, guard.getMutableStats().getShieldDamageTakenMult().getModifiedValue(), EPSILON);
    }

    @Test
    void reducesDamageTakenOnlyWhileWithinRangeOfTheDeployedFlagship() {
        PersonAPI commander = mock(PersonAPI.class);
        ShipAPI guard = guard(commander);
        ShipAPI flagship = ship(0, commander, FlagshipGuard.RANGE - 100f);
        game.combat().add(guard, flagship, ship(1, commander, 50f));

        guardFor(guard);
        assertDamageTaken(guard, 0.9f);

        flagship.getLocation().set(FlagshipGuard.RANGE + 100f, 0f);
        guardFor(guard);
        assertDamageTaken(guard, 1f);

        flagship.getLocation().set(0f, 0f);
        game.combat().ships().remove(flagship);
        game.combat().advance(1f);
        guardFor(guard);
        assertDamageTaken(guard, 1f);
    }

    @Test
    void aGuardLooksForItsFlagshipAgainOnlyTwiceASecond() {
        PersonAPI commander = mock(PersonAPI.class);
        ShipAPI guard = guard(commander);
        ShipAPI farFlagship = ship(0, commander, FlagshipGuard.RANGE + 100f);
        game.combat().add(guard, farFlagship);
        guardFor(guard);
        assertDamageTaken(guard, 1f);

        game.combat().ships().remove(farFlagship);
        game.combat().add(ship(0, commander, 50f));
        game.combat().advance(FlagshipGuard.RECHECK_SECONDS / 5f);
        guardFor(guard);
        assertDamageTaken(guard, 1f);

        game.combat().advance(FlagshipGuard.RECHECK_SECONDS);
        guardFor(guard);
        assertDamageTaken(guard, 0.9f);
    }

    @Test
    void theFlagshipItselfGainsNothing() {
        PersonAPI commander = mock(PersonAPI.class);
        ShipAPI flagship = guard(commander);
        when(flagship.getCaptain()).thenReturn(commander);
        game.combat().add(flagship);

        guardFor(flagship);
        assertDamageTaken(flagship, 1f);
    }
}
