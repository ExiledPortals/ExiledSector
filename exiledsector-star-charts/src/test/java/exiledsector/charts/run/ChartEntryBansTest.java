package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class ChartEntryBansTest {

    private static FleetMemberAPI member(HullSize hullSize, boolean civilian) {
        FleetMemberAPI member = TestMember.of(hullSize);
        when(member.isCivilian()).thenReturn(civilian);
        return member;
    }

    @Test
    void onlyCombatShipsOfABannedSizeKeepTheFleetOut() {
        CampaignFleetAPI fleet = TestFleet.of(member(HullSize.CAPITAL_SHIP, true), member(HullSize.CRUISER, false), member(HullSize.FRIGATE, false));

        assertEquals(Set.of(HullSize.CRUISER), ChartEntryBans.breached(Set.of(HullSize.CAPITAL_SHIP, HullSize.CRUISER), fleet));
        assertTrue(ChartEntryBans.breached(Set.of(HullSize.CAPITAL_SHIP, HullSize.DESTROYER), fleet).isEmpty());
        assertTrue(ChartEntryBans.breached(Set.of(), fleet).isEmpty());
        assertTrue(ChartEntryBans.breached(Set.of(HullSize.CRUISER), null).isEmpty());
    }
}
