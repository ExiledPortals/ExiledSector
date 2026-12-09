package exiledsector.skills.npc.build;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTreeLinks;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class NpcPathfinder {

    private final NpcBuildContext context;
    private final NpcFit fit;
    private final NpcFactionVolume factionVolume;
    private final NpcNodeScoring scoring;
    private final NpcChoiceOptions choiceOptions;

    NpcPathfinder(NpcBuildContext context, NpcFit fit, NpcFactionVolume factionVolume, NpcNodeScoring scoring) {
        this.context = context;
        this.fit = fit;
        this.factionVolume = factionVolume;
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
        seeds.removeAll(ShipTrees.grantOnlyNodeIds(shipData, context.topology(), context.rootId()));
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
        if (context.shipData().isAllocated(node.getId()) || !factionVolume.allows(node.getVolume())) {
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
        if (NpcGoalTier.isGoal(node.getType().getTier()) && context.momentum().conflicts(effectiveType)) {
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
        String partnerId = ShipTreeLinks.wormholePartner(context.shipData(), node);
        return partnerId != null ? partnerId : factionVolume.exitThrough(node);
    }
}
