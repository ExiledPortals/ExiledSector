package exiledsector.effectsource.module;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.DamageTakenCaps;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.StationModuleSkillEffect;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.hullmod.InstalledHullMods;
import exiledsector.effectsource.ModuleLinks;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.SkillTreeEffectSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

public final class ModuleTreeShare {

    private static final Object AFFINITY_BONUS_RATIOS_KEY = new Object();
    private static final Object MODULE_AFFINITY_ORIGIN = new Object();
    private static final Map<StationModuleSkillEffect, SkillEffect> MODULE_BONUS_TARGETS = Map.of(
            StationModuleSkillEffect.MODULE_HULL_PERCENT, DefenseSkillEffect.HULL_PERCENT,
            StationModuleSkillEffect.MODULE_ARMOR_PERCENT, DefenseSkillEffect.ARMOR_PERCENT);

    private record FlatScalesKey(HullSize moduleHullSize) {
    }

    private ModuleTreeShare() {
    }

    public static Map<SkillEffect, Float> moduleTotals(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        float share = share(parentContext);
        if (share > 0f) {
            List<SkillTreeEffectSource.NodeEffects> nodeEffects = SkillTreeEffectSource.nodeEffects(parentTree);
            HullSize moduleHullSize = ModuleLinks.moduleHullSize(moduleVariant, parentTree.hullSize());
            Map<String, Map<SkillEffect, Float>> flatScales = parentTree.derived(new FlatScalesKey(moduleHullSize),
                    () -> flatScales(nodeEffects, parentTree.hullSize(), moduleHullSize, rawEffects(parentContext.shipData())));
            totals.putAll(sharedTotals(nodeEffects, integratedNodeIds(parentContext),
                    parentTree.derived(AFFINITY_BONUS_RATIOS_KEY, () -> AffinitySteps.resolvedBonusRatios(parentTree.contributions())),
                    parentTree.hullSize(), moduleVariant, flatScales, share));
        }
        Map<SkillEffect, Float> parentTotals = parentTree.permanentTotals();
        MODULE_BONUS_TARGETS.forEach((moduleBonus, moduleStat) -> {
            float moduleBonusTotal = parentTotals.getOrDefault(moduleBonus, 0f);
            if (moduleBonusTotal != 0f) {
                totals.merge(moduleStat, moduleBonusTotal, (total, bonus) -> EffectTotals.combined(moduleStat, total, bonus));
            }
        });
        return totals;
    }

    public static float share(ShipEffectContext parentContext) {
        return ModuleShareSetting.shareFor(parentContext.member() != null && parentContext.member().isStation());
    }

    public static List<String> providedHullModIds(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        if (share(parentContext) < 1f) {
            return List.of();
        }
        Set<String> integratedNodeIds = integratedNodeIds(parentContext);
        Set<String> provided = new LinkedHashSet<>();
        for (SkillTreeEffectSource.NodeEffects node : SkillTreeEffectSource.nodeEffects(parentTree)) {
            boolean integrated = integratedNodeIds.contains(node.node().node().getId());
            if (reachesModules(node.node(), parentTree.hullSize(), integrated) && !hasOwnCopy(moduleVariant, node.node())) {
                provided.addAll(node.node().effectiveType().getOwnHullModIds());
            }
        }
        return List.copyOf(provided);
    }

    static boolean reachesModules(AllocatedNode node, HullSize parentHullSize, boolean integrated) {
        SkillType type = node.effectiveType();
        return type.sharesWithModules(parentHullSize, integrated)
                && type.effectsFor(parentHullSize, integrated).stream().anyMatch(effect -> effect.effect().moduleShare().isShared());
    }

    private static BiFunction<AllocatedNode, HullSize, List<SkillTypeEffect>> rawEffects(ShipSkillData parentData) {
        return parentData == null ? (node, hullSize) -> List.of() : (node, hullSize) -> AllocatedSkillEffects.treeEffects(parentData, node, hullSize);
    }

