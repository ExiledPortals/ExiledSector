package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import exiledsector.PlayerFleet;
import exiledsector.skills.npc.inflate.NpcInflaterPlugin;

public class NpcFleetDialogListener extends BaseCampaignEventListener {

    private final NpcFleetSweepScript sweep;

    public NpcFleetDialogListener(NpcFleetSweepScript sweep) {
        super(false);
        this.sweep = sweep;
    }

    @Override
    public void reportShownInteractionDialog(InteractionDialogAPI dialog) {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (dialog == null || !(dialog.getInteractionTarget() instanceof CampaignFleetAPI targetFleet) || targetFleet == playerFleet) {
            return;
        }
        NpcInflaterPlugin.ensureTreesAround(targetFleet);
        sweep.queueAround(playerFleet);
    }
}
