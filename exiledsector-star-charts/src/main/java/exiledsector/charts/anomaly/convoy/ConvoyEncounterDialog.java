package exiledsector.charts.anomaly.convoy;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.AnomalyDialog;
import exiledsector.ui.VanillaText;

public class ConvoyEncounterDialog extends AnomalyDialog {

    static final String ATTACK = "exiledSector_convoyAttack";

    private CampaignFleetAPI fleet;

    @Override
    protected void open() {
        fleet = (CampaignFleetAPI) dialog().getInteractionTarget();
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        dialog().getVisualPanel().showFleetInfo(null, playerFleet, null, fleet);
        ConvoyScript script = ConvoyScript.in(fleet.getContainingLocation());
        String fleetName = fleet.getName();
        VanillaText.plainPara(text(), I18n.forGameText(() -> Translation.msg("chart.anomaly.supply_convoy.encounter.description")
                .arg("fleet", fleetName).text()));
        if (script != null) {
            int tier = script.tier();
            ConvoyState convoy = ConvoyScript.convoyOf(fleet);
            VanillaText.addPara(text(), I18n.forGameText(() -> Translation.msg("chart.anomaly.supply_convoy.intel.manifest")
                    .arg("cargo", ConvoyCargo.manifest(tier, convoy)).styled()), Misc.getTextColor());
        }
        OptionPanelAPI options = options();
        options.clearOptions();
        options.addOption(Translation.gameText("chart.anomaly.supply_convoy.encounter.option.attack"), ATTACK);
        options.addOptionConfirmation(ATTACK, Translation.gameText("chart.anomaly.supply_convoy.encounter.confirm"),
                Translation.gameText("chart.anomaly.supply_convoy.encounter.yes"), Translation.gameText("chart.anomaly.supply_convoy.encounter.no"));
        addLeaveOption();
    }

    static boolean wantsToHandle(Object target) {
        return target instanceof CampaignFleetAPI convoyFleet && ConvoyHostility.isPeaceful(convoyFleet) && ConvoyScript.convoyOf(convoyFleet) != null;
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
        dialog().addOptionSelectedText(optionData);
        if (!ATTACK.equals(optionData)) {
            dialog().dismiss();
            return;
        }
        ConvoyScript script = ConvoyScript.in(fleet.getContainingLocation());
        ConvoyState convoy = ConvoyScript.convoyOf(fleet);
        if (script != null && convoy != null) {
            script.turnHostile(convoy);
        }
        handOff(new FleetInteractionDialogPluginImpl());
    }
}
