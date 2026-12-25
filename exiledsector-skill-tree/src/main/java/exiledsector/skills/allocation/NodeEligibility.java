package exiledsector.skills.allocation;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.Translation;
import exiledsector.items.custody.SystemSwapSockets;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.SystemSwaps;
import exiledsector.skills.tags.NodeRequirements;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipRequirement;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.skills.hullmod.LearnedPhantomConflicts;
import exiledsector.skills.shiptree.ItemCostLedger;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

public final class NodeEligibility {

    public enum Kind {
        LOCKED, INVALID_OPTION, WRONG_HULL_SIZE, UNMET_HULL_REQUIREMENT, UNMET_SHIP_REQUIREMENT, HULL_MOD_CONFLICT, LEARNED_CONFLICT,
        TYPE_CONFLICT, EFFECT_BLOCK, LOGISTICS_CAP, LOGISTICS_UNDOCKED, ITEM_COST
    }

    public record LogisticsRule(int cap, boolean changesAllowed) {

        public static LogisticsRule forShip(ShipSkillData data) {
            return new LogisticsRule(LogisticsNodes.cap(data), true);
        }

        public LogisticsRule withChangesAllowed(boolean allowed) {
            return allowed == changesAllowed ? this : new LogisticsRule(cap, allowed);
        }
    }

    public enum OptionProblem {
        UNEXPECTED, MISSING, INVALID
    }

    public record Block(Kind kind, String detail, SkillType conflictingType, SkillItemCost itemCost) {

        public Block(Kind kind, String detail, SkillType conflictingType) {
            this(kind, detail, conflictingType, null);
        }
    }

    public record Context(List<AllocatedNode> allocated, ShieldType shieldType, ShipFacts shipFacts, Predicate<SkillType> locked,
                          ShipProfile profile, ToDoubleFunction<String> heldItems, Predicate<SkillNode> gated, LogisticsRule logistics,
                          UnaryOperator<String> copyPartner, Set<String> campaignTypeIds, SystemSwapSources systemSwaps) {

        public Context {
            campaignTypeIds = campaignTypeIds == null ? Set.of() : Set.copyOf(campaignTypeIds);
            systemSwaps = systemSwaps == null ? SystemSwapSources.NONE : systemSwaps;
        }

        public Context(List<AllocatedNode> allocated, ShieldType shieldType, ShipFacts shipFacts, Predicate<SkillType> locked,
                       ShipProfile profile, ToDoubleFunction<String> heldItems, Predicate<SkillNode> gated, LogisticsRule logistics,
                       UnaryOperator<String> copyPartner, Set<String> campaignTypeIds) {
            this(allocated, shieldType, shipFacts, locked, profile, heldItems, gated, logistics, copyPartner, campaignTypeIds, null);
        }

        public Context(List<AllocatedNode> allocated, ShieldType shieldType, ShipFacts shipFacts, Predicate<SkillType> locked,
                       ShipProfile profile) {
            this(allocated, shieldType, shipFacts, locked, profile, null, null, null);
        }

        public Context(List<AllocatedNode> allocated, ShieldType shieldType, ShipFacts shipFacts, Predicate<SkillType> locked,
                       ShipProfile profile, ToDoubleFunction<String> heldItems, Predicate<SkillNode> gated, LogisticsRule logistics) {
            this(allocated, shieldType, shipFacts, locked, profile, heldItems, gated, logistics, null, null);
        }

        public Context withLogistics(LogisticsRule rule) {
            return new Context(allocated, shieldType, shipFacts, locked, profile, heldItems, gated, rule, copyPartner, campaignTypeIds,
                    systemSwaps);
        }

        public Context withCampaignTypes(Set<String> typeIds) {
            return new Context(allocated, shieldType, shipFacts, locked, profile, heldItems, gated, logistics, copyPartner, typeIds,
                    systemSwaps);
        }

        public Context withSystemSwaps(SystemSwapSources sources) {
            return new Context(allocated, shieldType, shipFacts, locked, profile, heldItems, gated, logistics, copyPartner, campaignTypeIds,
                    sources);
        }

        public Context withLogisticsChangesAllowed(boolean allowed) {
            return logistics == null ? this : withLogistics(logistics.withChangesAllowed(allowed));
        }

        public static Context forShip(ShipSkillData data, ShipFacts shipFacts, ToDoubleFunction<String> heldItems) {
            return forShip(data, shipFacts, SkillTypeUnlockStatus.lockedFor(data), heldItems);
        }

        public static Context forShip(ShipSkillData data, ShipFacts shipFacts, Predicate<SkillType> locked, ToDoubleFunction<String> heldItems) {
            DoctrineOverrides.bindShipFacts(data, () -> shipFacts);
            return of(data, shipFacts, locked, heldItems);
        }

        public static Context of(ShipSkillData data, ShipFacts shipFacts, Predicate<SkillType> locked, ToDoubleFunction<String> heldItems) {
            return new Context(AllocatedNode.of(data), currentShieldType(data, shipFacts.hullSize(), shipFacts.hullShieldType()), shipFacts, locked,
                    null, heldItems, node -> NodeGates.isLocked(node, data), LogisticsRule.forShip(data),
                    nodeId -> DoctrineOverrides.layer(data).copyPartner(nodeId), null, SystemSwapSockets.sources(data, shipFacts.hullSize()));
        }

        public Context excluding(String nodeId, ShipSkillData data) {
            List<AllocatedNode> remaining = allocated.stream().filter(existing -> !existing.node().getId().equals(nodeId)).toList();
            ShieldType remainingShieldType = ShieldSkillEffect.resolveDisplayShieldType(shipFacts.hullShieldType(),
                    AllocatedSkillEffects.forNodes(data, remaining, shipFacts.hullSize()));
            SkillItemCost refund = ItemCostLedger.paidItemCost(data, nodeId);
            ToDoubleFunction<String> heldAfterRefund = refund == null || heldItems == null ? heldItems
                    : itemId -> heldItems.applyAsDouble(itemId) + (itemId.equals(refund.itemId()) ? refund.quantity() : 0f);
            return new Context(remaining, remainingShieldType, shipFacts, locked, profile, heldAfterRefund, gated, logistics, copyPartner,
                    campaignTypeIds, systemSwaps);
        }
    }

