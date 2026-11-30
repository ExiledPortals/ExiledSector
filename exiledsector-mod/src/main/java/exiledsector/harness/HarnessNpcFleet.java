package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;

final class HarnessNpcFleet {

    private static CampaignFleetAPI lastFleet;

    private HarnessNpcFleet() {
    }

    static void remember(CampaignFleetAPI npcFleet) {
        lastFleet = npcFleet;
    }

    static CampaignFleetAPI last() {
        return lastFleet;
    }
}
