package exiledsector.skills.npc.plan;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record NpcAuraRule(int auraCount, int shipCount, Map<String, Float> auraWeights) {

    public static final int MAX_AURAS = 3;
    public static final int DEFAULT_SHIPS = 1;
    public static final NpcAuraRule NONE = new NpcAuraRule(0, 0, Map.of());

    public NpcAuraRule {
        auraWeights = Collections.unmodifiableMap(new LinkedHashMap<>(auraWeights));
    }

    public boolean grantsAuras() {
        return auraCount > 0 && shipCount > 0;
    }

    public Map<String, Float> weightsOr(Map<String, Float> elitePlanAuraWeights) {
        return auraWeights.isEmpty() ? elitePlanAuraWeights : auraWeights;
    }
}
