package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;

public final class RefitScreen {

    private RefitScreen() {
    }

    public static boolean showing(CampaignUIAPI campaignUI) {
        return campaignUI != null && campaignUI.getCurrentCoreTab() == CoreUITabId.REFIT;
    }

    public static Object dialogParent(CampaignUIAPI campaignUI) throws Throwable {
        Object coreUi = UiReflection.coreUI(campaignUI);
        Object subDialogParent = UiReflection.call(coreUi, "getDialogParentForSubDialog");
        return subDialogParent != null ? subDialogParent : coreUi;
    }
}
