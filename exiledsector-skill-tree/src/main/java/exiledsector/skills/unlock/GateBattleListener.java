package exiledsector.skills.unlock;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;

public final class GateBattleListener extends BaseCampaignEventListener {

    public GateBattleListener() {
        super(false);
    }

    @Override
    public void reportPlayerEngagement(EngagementResultAPI result) {
        if (result == null) {
            return;
        }
        SectorAPI sector = Global.getSector();
        for (FactionEncounterGate gate : FactionEncounterGate.ALL) {
            gate.recordBattle(sector, result.getBattle(), result.didPlayerWin());
        }
        for (DefeatedHullGate gate : DefeatedHullGate.ALL) {
            gate.recordBattle(sector, result);
        }
    }
}
