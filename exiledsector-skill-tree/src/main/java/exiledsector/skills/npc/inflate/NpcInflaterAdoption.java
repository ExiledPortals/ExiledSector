package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import exiledsector.skills.npc.record.NpcTreeRecords;

public final class NpcInflaterAdoption {

    private NpcInflaterAdoption() {
    }

    public static void adoptAll(SectorAPI sector) {
        for (LocationAPI location : sector.getAllLocations()) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                adopt(fleet);
            }
        }
    }

    public static void adopt(CampaignFleetAPI fleet) {
        FleetInflater inflater = fleet == null ? null : fleet.getInflater();
        if (inflater == null || inflater.getClass() != DefaultFleetInflater.class || keepsItsLevelledBuilds(fleet)) {
            return;
        }
        if (((DefaultFleetInflater) inflater).getParams() instanceof DefaultFleetInflaterParams params && NpcWeaponStep.appliesTo(fleet, params.factionId)) {
            fleet.setInflater(new NpcFleetInflater(params));
        }
    }

    public static boolean keepsItsLevelledBuilds(CampaignFleetAPI fleet) {
        return !NpcTreeRecords.peek(fleet.getMemoryWithoutUpdate()).isEmpty();
    }
}
