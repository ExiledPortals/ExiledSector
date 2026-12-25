package exiledsector.loot;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import exiledsector.CurrentDialog;

public final class CargoPodsLootTrigger extends BaseCampaignEventListener {

    public CargoPodsLootTrigger() {
        super(false);
    }

    @Override
    public void reportShownInteractionDialog(InteractionDialogAPI dialog) {
        SectorAPI sector = Global.getSector();
        if (sector != null && dialog != null && dialog.getInteractionTarget() instanceof CustomCampaignEntityAPI target
                && Entities.CARGO_PODS.equals(target.getCustomEntityType())) {
            sector.addTransientScript(new LootScreenTrigger.ClosingWatch(() -> CurrentDialog.isOpen(sector), LootTaken::report));
        }
    }
}
