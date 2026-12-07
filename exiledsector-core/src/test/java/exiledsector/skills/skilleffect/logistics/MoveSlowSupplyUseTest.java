package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class MoveSlowSupplyUseTest {

    private static final float EPSILON = 1e-4f;

    private static FleetMemberAPI member(float contribution, boolean mothballed, MutableStat suppliesPerMonth) {
        FleetMemberAPI member = FleetContributors.member(FleetWideEffects.MOVE_SLOW_SUPPLY_USE_KEY, contribution, mothballed);
        when(member.getStats().getSuppliesPerMonth()).thenReturn(suppliesPerMonth);
        return member;
    }

    private static void checkConditions(boolean slowMoving, List<FleetMemberAPI> members) {
        FleetWideEffects.applyPlayerFleetConditions(FleetContributors.fleetOf(members), slowMoving, false);
    }

    @Test
    void everyShipUsesLessSuppliesWhileTheFleetMovesSlowlyAndNormalAmountsOtherwise() {
        MutableStat carrierSupplies = new MutableStat(10f);
        MutableStat escortSupplies = new MutableStat(4f);
        List<FleetMemberAPI> members = List.of(member(-5f, false, carrierSupplies), member(0f, false, escortSupplies));

        checkConditions(true, members);

        assertEquals(9.5f, carrierSupplies.getModifiedValue(), EPSILON);
        assertEquals(3.8f, escortSupplies.getModifiedValue(), EPSILON);

        checkConditions(false, members);

        assertEquals(10f, carrierSupplies.getModifiedValue(), EPSILON);
        assertEquals(4f, escortSupplies.getModifiedValue(), EPSILON);
    }
}
