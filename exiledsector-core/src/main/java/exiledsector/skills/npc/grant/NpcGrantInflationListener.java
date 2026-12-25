package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.FleetInflationListener;

public class NpcGrantInflationListener implements FleetInflationListener {

    @Override
    public void reportFleetInflated(CampaignFleetAPI fleet, FleetInflater inflater) {
        NpcGrants.migrate(fleet);
        NpcGrants.installSkillTreeHullMod(fleet);
    }
}
