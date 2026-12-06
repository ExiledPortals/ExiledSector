package exiledsector.skills.skilleffect.battle;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BattleSkillEffectTest {

    private static final float EPSILON = 1e-4f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private MutableShipStatsAPI stats;

    private DynamicStatsAPI dynamic;

    private ShipAPI ship;

    @BeforeEach
    void setUp() {
        ship = TestShip.create();
        stats = ship.getMutableStats();
        dynamic = stats.getDynamic();
    }

    private float commandPointRecoveryFor(FleetMemberAPI member, PersonAPI captain) {
        StatBonus commandPointRate = dynamic.getMod("command_point_rate_flat");
        when(stats.getFleetMember()).thenReturn(member);
        when(ship.getCaptain()).thenReturn(captain);
        BattleSkillEffect.COMMAND_POINT_RECOVERY_WHILE_FLAGSHIP.advanceInCombat(ship, "mod_id", 250f);
        return commandPointRate.getFlatBonus();
    }

    @Test
    void anNpcShipCaptainedByItsFleetsCommanderForStatsCountsAsTheFlagship() {
        PersonAPI admiral = mock(PersonAPI.class);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFleetCommanderForStats()).thenReturn(admiral);

        assertEquals(2.5f, commandPointRecoveryFor(member, admiral), EPSILON);
    }

    @Test
    void theFleetCommanderIsUsedWhenThereIsNoCommanderForStats() {
        PersonAPI admiral = mock(PersonAPI.class);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getFleetCommander()).thenReturn(admiral);

        assertEquals(2.5f, commandPointRecoveryFor(member, admiral), EPSILON);
    }

    @Test
    void aShipCaptainedBySomeoneElseOrWithNoFleetMemberIsNotTheFlagship() {
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        PersonAPI admiral = mock(PersonAPI.class);
        when(member.getFleetCommanderForStats()).thenReturn(admiral);

        assertEquals(0f, commandPointRecoveryFor(member, mock(PersonAPI.class)), EPSILON);
        assertEquals(0f, commandPointRecoveryFor(null, mock(PersonAPI.class)), EPSILON);
    }
}
