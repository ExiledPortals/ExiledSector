package exiledsector.ui;

import com.fs.starfarer.api.campaign.CampaignUIAPI;
import exiledsector.CurrentDialog;

import java.awt.Color;

public final class CampaignMessages {

    private CampaignMessages() {
    }

    public static boolean available() {
        return CurrentDialog.campaignUiOrNull() != null;
    }

    public static void plain(String message, Color color) {
        CampaignUIAPI campaignUi = CurrentDialog.campaignUiOrNull();
        if (campaignUi != null) {
            campaignUi.addMessage(message, color);
        }
    }

    public static void highlighted(String message, Color color, String firstHighlight, String secondHighlight,
                                   Color firstHighlightColor, Color secondHighlightColor) {
        CampaignUIAPI campaignUi = CurrentDialog.campaignUiOrNull();
        if (campaignUi != null) {
            campaignUi.addMessage(VanillaText.escapeFormat(message), color, firstHighlight, secondHighlight, firstHighlightColor, secondHighlightColor);
        }
    }
}
