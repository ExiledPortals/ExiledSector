package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class FuelUsePerHullTypeTest {

    private static final float EPSILON = 1e-4f;

    private static FleetMemberAPI member(String baseHullId, float fuelContribution, float supplyContribution, boolean mothballed,
                                         StatBonus fuelUse) {
        FleetMemberAPI member = FleetContributors.member(FleetWideEffects.FUEL_USE_PER_HULL_TYPE_KEY, fuelContribution, mothballed);
        when(member.getHullSpec().getBaseHullId()).thenReturn(baseHullId);
        when(member.getStats().getDynamic().getValue(FleetWideEffects.SUPPLY_USE_PER_HULL_TYPE_KEY, 0f)).thenReturn(supplyContribution);
        when(member.getStats().getFuelUseMod()).thenReturn(fuelUse);
        return member;
    }

    private static FleetMemberAPI member(String baseHullId, float fuelContribution) {
        return member(baseHullId, fuelContribution, 0f, false, new StatBonus());
    }

    @Test
    void fuelAndSupplyReductionsCountTheSameActiveBaseHulls() {
        List<FleetMemberAPI> members = List.of(member("eagle", 1f, 3f, false, new StatBonus()), member("eagle", 0f),
                member("falcon", 0f), member("onslaught", 0f, 0f, true, new StatBonus()));

        assertEquals(2f, FleetWideEffects.fuelUsePerHullTypeReduction(members), EPSILON);
        assertEquals(6f, FleetWideEffects.supplyUsePerHullTypeReduction(members), EPSILON);
    }
}
