package exiledsector.skills.npc.role;

import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public record NpcRole(String id, Map<String, Float> focus, Map<NpcRoleFact, Float> fit, List<String> payoffTypeIds,
                      List<String> complementRoleIds, List<String> officerIntents, String jobId, boolean criticalStrikePayoffs) {

    public NpcRole(String id, Map<String, Float> focus, Map<NpcRoleFact, Float> fit, List<String> payoffTypeIds,
                   List<String> complementRoleIds, List<String> officerIntents, String jobId) {
        this(id, focus, fit, payoffTypeIds, complementRoleIds, officerIntents, jobId, false);
    }

    public NpcRole {
        focus = Collections.unmodifiableMap(new TreeMap<>(focus));
        Map<NpcRoleFact, Float> orderedFit = new EnumMap<>(NpcRoleFact.class);
        orderedFit.putAll(fit);
        fit = Collections.unmodifiableMap(orderedFit);
        payoffTypeIds = List.copyOf(payoffTypeIds);
        complementRoleIds = List.copyOf(complementRoleIds);
        officerIntents = List.copyOf(officerIntents);
    }

    public float fitFor(ShipProfile profile, NpcWeaponShare weaponShare) {
        float fitScore = 0f;
        for (Map.Entry<NpcRoleFact, Float> entry : fit.entrySet()) {
            fitScore += entry.getValue() * entry.getKey().valueFor(profile, weaponShare);
        }
        return Math.max(0f, fitScore);
    }

    public float fitFor(ShipProfile profile, NpcWeaponShare weaponShare, boolean fastHull) {
        float fitScore = fitFor(profile, weaponShare);
        return fastHull && ledBy(NpcMobility.MOBILITY_TAG) ? fitScore * NpcMobility.FAST_HULL_FRACTION : fitScore;
    }

    public boolean ledBy(String tag) {
        Float tagWeight = focus.get(tag);
        return tagWeight != null && tagWeight > 0f && focus.values().stream().allMatch(weight -> weight <= tagWeight);
    }

    public boolean isPayoff(String typeId) {
        return payoffTypeIds.contains(typeId);
    }

    public Set<String> focusKeys() {
        Set<String> keys = new TreeSet<>();
        focus.forEach((tag, weight) -> {
            if (weight > 0f) {
                keys.add(tag);
            }
        });
        return keys;
    }
}
