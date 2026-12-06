package exiledsector.charts.anomaly.breach;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BreachSupplyBuffTest {

    @Test
    void raisesTheShipsSupplyUseUntilItRunsOut() {
        FleetMemberAPI member = TestMember.create();
        MutableStat supplies = member.getStats().getSuppliesPerMonth();
        supplies.setBaseValue(10f);
        BreachSupplyBuff buff = new BreachSupplyBuff("breach_supplies", 50f, "Spatial Breach", 0.25f);

        buff.apply(member);

        assertEquals(15f, supplies.getModifiedValue(), 0.001f);
        assertFalse(buff.isExpired());
        buff.advance(0.3f);
        assertTrue(buff.isExpired());
        assertEquals("breach_supplies", buff.getId());
    }
}
