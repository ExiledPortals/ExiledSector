package exiledsector.effects;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.theme.NpcFleetThemeRoll;

import java.util.ArrayList;
import java.util.List;

public class NpcFleetThemeListener extends BaseCampaignEventListener implements EveryFrameScript {

    private final List<CampaignFleetAPI> spawnedFleets = new ArrayList<>();

    public NpcFleetThemeListener() {
        super(false);
    }

    public static void register(SectorAPI sector) {
        NpcFleetThemeListener listener = new NpcFleetThemeListener();
        sector.addTransientListener(listener);
        sector.addTransientScript(listener);
    }

    @Override
    public void reportFleetSpawned(CampaignFleetAPI fleet) {
        if (fleet != null && !fleet.isPlayerFleet()) {
            spawnedFleets.add(fleet);
        }
    }

    @Override
    public void advance(float amount) {
        if (spawnedFleets.isEmpty()) {
            return;
        }
        List<CampaignFleetAPI> settled = new ArrayList<>(spawnedFleets);
        spawnedFleets.clear();
        if (!NpcTreeConfig.isEnabled()) {
            return;
        }
        for (CampaignFleetAPI fleet : settled) {
            if (fleet.isAlive() && fleet.getContainingLocation() != null) {
                NpcFleetThemeRoll.rollAndName(fleet);
                NpcEliteShips.pickAtSpawn(fleet);
            }
        }
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }
}
