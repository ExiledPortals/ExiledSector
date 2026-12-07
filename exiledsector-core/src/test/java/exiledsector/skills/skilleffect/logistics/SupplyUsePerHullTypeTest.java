package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SupplyUsePerHullTypeTest {

    private static final float EPSILON = 1e-4f;

    private static FleetMemberAPI member(String baseHullId, float contribution, boolean mothballed, MutableStat suppliesPerMonth) {
        FleetMemberAPI member = FleetContributors.member(FleetWideEffects.SUPPLY_USE_PER_HULL_TYPE_KEY, contribution, mothballed);
        when(member.getHullSpec().getBaseHullId()).thenReturn(baseHullId);
        when(member.getStats().getSuppliesPerMonth()).thenReturn(suppliesPerMonth);
        return member;
    }

    private static FleetMemberAPI member(String baseHullId, float contribution) {
        return member(baseHullId, contribution, false, new MutableStat(1f));
    }

    private static void syncFleet(boolean playerFleet, List<FleetMemberAPI> members) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.isPlayerFleet()).thenReturn(playerFleet);
        FleetStat.SUPPLY_USE_PER_HULL_TYPE.apply(fleet, members);
    }

    @Test
    void withoutAContributionThereIsNoReduction() {
        assertEquals(0f, FleetWideEffects.supplyUsePerHullTypeReduction(List.of(member("eagle", 0f), member("falcon", 0f))), EPSILON);
    }

    @Test
    void everyPlayerShipUsesLessSuppliesAndTheReductionClearsOnceTheContributionIsGone() {
        MutableStat eagleSupplies = new MutableStat(10f);
        MutableStat falconSupplies = new MutableStat(5f);
        FleetMemberAPI contributingEagle = member("eagle", 3f, false, eagleSupplies);
        FleetMemberAPI falcon = member("falcon", 0f, false, falconSupplies);

        syncFleet(true, List.of(contributingEagle, falcon));

        assertEquals(9.4f, eagleSupplies.getModifiedValue(), EPSILON);
        assertEquals(4.7f, falconSupplies.getModifiedValue(), EPSILON);

        syncFleet(true, List.of(member("eagle", 0f, false, eagleSupplies), falcon));

        assertEquals(10f, eagleSupplies.getModifiedValue(), EPSILON);
        assertEquals(5f, falconSupplies.getModifiedValue(), EPSILON);
    }

    @Test
    void otherFleetsAreLeftAlone() {
        MutableStat supplies = new MutableStat(10f);

        syncFleet(false, List.of(member("eagle", 3f, false, supplies), member("falcon", 0f)));

        assertEquals(10f, supplies.getModifiedValue(), EPSILON);
    }
}
