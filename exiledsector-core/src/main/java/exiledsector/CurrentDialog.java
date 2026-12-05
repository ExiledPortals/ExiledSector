package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;

public final class CurrentDialog {

    private CurrentDialog() {
    }

    public static CampaignUIAPI campaignUiOrNull() {
        return campaignUiOrNull(Global.getSector());
    }

    public static CampaignUIAPI campaignUiOrNull(SectorAPI sector) {
        return sector == null ? null : sector.getCampaignUI();
    }

    public static InteractionDialogAPI orNull() {
        return orNull(Global.getSector());
    }

    public static InteractionDialogAPI orNull(SectorAPI sector) {
        CampaignUIAPI campaignUi = campaignUiOrNull(sector);
        return campaignUi == null ? null : campaignUi.getCurrentInteractionDialog();
    }

    public static boolean isOpen(SectorAPI sector) {
        return orNull(sector) != null;
    }

    public static SectorEntityToken targetOrNull() {
        return targetOrNull(Global.getSector());
    }

    public static SectorEntityToken targetOrNull(SectorAPI sector) {
        InteractionDialogAPI dialog = orNull(sector);
        return dialog == null ? null : dialog.getInteractionTarget();
    }

    public static TextPanelAPI textPanelOrNull() {
        InteractionDialogAPI dialog = orNull();
        return dialog == null ? null : dialog.getTextPanel();
    }

    public static Object pluginContextOrNull() {
        InteractionDialogAPI dialog = orNull();
        InteractionDialogPlugin dialogPlugin = dialog == null ? null : dialog.getPlugin();
        return dialogPlugin == null ? null : dialogPlugin.getContext();
    }

    public static FleetEncounterContext encounterContextOrNull() {
        return pluginContextOrNull() instanceof FleetEncounterContext encounterContext ? encounterContext : null;
    }
}