    public record SystemSwapSources(Set<String> swappingSocketIds, Set<String> silencedNodeIds) {

        static final SystemSwapSources NONE = new SystemSwapSources(Set.of(), Set.of());

        public SystemSwapSources {
            swappingSocketIds = Set.copyOf(swappingSocketIds);
            silencedNodeIds = Set.copyOf(silencedNodeIds);
        }

        boolean swaps(String nodeId, List<SkillTypeEffect> nodeEffects) {
            return !silencedNodeIds.contains(nodeId) && (SystemSwaps.anySwap(nodeEffects) || swappingSocketIds.contains(nodeId));
        }
    }

    private NodeEligibility() {
    }

    public static Block check(SkillNode node, SkillType option, Context context) {
        return check(node, option, context, candidate -> firstConflict(candidate, context.allocated()));
    }

    static AllocatedNode firstConflict(AllocatedNode candidate, List<AllocatedNode> allocated) {
        for (AllocatedNode existing : allocated) {
            if (existing.isExclusiveWith(candidate)) {
                return existing;
            }
        }
        return null;
    }

    static Block check(SkillNode node, SkillType option, Context context, UnaryOperator<AllocatedNode> conflictFor) {
        OptionProblem optionProblem = optionProblem(node.getType(), option == null ? null : option.getId());
        if (optionProblem == OptionProblem.MISSING) {
            return new Block(Kind.INVALID_OPTION, optionProblem.name(), null);
        }
        AllocatedNode candidate = AllocatedNode.planned(node, option);
        boolean typeLocked = context.locked() != null && (context.locked().test(node.getType()) || context.locked().test(candidate.effectiveType()));
        if (typeLocked || context.gated() != null && context.gated().test(node)) {
            return new Block(Kind.LOCKED, null, null);
        }
        if (optionProblem != null) {
            return new Block(Kind.INVALID_OPTION, optionProblem.name(), null);
        }
        ShipFacts shipFacts = context.shipFacts();
        HullSize hullSize = shipFacts.hullSize();
        if (!node.getType().allowsHullSize(hullSize) || !candidate.effectiveType().allowsHullSize(hullSize)) {
            return new Block(Kind.WRONG_HULL_SIZE, null, null);
        }
        Set<String> effectiveTags = node.effectiveTags(option);
        String unmetRequirement = NodeRequirements.firstUnmetHullRequirement(effectiveTags, shipFacts);
        if (unmetRequirement != null) {
            return new Block(Kind.UNMET_HULL_REQUIREMENT, unmetRequirement, null);
        }
        if (context.profile() != null) {
            Set<String> requiredTags = effectiveTags;
            if (context.campaignTypeIds().contains(candidate.effectiveType().getId())) {
                requiredTags = new HashSet<>(effectiveTags);
                requiredTags.remove(ShipRequirement.CAMPAIGN_ONLY.tag());
            }
            String unmetShipRequirement = NodeRequirements.firstUnmet(requiredTags, context.profile());
            if (unmetShipRequirement != null) {
                return new Block(Kind.UNMET_SHIP_REQUIREMENT, unmetShipRequirement, null);
            }
        }
        for (String hullModId : candidate.exclusiveHullModIds()) {
            if (shipFacts.hasHullMod().test(hullModId)) {
                return new Block(Kind.HULL_MOD_CONFLICT, hullModId, null);
            }
        }
        for (String phantomHullModId : candidate.effectiveType().getPhantomHullModIds()) {
            LearnedPhantomConflicts.Conflict conflict = LearnedPhantomConflicts.conflictFor(phantomHullModId, shipFacts.hullId(),
                    shipFacts.hasFixedHullMod());
            if (conflict != null) {
                return new Block(Kind.LEARNED_CONFLICT, conflict.hullModId(), null);
            }
        }
        AllocatedNode conflicting = conflictFor.apply(candidate);
        if (conflicting == null) {
            conflicting = allocatedCopyPartner(node, context);
        }
        if (conflicting != null) {
            return new Block(Kind.TYPE_CONFLICT, conflicting.effectiveType().getId(), conflicting.effectiveType());
        }
        List<SkillTypeEffect> candidateEffects = candidate.effectiveType().effectsFor(hullSize);
        for (SkillTypeEffect effect : candidateEffects) {
            String reason = effect.effect().blockAllocationReason(shipFacts, context.shieldType());
            if (reason != null) {
                return new Block(Kind.EFFECT_BLOCK, reason, null);
            }
        }
        if (context.systemSwaps().swaps(node.getId(), candidateEffects) && anotherSystemSwap(node, context, hullSize)) {
            return new Block(Kind.EFFECT_BLOCK, Translation.text("node.block.systemSwap"), null);
        }
        Block logisticsBlock = logisticsBlock(candidate.effectiveType(), context);
        return logisticsBlock != null ? logisticsBlock : itemCostBlock(itemCost(node, option), context.heldItems());
    }

