package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignUIAPI;

public final class CampaignScreen {

    private CampaignScreen() {
    }

    public static boolean isClear(CampaignUIAPI campaignUi) {
        return campaignUi != null && !campaignUi.isShowingDialog() && !campaignUi.isShowingMenu() && campaignUi.getCurrentCoreTab() == null;
    }
}
