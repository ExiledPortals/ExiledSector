package exiledsector.skills.npc.level;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.skills.skilleffect.render.Fade;

import java.util.Random;
import java.util.function.Supplier;

public enum NpcBuildQuality {
    LOW(0.5f, 0f, 1f, true, 0.25f),
    FACTION(1f, 0.5f, 2f, true, 0.5f),
    ELITE(1f, 1.5f, 2.5f, false, 1f);

    public static final String MEMORY_KEY = "$exiledSector_npcBuildQuality";

    private final float identityCutStrength;
    private final float powerWeight;
    private final float goalSharpness;
    private final boolean takesOffFocusNodes;
    private final float officerRepickShare;

    NpcBuildQuality(float identityCutStrength, float powerWeight, float goalSharpness, boolean takesOffFocusNodes, float officerRepickShare) {
        this.identityCutStrength = identityCutStrength;
        this.powerWeight = powerWeight;
        this.goalSharpness = goalSharpness;
        this.takesOffFocusNodes = takesOffFocusNodes;
        this.officerRepickShare = officerRepickShare;
    }

    public static NpcBuildQuality of(CampaignFleetAPI fleet, Supplier<Random> eliteRoll) {
        if (fleet == null) {
            return FACTION;
        }
        if (NpcLevelCaps.isChartFleet(fleet)) {
            return ELITE;
        }
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcBuildQuality stored = fleetMemory == null ? null : named(fleetMemory.getString(MEMORY_KEY));
        if (stored != null) {
            return stored;
        }
        NpcBuildQuality rolled = rolled(fleet, eliteRoll);
        if (fleetMemory != null) {
            fleetMemory.set(MEMORY_KEY, rolled.name());
        }
        return rolled;
    }

    public static NpcBuildQuality rolled(CampaignFleetAPI fleet, Supplier<Random> eliteRoll) {
        if (fleet == null) {
            return FACTION;
        }
        if (NpcLevelCaps.isChartFleet(fleet)) {
            return ELITE;
        }
        NpcBuildQuality levelQuality = NpcLevelCaps.isLowLevel(fleet) ? LOW : FACTION;
        float eliteChance = eliteChance(NpcLevelCaps.eliteShare(fleet));
        boolean elite = eliteChance >= 1f || eliteChance > 0f && eliteRoll.get().nextFloat() < eliteChance;
        return elite ? ELITE : levelQuality;
    }

    static NpcBuildQuality named(String qualityName) {
        for (NpcBuildQuality quality : values()) {
            if (quality.name().equals(qualityName)) {
                return quality;
            }
        }
        return null;
    }

    public static float eliteChance(float eliteShare) {
        float share = Fade.unit(eliteShare);
        return share * share;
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

    public float officerRepickShare() {
        return officerRepickShare;
    }
}
