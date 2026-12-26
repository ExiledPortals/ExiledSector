package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

public final class PaperFleetLevelling {

    private static final int MAX_LEVELLING_PASSES = 200;

    private PaperFleetLevelling() {
    }

    public static void levelToTheEnd(CampaignFleetAPI fleet) {
        NpcFleetLeveller.FleetLevelling levelling = new NpcFleetLeveller.FleetLevelling(fleet);
        for (int pass = 0; pass < MAX_LEVELLING_PASSES; pass++) {
            if (levelling.levelFittedMembers(() -> true, false)) {
                return;
            }
        }
        throw new IllegalStateException("fleet " + fleet.getId() + " did not finish levelling in " + MAX_LEVELLING_PASSES + " passes");
    }

    public static void applyTree(MemoryAPI fleetMemory, FleetMemberAPI member, String treeTag) {
        NpcFleetLeveller.apply(fleetMemory, member, treeTag);
    }
}
