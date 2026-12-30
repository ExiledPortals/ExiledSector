package exiledsector.skills.npc.elitefleet;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record NpcElitePlan(String id, float techPosition, Map<String, Float> weaponWeights, Map<String, Float> roleWeights,
                           Map<String, Float> weaponBias, Map<String, Float> treeFocus, Map<String, Float> officerSkills, Float splashChance,
                           Map<String, Float> auraWeights) {
    public static final float TECH_REACH = 20f;
    public static final List<String> WEAPON_BIAS_TAGS = List.of("long_range", "short_range", "point_defense", "anti_fighter", "strike", "burst",
            "sustain", "shield_pressure", "armour_cracking", "disable", "ballistic", "energy", "beam", "missile");

    public NpcElitePlan {

        weaponWeights = Map.copyOf(weaponWeights);
        roleWeights = Map.copyOf(roleWeights);
        weaponBias = Map.copyOf(weaponBias);
        treeFocus = Map.copyOf(treeFocus);
        officerSkills = Map.copyOf(officerSkills);
        auraWeights = Collections.unmodifiableMap(new LinkedHashMap<>(auraWeights));
    }

    public boolean reaches(Float factionTechPosition) {
        return factionTechPosition != null && Math.abs(techPosition - factionTechPosition) <= TECH_REACH;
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
