package exiledsector.skills.npc.level;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;

public enum NpcBuildQuality {
    LOW,
    FACTION,
    ELITE;

    static final float ELITE_SHARE = 1f;

    public static NpcBuildQuality of(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return FACTION;
        }
        if (NpcLevelCaps.isChartFleet(fleet) || NpcLevelCaps.eliteShare(fleet) >= ELITE_SHARE) {
            return ELITE;
        }
        return NpcLevelCaps.isLowLevel(fleet) ? LOW : FACTION;
    }

    public boolean followsFocus() {
        return this != LOW;
    }
}
