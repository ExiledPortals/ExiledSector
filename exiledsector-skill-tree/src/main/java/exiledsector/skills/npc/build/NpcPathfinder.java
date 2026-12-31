package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.TreeReach;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.tags.SkillTags;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class NpcPathfinder {

    private final NpcBuildContext context;
    private final NpcFit fit;
    private final NpcNodeScoring scoring;
    private final NpcChoiceOptions choiceOptions;

    NpcPathfinder(NpcBuildContext context, NpcFit fit, NpcNodeScoring scoring) {
        this.context = context;
        this.fit = fit;
        this.scoring = scoring;
        this.choiceOptions = new NpcChoiceOptions(context);
    }

    NpcReach searchCurrentFit(int maxNodes) {
        return search(fit.currentInstalled(), maxNodes);
    }

    NpcReach search(Set<String> fitInstalled, int maxNodes) {
        ShipSkillData shipData = context.shipData();
        NpcFitState fitState = fit.stateFor(fitInstalled);
        Map<String, SkillType> pickedOptions = new HashMap<>();
        NpcNodeScoring.SearchScores scores = scoring.newSearchScores();
        Set<String> seeds = new TreeSet<>(shipData.getAllocatedNodeIds());
        seeds.removeAll(TreeReach.grantOnlyNodeIds(shipData, context.topology(), context.rootId()));
        TreeSearch treeSearch = TreeSearch.weighted(context.topology(), seeds,
                candidate -> traversable(candidate, fitState, pickedOptions, scores),
                this::jumpTarget,
                candidate -> scores.stepCost(candidate, pickedOptions.get(candidate.getId())), maxNodes);
        return new NpcReach(treeSearch, context, fitInstalled, pickedOptions, scores);
    }

    boolean placeable(NpcPathStep step, NpcFitState fitState) {
        return stillLegal(step.node(), step.option(), fitState) && fitState.allowsAllocating(step.node(), step.option());
    }

    private boolean traversable(SkillNode node, NpcFitState fitState, Map<String, SkillType> pickedOptions,
                                NpcNodeScoring.SearchScores scores) {
        if (context.shipData().isAllocated(node.getId()) || !inCoreVolume(node) && !context.opensVolume(node.getVolume())) {
            return false;
        }
        if (node.getType().getTier().isWormhole() || context.neverTaken(node.getType())) {
            return false;
        }
        SkillType chosenOption = choiceOptions.pick(node, fitState, pickedOptions, scores);
        if (node.getType().isChoice() && chosenOption == null) {
            return false;
        }
        return stillLegal(node, chosenOption, fitState);
    }

    private boolean stillLegal(SkillNode node, SkillType chosenOption, NpcFitState fitState) {
        SkillType effectiveType = AllocatedNode.planned(node, chosenOption).effectiveType();
        if (fitState.shieldInvested() && removesShield(effectiveType)) {
            return false;
        }
        boolean requiredByBuildaround = context.requiredTypeIds().contains(effectiveType.getId());
        if (!requiredByBuildaround && NpcGoalTier.isGoal(node.getType().getTier()) && context.momentum().conflicts(effectiveType)) {
            return false;
        }
        return fitState.allows(node, chosenOption);
    }

    private boolean removesShield(SkillType skillType) {
        for (SkillTypeEffect effect : skillType.effectsFor(context.profile().hullSize())) {
            if (effect.effect() == ShieldSkillEffect.REMOVE_SHIELD) {
                return true;
            }
        }
        return false;
    }

    private String jumpTarget(SkillNode node) {
        return ShipTreeLinks.wormholePartner(context.shipData(), node);
    }

    static boolean inCoreVolume(SkillNode node) {
        return node.getVolume() == null || SkillTags.CORE_VOLUME.equals(node.getVolume());
    }
}