    static Map<String, Map<SkillEffect, Float>> flatScales(List<SkillTreeEffectSource.NodeEffects> nodeEffects, HullSize parentHullSize,
                                                         HullSize moduleHullSize, BiFunction<AllocatedNode, HullSize, List<SkillTypeEffect>> rawEffects) {
        if (moduleHullSize == parentHullSize) {
            return Map.of();
        }
        Map<String, Map<SkillEffect, Float>> scales = new HashMap<>();
        for (SkillTreeEffectSource.NodeEffects node : nodeEffects) {
            if (node.effects().stream().noneMatch(effect -> isFlat(effect.effect()))) {
                continue;
            }
            Map<SkillEffect, Float> atParentSize = flatSums(rawEffects.apply(node.node(), parentHullSize));
            Map<SkillEffect, Float> atModuleSize = flatSums(rawEffects.apply(node.node(), moduleHullSize));
            Map<SkillEffect, Float> nodeScales = new HashMap<>();
            atParentSize.forEach((effect, parentSum) -> {
                float scale = atModuleSize.getOrDefault(effect, 0f) / parentSum;
                if (scale != 1f) {
                    nodeScales.put(effect, scale);
                }
            });
            if (!nodeScales.isEmpty()) {
                scales.put(node.node().node().getId(), Map.copyOf(nodeScales));
            }
        }
        return scales;
    }

    private static Map<SkillEffect, Float> flatSums(List<SkillTypeEffect> effects) {
        Map<SkillEffect, Float> sums = new HashMap<>();
        for (SkillTypeEffect effect : effects) {
            if (isFlat(effect.effect())) {
                sums.merge(effect.effect(), effect.magnitude(), Float::sum);
            }
        }
        sums.values().removeIf(sum -> sum == 0f);
        return sums;
    }

    private static boolean isFlat(SkillEffect effect) {
        return effect.statMode() == StatMode.FLAT;
    }

    private static Set<String> integratedNodeIds(ShipEffectContext parentContext) {
        return parentContext.shipData() == null ? Set.of() : Set.copyOf(parentContext.shipData().getIntegratedNodeIds());
    }

    static Map<SkillEffect, Float> sharedTotals(List<SkillTreeEffectSource.NodeEffects> nodeEffects, Set<String> integratedNodeIds,
                                                Map<SkillEffect, Float> affinityBonusRatios,
                                                HullSize hullSize, ShipVariantAPI moduleVariant,
                                                Map<String, Map<SkillEffect, Float>> flatScales, float share) {
        Map<SkillEffect, Float> sums = new LinkedHashMap<>();
        List<SkillTypeEffect> affinityFeeders = new ArrayList<>();
        for (SkillTreeEffectSource.NodeEffects node : nodeEffects) {
            String nodeId = node.node().node().getId();
            boolean integrated = integratedNodeIds.contains(nodeId);
            boolean nodeShares = node.node().effectiveType().sharesWithModules(hullSize, integrated) && !hasOwnCopy(moduleVariant, node.node());
            Map<SkillEffect, Float> nodeFlatScales = flatScales.getOrDefault(nodeId, Map.of());
            for (SkillTypeEffect effect : nodeShares ? node.effects() : node.socketedEffects()) {
                if (effect.effect().moduleShare().isShared()) {
                    sums.merge(effect.effect(), effect.magnitude() * nodeFlatScales.getOrDefault(effect.effect(), 1f),
                            (total, magnitude) -> EffectTotals.combined(effect.effect(), total, magnitude));
                } else if (AffinitySteps.feedsAffinityTotals(effect.effect())) {
                    affinityFeeders.add(effect);
                }
            }
        }
        Map<SkillEffect, Float> affinityTotals = AffinitySteps.totals(
                List.of(EffectContribution.scaledPermanent(MODULE_AFFINITY_ORIGIN, "", affinityFeeders)));
        for (SkillTypeEffect bonus : AffinitySteps.bonuses(affinityTotals)) {
            if (bonus.effect().moduleShare().isShared()) {
                sums.merge(bonus.effect(), bonus.magnitude() * affinityBonusRatios.getOrDefault(bonus.effect(), 1f),
                        (total, magnitude) -> EffectTotals.combined(bonus.effect(), total, magnitude));
            }
        }
        Map<SkillEffect, Float> totals = EffectTotals.permanentTotals(sums);
        Map<SkillEffect, Float> capped = DamageTakenCaps.capped(totals, DamageTakenCaps.reachedBy(totals));
        capped.replaceAll((effect, total) -> total * share);
        return capped;
    }

    private static boolean hasOwnCopy(ShipVariantAPI moduleVariant, AllocatedNode node) {
        for (String hullModId : node.exclusiveHullModIds()) {
            if (InstalledHullMods.hasHullModOfItsOwn(moduleVariant, hullModId)) {
                return true;
            }
        }
        return false;
    }
}
