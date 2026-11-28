package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.mockito.Answers;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class FleetContributors {

    private FleetContributors() {
    }

    public static FleetMemberAPI member(String contributionKey, float contribution) {
        FleetMemberAPI member = mock(FleetMemberAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(member.getStats().getDynamic().getValue(contributionKey, 0f)).thenReturn(contribution);
        return member;
    }

    public static FleetMemberAPI member(String contributionKey, float contribution, boolean mothballed) {
        FleetMemberAPI member = member(contributionKey, contribution);
        when(member.isMothballed()).thenReturn(mothballed);
        return member;
    }

    public static CampaignFleetAPI fleetOf(List<FleetMemberAPI> members) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(fleet.getFleetData().getMembersListCopy()).thenReturn(members);
        return fleet;
    }

    public static CampaignFleetAPI fleetOf(FleetMemberAPI... members) {
        return fleetOf(List.of(members));
    }
}
