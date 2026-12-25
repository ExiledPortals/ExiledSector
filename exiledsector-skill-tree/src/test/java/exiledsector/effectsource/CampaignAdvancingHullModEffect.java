package exiledsector.effectsource;

import com.fs.starfarer.api.fleet.FleetMemberAPI;

public class CampaignAdvancingHullModEffect extends RecordingHullModEffect {

    @Override
    public void advanceInCampaign(FleetMemberAPI member, float amount) {
        CALLS.add("campaignAdvance");
    }
}
