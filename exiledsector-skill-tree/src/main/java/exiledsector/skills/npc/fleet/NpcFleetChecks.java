package exiledsector.skills.npc.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.persistence.ShipSkillDataManager;

public final class NpcFleetChecks {

    private NpcFleetChecks() {
    }

    public static boolean isStation(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        return fleet.isStationMode() || memory != null && FleetTypes.BATTLESTATION.equals(memory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE));
    }

    public static boolean isPlayerShip(FleetMemberAPI member) {
        return member.getVariant().getPermaMods().contains(SkillTreeHullMod.ID) || ShipSkillDataManager.hasProgress(member.getId());
    }
}
