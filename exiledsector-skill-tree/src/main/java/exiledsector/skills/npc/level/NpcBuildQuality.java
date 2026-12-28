package exiledsector.skills.npc.level;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

public enum NpcBuildQuality {
    LOW(0.5f, 0f, 1f, true),
    FACTION(1f, 0.5f, 2f, true),
    UNCAPPED(1f, 1.5f, 2.5f, false);

    public static final String MEMORY_KEY = "$exiledSector_npcBuildQuality";
    static final String OLD_UNCAPPED_NAME = "ELITE";

    private final float identityCutStrength;
    private final float powerWeight;
    private final float goalSharpness;
    private final boolean takesOffFocusNodes;

    NpcBuildQuality(float identityCutStrength, float powerWeight, float goalSharpness, boolean takesOffFocusNodes) {
        this.identityCutStrength = identityCutStrength;
        this.powerWeight = powerWeight;
        this.goalSharpness = goalSharpness;
        this.takesOffFocusNodes = takesOffFocusNodes;
    }

    public static NpcBuildQuality of(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return FACTION;
        }
        if (NpcFleetRules.isChartFleet(fleet)) {
            return UNCAPPED;
        }
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcBuildQuality stored = fleetMemory == null ? null : named(fleetMemory.getString(MEMORY_KEY));
        if (stored != null) {
            return stored;
        }
        NpcBuildQuality rolled = rolled(fleet);
        if (fleetMemory != null) {
            fleetMemory.set(MEMORY_KEY, rolled.name());
        }
        return rolled;
    }

    public static NpcBuildQuality rolled(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return FACTION;
        }
        if (NpcFleetRules.isChartFleet(fleet) || NpcFleetRules.isElite(fleet)) {
            return UNCAPPED;
        }
        return NpcFleetRules.isPirateFleet(fleet) ? LOW : FACTION;
    }

    public static NpcBuildQuality named(String qualityName) {
        if (OLD_UNCAPPED_NAME.equals(qualityName)) {
            return UNCAPPED;
        }
        for (NpcBuildQuality quality : values()) {
            if (quality.name().equals(qualityName)) {
                return quality;
            }
        }
        return null;
    }

    public boolean followsFocus() {
        return this != LOW;
    }

    public float cutToFraction(float fullCutFraction) {
        return 1f - (1f - fullCutFraction) * identityCutStrength;
    }

    public float powerMultiplier(float power) {
        return 1f + (power - 1f) * powerWeight;
    }

    public double sharpened(double weight) {
        return Math.pow(Math.max(0d, weight), goalSharpness);
    }

    public boolean takesOffFocusNodes() {
        return takesOffFocusNodes;
    }
}
