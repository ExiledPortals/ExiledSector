package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignEventListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

class ClearFleetsStepTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void clearedFleetsAreDespawnedAndLeaveTheLocationAtOnceSoAPausedCampaignHoldsNoneOfThem() throws Throwable {
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        List<CampaignFleetAPI> locationFleets = new ArrayList<>();
        LocationAPI location = TestMocks.mock(LocationAPI.class);
        when(location.getName()).thenReturn("Corvus Star System");
        when(location.getFleets()).thenAnswer(call -> new ArrayList<>(locationFleets));
        doAnswer(call -> locationFleets.remove(call.<SectorEntityToken>getArgument(0))).when(location).removeEntity(any());
        CampaignFleetAPI playerFleet = TestFleet.fleet().player().build();
        when(playerFleet.getContainingLocation()).thenReturn(location);
        when(game.sector().getPlayerFleet()).thenReturn(playerFleet);
        List<CampaignFleetAPI> despawned = new ArrayList<>();
        locationFleets.add(playerFleet);
        for (String name : List.of("Breaching Squadron", "Siege Line")) {
            CampaignFleetAPI fleet = TestFleet.fleet().name(name).build();
            doAnswer(call -> despawned.add(fleet)).when(fleet).despawn(eq(CampaignEventListener.FleetDespawnReason.OTHER), isNull());
            locationFleets.add(fleet);
        }

        StepOutcome outcome = new ClearFleetsStep(0f).advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertTrue(outcome.passed(), outcome.detail());
        assertEquals("removed 2 fleets from Corvus Star System: Breaching Squadron, Siege Line", outcome.detail());
        assertEquals(2, despawned.size());
        assertEquals(List.of(playerFleet), locationFleets);
    }
}
