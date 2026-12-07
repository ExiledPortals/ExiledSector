package exiledsector.charts.atlas;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TestAtlasRules {

    public static final AtlasUnlocks NO_UNLOCKS = new AtlasUnlocks(modId -> false, Set.of());
    public static final AtlasMemory NO_MEMORY = siteKey -> null;

    private final List<AtlasRegion> regions;
    private Map<String, Float> layoutWeights = Map.of("compact", 1f);
    private Map<String, Float> factionWeights = Map.of("pirates", 1f);
    private AtlasAnomalyChance voidRule = AtlasAnomalyChance.NEVER;
    private AtlasAnomalyChance anomalyRule = AtlasAnomalyChance.NEVER;
    private List<AtlasSpecial> specials = List.of();
    private List<AtlasAnomalyCandidate> anomalies = List.of();

    private TestAtlasRules(List<AtlasRegion> regions) {
        this.regions = regions;
    }

    public static TestAtlasRules over(List<AtlasRegion> regions) {
        return new TestAtlasRules(regions);
    }

    public static TestAtlasRules over(AtlasRegion... regions) {
        return new TestAtlasRules(List.of(regions));
    }

    public static AtlasRegion region(String id, float weight) {
        return region(id, weight, Map.of());
    }

    public static AtlasRegion region(String id, float weight, Map<String, Float> factionWeights) {
        return new AtlasRegion(id, weight, 0, "", "", Map.of(), factionWeights, Map.of());
    }

    public TestAtlasRules layoutWeights(Map<String, Float> layoutWeights) {
        this.layoutWeights = layoutWeights;
        return this;
    }

    public TestAtlasRules factionWeights(Map<String, Float> factionWeights) {
        this.factionWeights = factionWeights;
        return this;
    }

    public TestAtlasRules voidRule(AtlasAnomalyChance voidRule) {
        this.voidRule = voidRule;
        return this;
    }

    public TestAtlasRules anomalyRule(AtlasAnomalyChance anomalyRule) {
        this.anomalyRule = anomalyRule;
        return this;
    }

    public TestAtlasRules specials(List<AtlasSpecial> specials) {
        this.specials = specials;
        return this;
    }

    public TestAtlasRules anomalies(List<AtlasAnomalyCandidate> anomalies) {
        this.anomalies = anomalies;
        return this;
    }

    public AtlasRules build() {
        return new AtlasRules(regions, layoutWeights, factionWeights, voidRule, anomalyRule, specials, anomalies);
    }
}
