package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

public final class NpcFluxSettling {

    private final CampaignFleetAPI fleet;
    private final FleetMemberAPI member;
    private final NpcFluxFit fit;
    private final NpcFluxBaseline baseline;

    NpcFluxSettling(CampaignFleetAPI fleet, FleetMemberAPI member, NpcFluxFit fit, NpcFluxBaseline baseline) {
        this.fleet = fleet;
        this.member = member;
        this.fit = fit;
        this.baseline = baseline;
    }

    public void afterTree(boolean treeApplied, int treeOp) {
        NpcFluxBalance.settle(this, treeApplied, treeOp);
    }

    CampaignFleetAPI fleet() {
        return fleet;
    }

    FleetMemberAPI member() {
        return member;
    }

    NpcFluxFit fit() {
        return fit;
    }

    NpcFluxBaseline baseline() {
        return baseline;
    }
}
