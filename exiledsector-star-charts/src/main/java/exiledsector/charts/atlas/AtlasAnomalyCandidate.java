package exiledsector.charts.atlas;

import exiledsector.charts.anomaly.ExclusiveAnomaly;

import java.util.Set;

public record AtlasAnomalyCandidate(String id, float weight, String requiredMod, boolean replacesStar, Set<String> excludes, Weighting weighting,
                                    AtlasAnomalyChance ownChance, Set<String> biomes) implements ExclusiveAnomaly {

    @FunctionalInterface
    public interface Weighting {
        float weightFor(AtlasTraits traits, float weight);
    }

    public AtlasAnomalyCandidate {
        weight = Math.max(0f, weight);
        requiredMod = requiredMod == null ? "" : requiredMod;
        excludes = excludes == null ? Set.of() : Set.copyOf(excludes);
        weighting = weighting == null ? (traits, base) -> base : weighting;
        biomes = biomes == null ? Set.of() : Set.copyOf(biomes);
    }

    public AtlasAnomalyChance chanceRule(AtlasAnomalyChance shared) {
        return ownChance == null ? shared : ownChance;
    }

    public AtlasAnomalyChance chanceRule(AtlasAnomalyChance shared, AtlasEffects treeEffects) {
        AtlasAnomalyChance rule = chanceRule(shared);
        float increasedPercent = treeEffects.atlasChancePercent(id);
        return increasedPercent == 0f || rule == null ? rule : rule.increasedBy(increasedPercent);
    }

    public boolean placedPerBiome() {
        return !biomes.isEmpty();
    }
}
