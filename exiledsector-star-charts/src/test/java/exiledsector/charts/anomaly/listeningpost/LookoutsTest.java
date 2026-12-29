package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec.DropData;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.settlingdust.SettlingDustFleets;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class LookoutsTest {

    private static final float EPSILON = 1e-4f;

    private record Fleet(CampaignFleetAPI fleet, List<DropData> random, List<DropData> value) {

        List<FleetMemberAPI> members() {
            return fleet.getFleetData().getMembersListCopy();
        }
    }

    private static Fleet fleet(float startDeploymentPoints, float paidDeploymentPoints, int ships) {
        FleetMemberAPI[] members = new FleetMemberAPI[ships];
        for (int ship = 0; ship < ships; ship++) {
            members[ship] = mock(FleetMemberAPI.class);
        }
        CampaignFleetAPI fleet = TestFleet.of(members);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.set(ChartIds.START_DP_MEMORY_KEY, startDeploymentPoints);
        if (paidDeploymentPoints > 0f) {
            memory.set(ChartIds.LOOT_DP_PAID_MEMORY_KEY, paidDeploymentPoints);
        }
        List<DropData> random = new ArrayList<>(List.of(new DropData()));
        List<DropData> value = new ArrayList<>(List.of(new DropData()));
        when(fleet.getDropRandom()).thenReturn(random);
        when(fleet.getDropValue()).thenReturn(value);
        doAnswer(invocation -> random.add(invocation.getArgument(0))).when(fleet).addDropRandom(any(DropData.class));
        doAnswer(invocation -> value.add(invocation.getArgument(0))).when(fleet).addDropValue(any(DropData.class));
        return new Fleet(fleet, random, value);
    }

    @Test
    void aMergedLookoutBringsItsShipsItsOwnDropsAndItsShareOfTheItemRolls() {
        Fleet guard = fleet(40f, 0f, 2);
        Fleet lookout = fleet(30f, 10f, 3);
        List<FleetMemberAPI> lookoutShips = new ArrayList<>(lookout.members());

        Lookouts.merge(lookout.fleet(), guard.fleet());

        assertEquals(5, guard.members().size());
        assertTrue(lookout.members().isEmpty());
        lookoutShips.forEach(ship -> verify(ship).setFlagship(false));
        assertEquals(2, guard.random().size());
        assertEquals(2, guard.value().size());
        MemoryAPI memory = guard.fleet().getMemoryWithoutUpdate();
        assertEquals(70f, memory.getFloat(ChartIds.START_DP_MEMORY_KEY), EPSILON);
        assertEquals(10f, memory.getFloat(ChartIds.LOOT_DP_PAID_MEMORY_KEY), EPSILON);
        assertEquals(2, ChartFleetLedger.lootFleets(guard.fleet()));
        verify(lookout.fleet()).despawn(FleetDespawnReason.OTHER, null);

        Lookouts.merge(fleet(20f, 0f, 1).fleet(), guard.fleet());
        assertEquals(3, ChartFleetLedger.lootFleets(guard.fleet()));
        assertEquals(1, ChartFleetLedger.lootFleets(lookout.fleet()));
    }

    @Test
    void shipsSettlingDustAddedToAMergedLookoutStayCountedAsAdded() {
        Fleet guard = fleet(40f, 0f, 2);
        Fleet lookout = fleet(30f, 0f, 3);
        guard.fleet().getMemoryWithoutUpdate().set(SettlingDustFleets.ADDED_FLEET_POINTS_KEY, 4f);
        lookout.fleet().getMemoryWithoutUpdate().set(SettlingDustFleets.ADDED_FLEET_POINTS_KEY, 6f);

        Lookouts.merge(lookout.fleet(), guard.fleet());

        assertEquals(10f, guard.fleet().getMemoryWithoutUpdate().getFloat(SettlingDustFleets.ADDED_FLEET_POINTS_KEY), EPSILON);
    }
}
