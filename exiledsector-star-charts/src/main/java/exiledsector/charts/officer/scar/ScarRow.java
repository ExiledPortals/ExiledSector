package exiledsector.charts.officer.scar;

import exiledsector.skills.skilleffect.SkillEffect;

import java.util.ArrayList;
import java.util.List;

public record ScarRow(String id, ScarDetector detector, float threshold, List<Effect> effects, List<String> dModIds, int extraLevels) {

    public record Effect(HullFeature feature, SkillEffect effect, float magnitudePerStack) {

        public float magnitude(int stacks) {
            if (effect.isMultiplicative()) {
                return (float) ((Math.pow(1.0 + magnitudePerStack / 100.0, stacks) - 1.0) * 100.0);
            }
            if (effect.combinesAsReduction()) {
                return (float) ((1.0 - Math.pow(1.0 - magnitudePerStack / 100.0, stacks)) * 100.0);
            }
            return magnitudePerStack * stacks;
        }
    }

    public List<Effect> fittingEffects(HullFacts hull) {
        if (hull == null) {
            return List.of();
        }
        List<Effect> fitting = new ArrayList<>();
        for (Effect entry : effects) {
            if (entry.feature().fits(hull)) {
                fitting.add(entry);
            }
        }
        return fitting;
    }

    public boolean fits(HullFacts hull) {
        return effects.isEmpty() || !fittingEffects(hull).isEmpty();
    }

    public float score(ScarEvidence evidence) {
        if (detector == null || threshold <= 0f || evidence == null) {
            return 0f;
        }
        return detector.measure(evidence) / threshold;
    }
}
