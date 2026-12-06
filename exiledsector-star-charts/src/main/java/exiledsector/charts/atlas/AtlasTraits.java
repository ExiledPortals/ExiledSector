package exiledsector.charts.atlas;

import java.util.Set;

public record AtlasTraits(float distance, String regionId, String territoryId, String layoutId, Set<String> neighbourTerritoryIds, String specialId,
                          String infestationId) {

    public AtlasTraits {
        neighbourTerritoryIds = Set.copyOf(neighbourTerritoryIds);
    }
}
