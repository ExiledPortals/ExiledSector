package exiledsector.skills.npc.theme;

import java.util.List;
import java.util.Map;

public record NpcFleetTheme(String id, Map<String, Float> factionWeights, Map<String, Float> volumeWeights, Map<String, Float> fleetTypeWeights,
                            Map<String, Float> roleWeights, Map<String, Float> weaponBias, Map<String, Float> treeFocus,
                            Map<String, Float> officerSkills, boolean allowsSafetyOverrides) {

    public static final List<String> WEAPON_BIAS_TAGS = List.of("long_range", "short_range", "point_defense", "anti_fighter", "strike", "burst",
            "sustain", "shield_pressure", "armour_cracking", "disable", "ballistic", "energy", "beam", "missile");

    public float weightFor(String factionId, String factionVolume, String fleetType) {
        float typeWeight = fleetType == null ? 0f : fleetTypeWeights.getOrDefault(fleetType, 0f);
        return typeWeight * factionWeight(factionId, factionVolume);
    }

    float factionWeight(String factionId, String factionVolume) {
        if (factionId == null) {
            return 0f;
        }
        Float listedWeight = factionWeights.get(factionId);
        if (listedWeight != null) {
            return listedWeight;
        }
        return factionVolume == null ? 0f : volumeWeights.getOrDefault(factionVolume, 0f);
    }
}
