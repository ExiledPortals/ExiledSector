package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CoreInteractionListener;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.RuleBasedInteractionDialogPluginImpl;
import exiledsector.i18n.Translation;
import exiledsector.ui.BaseDialogPlugin;

public abstract class AnomalyDialog extends BaseDialogPlugin {

    public static final String LEAVE = "exiledSector_anomalyLeave";

    protected final void addLeaveOption() {
        addLeaveOption(Translation.gameText("chart.wormhole.dialog.option.leave"), LEAVE);
    }

    public static void showLootThen(InteractionDialogAPI dialog, String titleKey, CargoAPI loot, Runnable afterwards) {
        dialog.getVisualPanel().showLoot(Translation.gameText(titleKey), loot, false, true, true, new CoreInteractionListener() {
            @Override
            public void coreUIDismissed() {
                afterwards.run();
            }
        });
    }

    protected final void showLootThen(String titleKey, CargoAPI loot, Runnable afterwards) {
        showLootThen(dialog(), titleKey, loot, afterwards);
    }

    protected final void continueAfter(ChartAnomaly self, SectorEntityToken site) {
        InteractionDialogPlugin next = ChartAnomalies.dialogAfter(self, site);
        handOff(next == null ? new RuleBasedInteractionDialogPluginImpl() : next);
    }
}
