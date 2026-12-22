package exiledsector.skills.npc.elitefleet;

import java.util.List;
import java.util.Map;

public record NpcElitePlan(String id, Map<String, Float> factionWeights, Map<String, Float> volumeWeights, Map<String, Float> weaponWeights,
                           Map<String, Float> roleWeights,
                           Map<String, Float> weaponBias, Map<String, Float> treeFocus, Map<String, Float> officerSkills,
                           boolean allowsSafetyOverrides) {

    public static final String ANY_FACTION = "any";
    public static final List<String> WEAPON_BIAS_TAGS = List.of("long_range", "short_range", "point_defense", "anti_fighter", "strike", "burst",
            "sustain", "shield_pressure", "armour_cracking", "disable", "ballistic", "energy", "beam", "missile");

    public NpcElitePlan {
        factionWeights = Map.copyOf(factionWeights);
        volumeWeights = Map.copyOf(volumeWeights);
        weaponWeights = Map.copyOf(weaponWeights);
        roleWeights = Map.copyOf(roleWeights);
        weaponBias = Map.copyOf(weaponBias);
        treeFocus = Map.copyOf(treeFocus);
        officerSkills = Map.copyOf(officerSkills);
    }

    public float weightFor(String factionId, String factionVolume, boolean automatedFaction) {
        if (factionId == null) {
            return 0f;
        }
        Float listedWeight = factionWeights.get(factionId);
        if (listedWeight != null) {
            return listedWeight;
        }
        Float volumeWeight = factionVolume == null ? null : volumeWeights.get(factionVolume);
        if (volumeWeight != null) {
            return volumeWeight;
        }
        return automatedFaction ? 0f : factionWeights.getOrDefault(ANY_FACTION, 0f);
    }

    public boolean rollsForAnyFaction() {
        return factionWeights.getOrDefault(ANY_FACTION, 0f) > 0f;
    }

    public float weaponWeight(String weaponId) {
        Float weight = weaponWeights.get(weaponId);
        return weight == null ? 0f : weight;
    }

    public boolean keepsOut(String weaponId) {
        Float weight = weaponWeights.get(weaponId);
        return weight != null && weight <= 0f;
    }
}
