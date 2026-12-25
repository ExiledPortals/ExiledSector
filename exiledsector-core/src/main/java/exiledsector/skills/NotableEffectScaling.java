package exiledsector.skills;

import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

public record NotableEffectScaling(int notables) implements EffectBacking {

    @Override
    public boolean supportsTemporaryGating() {
        return false;
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return EffectText.signed(effect, magnitude).arg("notables", notables).styled();
    }

    public static List<EffectContribution> withScaledNotables(List<EffectContribution> contributions) {
        float percent = 0f;
        int notables = 0;
        for (EffectContribution contribution : contributions) {
            if (!contribution.permanent()) {
                continue;
            }
            for (SkillTypeEffect effect : contribution.effects()) {
                NotableEffectScaling scaling = scalingOf(effect.effect());
                if (scaling != null) {
                    percent += effect.magnitude();
                    notables = Math.max(notables, scaling.notables());
                }
            }
        }
        if (percent == 0f || notables <= 0) {
            return contributions;
        }
        Set<String> chosenNodeIds = chosenNotables(contributions, notables);
        float mult = Math.max(0f, 1f + percent / 100f);
        List<EffectContribution> scaled = new ArrayList<>(contributions.size());
        for (EffectContribution contribution : contributions) {
            boolean chosen = contribution.origin() instanceof PlacedNode node && node.notable() && chosenNodeIds.contains(node.nodeId());
            scaled.add(chosen ? scaled(contribution, mult) : contribution);
        }
        return scaled;
    }

    static Set<String> chosenNotables(List<EffectContribution> contributions, int notables) {
        Set<String> notableNodeIds = new TreeSet<>();
        for (EffectContribution contribution : contributions) {
            if (contribution.origin() instanceof PlacedNode node && node.notable() && contribution.effects().stream().anyMatch(NotableEffectScaling::scales)) {
                notableNodeIds.add(node.nodeId());
            }
        }
        List<String> ordered = new ArrayList<>(notableNodeIds);
        if (ordered.size() <= notables) {
            return notableNodeIds;
        }
        Collections.shuffle(ordered, new Random(ordered.hashCode()));
        return Set.copyOf(ordered.subList(0, notables));
    }

    private static NotableEffectScaling scalingOf(SkillEffect effect) {
        return effect instanceof BackedSkillEffect backed && backed.backing() instanceof NotableEffectScaling scaling ? scaling : null;
    }

    private static boolean scales(SkillTypeEffect effect) {
        SkillEffect skillEffect = effect.effect();
        return skillEffect.statMode() != null && scalingOf(skillEffect) == null && !effect.isDrawback()
                && !NpcBonusScaling.UNSCALED_EFFECTS.contains(skillEffect.name());
    }

    static float scaledMagnitude(SkillTypeEffect effect, float mult) {
        if (!scales(effect)) {
            return effect.magnitude();
        }
        return effect.magnitude() * NpcBonusScaling.factor(effect.effect().statMode(), effect.magnitude(), mult);
    }

    private static EffectContribution scaled(EffectContribution contribution, float mult) {
        List<SkillTypeEffect> effects = new ArrayList<>(contribution.effects().size());
        for (SkillTypeEffect effect : contribution.effects()) {
            effects.add(new SkillTypeEffect(effect.effect(), scaledMagnitude(effect, mult)));
        }
        return contribution.withEffects(Collections.unmodifiableList(effects));
    }
}
