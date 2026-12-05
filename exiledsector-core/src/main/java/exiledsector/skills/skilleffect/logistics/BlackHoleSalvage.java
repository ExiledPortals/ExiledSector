package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.FleetMembers;

import java.util.List;

public final class BlackHoleSalvage {

    static final String HULL_ITEM_PERCENT_KEY = "exiledSector_blackHoleHullItemPercent";

    private BlackHoleSalvage() {
    }

    public static float hullItemPercent(CampaignFleetAPI fleet) {
        return hullItemPercent(FleetMembers.of(fleet));
    }

    static float hullItemPercent(List<FleetMemberAPI> members) {
        return FleetContributions.sum(members, HULL_ITEM_PERCENT_KEY);
    }
}
