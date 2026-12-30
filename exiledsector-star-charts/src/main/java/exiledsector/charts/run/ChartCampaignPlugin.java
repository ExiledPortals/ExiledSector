package exiledsector.charts.run;

import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.BaseCampaignPlugin;
import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.ReputationActionResponsePlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import exiledsector.PlayerFleet;
import exiledsector.charts.ChartIds;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.phasing.PhaseGateDialog;
import exiledsector.charts.phasing.PhasePull;
import exiledsector.charts.wormhole.ChartWormholeDialog;
import exiledsector.charts.wormhole.MobileGateway;
import exiledsector.compat.RuthlessSectorCompat;
import exiledsector.ui.atlas.AtlasAbilityDialog;

public class ChartCampaignPlugin extends BaseCampaignPlugin {

    public static final String ID = "exiledSector_chartCampaignPlugin";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public boolean isTransient() {
        return true;
    }

    /*
     * @sps chart-campaign-plugin.pick-interaction-dialog
     * @what Choose the dialog for Star Chart entities the player visits.
     * @params interactionTarget - Entity the player is visiting.
     * @sideEffects Matches Ruthless Sector's victory reputation setting to whether the player is in a chart.
     * @returns The dialog for a phase gate, Mobile Gateway, chart wormhole or anomaly, or null to leave the choice to others.
     */
    @Override
    public PluginPick<InteractionDialogPlugin> pickInteractionDialogPlugin(SectorEntityToken interactionTarget) {
        RuthlessSectorCompat.matchVictoryReputationTo(playerInChart());
        if (PhasePull.isPhaseGate(interactionTarget)) {
            return new PluginPick<>(new PhaseGateDialog(), CampaignPlugin.PickPriority.MOD_SPECIFIC);
        }
        if (StarChartSettings.enabled() && MobileGateway.isGateway(interactionTarget)) {
            return new PluginPick<>(new AtlasAbilityDialog(), CampaignPlugin.PickPriority.MOD_SPECIFIC);
        }
        if (ChartWormholeDialog.isChartWormhole(interactionTarget)) {
            return new PluginPick<>(new ChartWormholeDialog(), CampaignPlugin.PickPriority.MOD_SPECIFIC);
        }
        InteractionDialogPlugin anomalyDialog = ChartAnomalies.dialogFor(interactionTarget);
        return anomalyDialog == null ? null : new PluginPick<>(anomalyDialog, CampaignPlugin.PickPriority.MOD_SPECIFIC);
    }

    @Override
    public PluginPick<BattleCreationPlugin> pickBattleCreationPlugin(SectorEntityToken opponent) {
        BattleCreationPlugin anomalyBattle = ChartAnomalies.battleFor(opponent);
        return anomalyBattle == null ? null : new PluginPick<>(anomalyBattle, CampaignPlugin.PickPriority.MOD_SPECIFIC);
    }

    @Override
    public PluginPick<ReputationActionResponsePlugin> pickReputationActionResponsePlugin(Object action, String factionId) {
        return RunFactionReputation.ignores(factionId)
                ? new PluginPick<>(new RunFactionReputation(), CampaignPlugin.PickPriority.MOD_SPECIFIC) : null;
    }

    static boolean playerInChart() {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        return playerFleet != null && ChartIds.isChartSystem(playerFleet.getContainingLocation());
    }
}
