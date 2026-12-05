package exiledsector.charts.phasing;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

public record PhasedPlanetTrait(String id, String conditionId, float weight, Map<String, Float> regionMultipliers,
                                Map<String, Float> anomalyMultipliers, Set<String> guaranteedRegions, Set<String> guaranteedAnomalies,
                                Set<String> excludes) {

    public PhasedPlanetTrait {
        regionMultipliers = regionMultipliers == null ? Map.of() : Map.copyOf(regionMultipliers);
        anomalyMultipliers = anomalyMultipliers == null ? Map.of() : Map.copyOf(anomalyMultipliers);
        guaranteedRegions = guaranteedRegions == null ? Set.of() : Set.copyOf(guaranteedRegions);
        guaranteedAnomalies = guaranteedAnomalies == null ? Set.of() : Set.copyOf(guaranteedAnomalies);
        excludes = excludes == null ? Set.of() : Set.copyOf(excludes);
    }

    public PhasedPlanetTrait(String id, String conditionId, float weight, Map<String, Float> regionMultipliers,
                             Map<String, Float> anomalyMultipliers, Set<String> excludes) {
        this(id, conditionId, weight, regionMultipliers, anomalyMultipliers, Set.of(), Set.of(), excludes);
    }

    public float weightFor(String regionId, Collection<String> anomalyIds) {
        float rolledWeight = weight;
        if (regionId != null) {
            rolledWeight *= regionMultipliers.getOrDefault(regionId, 1f);
        }
        if (anomalyIds != null) {
            for (String anomalyId : anomalyIds) {
                rolledWeight *= anomalyMultipliers.getOrDefault(anomalyId, 1f);
            }
        }
        return Math.max(0f, rolledWeight);
    }

    public boolean guaranteedIn(String regionId, Collection<String> anomalyIds) {
        if (regionId != null && guaranteedRegions.contains(regionId)) {
            return true;
        }
        return anomalyIds != null && anomalyIds.stream().anyMatch(guaranteedAnomalies::contains);
    }

    public boolean conflictsWith(PhasedPlanetTrait other) {
        return excludes.contains(other.id()) || other.excludes().contains(id);
    }
}
