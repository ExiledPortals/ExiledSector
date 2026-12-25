package exiledsector.skills.npc.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.FleetInflationListener;
import exiledsector.effectsource.NpcFleetLeveller;

public class NpcFleetInflationListener implements FleetInflationListener {

    @Override
    public void reportFleetInflated(CampaignFleetAPI fleet, FleetInflater inflater) {
        NpcFleetLeveller.applyGrownTrees(fleet);
    }
}
