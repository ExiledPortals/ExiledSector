package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import exiledsector.charts.anomaly.debris.AnomalousDebris;
import exiledsector.charts.anomaly.debris.DormantFleetDialog;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.material.CraftingMaterials;

final class ExcavationCorruption {

    private ExcavationCorruption() {
    }

    static boolean offeredBy(AnomalyRun host, ExcavationTuning tuning, SectorEntityToken planet) {
        return host != null && tuning.corruptibleGuardians() && host.anomalyIds().contains(AnomalousDebris.ANOMALY_ID)
                && !ExcavationFleets.isHeld(planet);
    }

    static DormantFleetDialog.CorruptOption choice(boolean hasShips, CampaignFleetAPI playerFleet) {
        return DormantFleetDialog.options(hasShips, DormantFleetDialog.kernelsHeld(playerFleet)).corruption(1);
    }

    static void addOption(OptionPanelAPI options, String optionId, boolean hasShips, String noShipsKey, CampaignFleetAPI playerFleet) {
        DormantFleetDialog.CorruptOption choice = choice(hasShips, playerFleet);
        String itemName = Translation.gameText("material." + DormantFleetDialog.KERNEL_ID + ".name");
        options.addOption(I18n.forGameText(() -> Translation.msg("chart.anomaly.anomalous_debris.dialog.corrupt").arg("count", choice.cost())
                .arg("craftingItem", itemName).text()), optionId, Translation.gameText("chart.anomaly.excavation_sites.dialog.corruptTooltip"));
        options.setEnabled(optionId, choice.enabled());
        if (!hasShips) {
            options.setTooltip(optionId, Translation.gameText(noShipsKey));
        } else if (choice.blockedKey() != null) {
            options.setTooltip(optionId, I18n.forGameText(() -> Translation.msg(choice.blockedKey()).arg("count", choice.cost())
                    .arg("craftingItem", itemName).text()));
        }
    }

    static boolean pay(CampaignFleetAPI playerFleet) {
        if (playerFleet == null) {
            return false;
        }
        DormantFleetDialog.CorruptOption choice = choice(true, playerFleet);
        return choice.enabled() && CraftingMaterials.forPlayer(playerFleet.getCargo()).take(DormantFleetDialog.KERNEL_ID, choice.cost());
    }
}
