package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.ArrayList;
import java.util.List;

final class PlayerFleetBench {

    private final CampaignFleetAPI playerFleet;
    private final FleetMemberAPI keptMember;
    private final List<FleetMemberAPI> mothballedMembers;
    private boolean restored;

    private PlayerFleetBench(CampaignFleetAPI playerFleet, FleetMemberAPI keptMember, List<FleetMemberAPI> mothballedMembers) {
        this.playerFleet = playerFleet;
        this.keptMember = keptMember;
        this.mothballedMembers = mothballedMembers;
    }

    static PlayerFleetBench keepOneSmallShip(CampaignFleetAPI playerFleet) {
        List<FleetMemberAPI> members = playerFleet.getFleetData().getMembersListCopy();
        FleetMemberAPI keptMember = smallest(members);
        List<FleetMemberAPI> mothballedMembers = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            if (member != keptMember && !member.isMothballed()) {
                member.getRepairTracker().setMothballed(true);
                mothballedMembers.add(member);
            }
        }
        resync(playerFleet);
        return new PlayerFleetBench(playerFleet, keptMember, mothballedMembers);
    }

    static FleetMemberAPI smallest(List<FleetMemberAPI> members) {
        FleetMemberAPI smallestMember = null;
        for (FleetMemberAPI member : members) {
            if (smallestMember == null || member.getDeploymentPointsCost() < smallestMember.getDeploymentPointsCost()
                    || (member.getDeploymentPointsCost() == smallestMember.getDeploymentPointsCost() && member.isFlagship() && !smallestMember.isFlagship())) {
                smallestMember = member;
            }
        }
        return smallestMember;
    }

    FleetMemberAPI keptMember() {
        return keptMember;
    }

    int mothballedCount() {
        return mothballedMembers.size();
    }

    void restore() {
        if (restored) {
            return;
        }
        restored = true;
        for (FleetMemberAPI member : mothballedMembers) {
            member.getRepairTracker().setMothballed(false);
        }
        resync(playerFleet);
    }

    private static void resync(CampaignFleetAPI playerFleet) {
        playerFleet.getFleetData().setSyncNeeded();
        playerFleet.getFleetData().syncIfNeeded();
    }
}