    private static boolean anotherSystemSwap(SkillNode node, Context context, HullSize hullSize) {
        for (AllocatedNode existing : context.allocated()) {
            String existingId = existing.node().getId();
            if (!existingId.equals(node.getId()) && context.systemSwaps().swaps(existingId, existing.effectiveType().effectsFor(hullSize))) {
                return true;
            }
        }
        return false;
    }

    private static AllocatedNode allocatedCopyPartner(SkillNode node, Context context) {
        String partnerId = context.copyPartner() == null ? null : context.copyPartner().apply(node.getId());
        if (partnerId == null) {
            return null;
        }
        for (AllocatedNode existing : context.allocated()) {
            if (existing.node().getId().equals(partnerId)) {
                return existing;
            }
        }
        return null;
    }

    private static Block logisticsBlock(SkillType effectiveType, Context context) {
        LogisticsRule rule = context.logistics();
        if (rule == null || !LogisticsNodes.isLogistics(effectiveType)) {
            return null;
        }
        if (LogisticsNodes.allocated(context.allocated()) >= rule.cap()) {
            return new Block(Kind.LOGISTICS_CAP, null, null);
        }
        return rule.changesAllowed() ? null : new Block(Kind.LOGISTICS_UNDOCKED, null, null);
    }

    public static SkillItemCost itemCost(SkillNode node, SkillType option) {
        SkillItemCost optionCost = option == null ? null : option.getItemCost();
        return optionCost != null ? optionCost : node.getType().getItemCost();
    }

    private static Block itemCostBlock(SkillItemCost itemCost, ToDoubleFunction<String> heldItems) {
        if (itemCost == null || heldItems != null && heldItems.applyAsDouble(itemCost.itemId()) >= itemCost.quantity()) {
            return null;
        }
        return new Block(Kind.ITEM_COST, itemCost.itemId(), null, itemCost);
    }

    public static OptionProblem optionProblem(SkillType type, String optionTypeId) {
        return optionProblem(type, optionTypeId, SkillTree::getType);
    }

    public static OptionProblem optionProblem(SkillType type, String optionTypeId, Function<String, SkillType> typeLookup) {
        if (!type.isChoice()) {
            return optionTypeId == null ? null : OptionProblem.UNEXPECTED;
        }
        if (optionTypeId == null) {
            return OptionProblem.MISSING;
        }
        return validOption(type, optionTypeId, typeLookup) == null ? OptionProblem.INVALID : null;
    }

    public static SkillType validOption(SkillType type, String optionTypeId) {
        return validOption(type, optionTypeId, SkillTree::getType);
    }

    public static SkillType validOption(SkillType type, String optionTypeId, Function<String, SkillType> typeLookup) {
        if (optionTypeId == null || !type.isChoice() || !type.offersOption(optionTypeId)) {
            return null;
        }
        return typeLookup.apply(optionTypeId);
    }

    public static ShieldType currentShieldType(ShipSkillData data, HullSize hullSize, ShieldType hullShieldType) {
        return ShieldSkillEffect.resolveDisplayShieldType(hullShieldType, AllocatedSkillEffects.forData(data, hullSize));
    }
}
