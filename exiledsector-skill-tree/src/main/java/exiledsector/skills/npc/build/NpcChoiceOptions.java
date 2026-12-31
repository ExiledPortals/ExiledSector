package exiledsector.skills.npc.build;

import exiledsector.data.WeightedPick;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.scoring.NpcStationNodes;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcChoiceOptions {

    private final NpcBuildContext context;
    private final Set<SkillEffect> rootAffinities;
    private final Map<SkillType, Boolean> rootAffinityByOption = new HashMap<>();

    NpcChoiceOptions(NpcBuildContext context) {
        this.context = context;
        SkillNode root = context.node(context.rootId());
        this.rootAffinities = root == null ? Set.of() : affinitiesOf(root.getType());
    }

    SkillType pick(SkillNode node, NpcFitState fitState, Map<String, SkillType> pickedOptions, NpcNodeScoring.SearchScores scores) {
        if (!node.getType().isChoice()) {
            return null;
        }
        SkillType pickedOption = pickedOptions.get(node.getId());
        if (pickedOption != null) {
            return pickedOption;
        }
        List<SkillType> options = usableOptions(node, fitState);
        pickedOption = WeightedPick.pickOrUniform(options, optionType -> scores.score(node, optionType), context.random());
        if (pickedOption != null) {
            pickedOptions.put(node.getId(), pickedOption);
        }
        return pickedOption;
    }

    private List<SkillType> usableOptions(SkillNode node, NpcFitState fitState) {
        ShipProfile profile = context.profile();
        List<SkillType> options = new ArrayList<>();
        for (String optionId : node.getType().getChoiceOptionIds()) {
            SkillType optionType = SkillTree.getType(optionId);
            if (optionType != null && NodeEligibility.optionProblem(node.getType(), optionId) == null && !context.neverTaken(optionType)
                    && optionType.allowsHullSize(profile.hullSize()) && fitState.allows(node, optionType)) {
                options.add(optionType);
            }
        }
        if (options.stream().anyMatch(optionType -> !NpcStationNodes.isWasted(optionType, profile))) {
            options.removeIf(optionType -> NpcStationNodes.isWasted(optionType, profile));
        }
        String buildaroundAffinity = context.affinity() == null ? null : context.affinity().tag();
        if (buildaroundAffinity != null && options.stream().anyMatch(optionType -> optionType.getTags().contains(buildaroundAffinity))) {
            options.removeIf(optionType -> !optionType.getTags().contains(buildaroundAffinity));
        } else if (options.stream().anyMatch(this::sharesRootAffinity)) {
            options.removeIf(optionType -> !sharesRootAffinity(optionType));
        }
        return options;
    }

    private boolean sharesRootAffinity(SkillType option) {
        return rootAffinityByOption.computeIfAbsent(option, type -> !Collections.disjoint(affinitiesOf(type), rootAffinities));
    }

    private static Set<SkillEffect> affinitiesOf(SkillType type) {
        Set<SkillEffect> affinities = new HashSet<>();
        for (SkillTypeEffect effect : type.getEffects()) {
            if (AffinitySteps.isAffinity(effect.effect())) {
                affinities.add(effect.effect());
            }
        }
        return affinities;
    }
}
