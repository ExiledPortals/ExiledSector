package exiledsector.items.subroutine.doctrine;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.custody.SocketedItems;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.NodeEligibility;
import exiledsector.skills.NodeReplacements;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;
import java.util.function.Supplier;

public final class DoctrineOverrides {

    private static final Set<SkillTier> REWRITTEN_TIERS = Set.of(SkillTier.SMALL, SkillTier.NOTABLE, SkillTier.KEYSTONE);
    private static final Map<ShipSkillData, DoctrineLayer> LAYERS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ShipSkillData, Supplier<ShipFacts>> BOUND_FACTS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<Set<ShipSkillData>> BUILDING = ThreadLocal.withInitial(() -> Collections.newSetFromMap(new IdentityHashMap<>()));

    private record FactsFingerprint(HullSize hullSize, String hullId, ShieldType shieldType, boolean phaseHull, float baseArmor,
                                    boolean limitedSystemCharges, boolean onlyBuiltInWings, Set<String> presentHullModIds,
                                    Set<String> fixedHullModIds) {
    }

    private DoctrineOverrides() {
    }

    public static SkillType replacementType(ShipSkillData data, SkillNode node) {
        if (data == null || node == null) {
            return null;
        }
        DoctrineRewrite rewrite = layer(data).rewrite(node.getId());
        return rewrite == null ? null : rewrite.replacementType();
    }

    public static SkillNode asRewritten(ShipSkillData data, SkillNode node) {
        SkillType replacement = replacementType(data, node);
        return replacement == null ? node : rewrittenNode(node, replacement);
    }

    public static List<SkillTypeEffect> addedEffects(ShipSkillData data, SkillNode node, HullSize hullSize) {
        if (data == null || node == null) {
            return List.of();
        }
        DoctrineRewrite rewrite = layer(data).rewrite(node.getId());
        return rewrite == null ? List.of() : rewrite.addedEffects(hullSize);
    }

    public static DoctrineRewrite rewrite(ShipSkillData data, String nodeId) {
        return data == null ? null : layer(data).rewrite(nodeId);
    }

    public static DoctrineLayer layer(ShipSkillData data) {
        if (data == null) {
            return DoctrineLayer.NONE;
        }
        DoctrineLayer cached = LAYERS.get(data);
        if (cached != null && cached.isCurrentFor(data)) {
            return cached;
        }
        if (BUILDING.get().contains(data)) {
            return DoctrineLayer.NONE;
        }
        DoctrineLayer built = data.getSocketedItems().isEmpty() ? DoctrineLayer.empty(data) : build(data);
        LAYERS.put(data, built);
        return built;
    }

    public static void bindShipFacts(ShipSkillData data, Supplier<ShipFacts> facts) {
        if (data == null || facts == null) {
            return;
        }
        BOUND_FACTS.put(data, facts);
        DoctrineLayer cached = LAYERS.get(data);
        if (cached != null && !cached.isEmpty() && !Objects.equals(fingerprint(cached.archive(), facts.get()), cached.factsFingerprint())) {
            LAYERS.remove(data);
        }
    }

    public static void forget(ShipSkillData data) {
        if (data != null) {
            LAYERS.remove(data);
        }
    }

    public static void clearCache() {
        LAYERS.clear();
        BOUND_FACTS.clear();
    }

    private static DoctrineLayer build(ShipSkillData data) {
        Set<ShipSkillData> building = BUILDING.get();
        building.add(data);
        try {
            return buildLayer(data);
        } finally {
            building.remove(data);
            if (building.isEmpty()) {
                BUILDING.remove();
            }
        }
    }

    private static DoctrineLayer buildLayer(ShipSkillData data) {
        DoctrineLayer.Stamp stamp = DoctrineLayer.Stamp.of(data);
        if (data.getSocketedItems().isEmpty()) {
            return DoctrineLayer.empty(data);
        }
        for (SocketedItems.Socketed socketed : SocketedItems.inAllocatedSockets(data)) {
            SkillNode socket = SkillTree.get(socketed.socketNodeId());
            if (socket != null && ChaoticCopies.copiesNotables(socketed.item())) {
                return ChaoticCopies.layerFor(data, socket, socketed.item(), stamp);
            }
            Subroutine doctrine = socket == null ? null : SubroutineKind.DOCTRINE.subroutineOf(socketed.item());
            if (doctrine != null && doctrine.canSocketInto(socket)) {
                DoctrineArchive archive = DoctrineArchives.get(doctrine.definitionId());
                if (archive != null) {
                    return layerFor(data, socket, doctrine, archive, stamp);
                }
            }
        }
        return DoctrineLayer.empty(data);
    }

    private static DoctrineLayer layerFor(ShipSkillData data, SkillNode socket, Subroutine doctrine, DoctrineArchive archive,
                                          DoctrineLayer.Stamp stamp) {
        Supplier<ShipFacts> factsSupplier = BOUND_FACTS.get(data);
        ShipFacts facts = factsSupplier == null ? null : factsSupplier.get();
        List<SkillNode> rangeNodes = new ArrayList<>();
        for (String nodeId : new TreeSet<>(SkillTree.radii().nodeIdsWithin(socket.getId(), archive.radiusSize()))) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && REWRITTEN_TIERS.contains(node.getType().getTier())) {
                rangeNodes.add(node);
            }
        }
        int revision = DoctrineRewriter.revision(doctrine.seed());
        Map<String, DoctrineRewrite> rewrites = archive.rewritesNodes()
                ? rewritten(data, rangeNodes, doctrine, archive, revision, facts)
                : augmented(data, rangeNodes, doctrine, archive, revision);
        return new DoctrineLayer(socket.getId(), archive, rewrites, Map.of(), stamp, fingerprint(archive, facts));
    }

    private static Map<String, DoctrineRewrite> augmented(ShipSkillData data, List<SkillNode> rangeNodes, Subroutine doctrine,
                                                         DoctrineArchive archive, int revision) {
        Map<String, List<RolledModifier>> frozenModifiers = byCurrentNodeId(doctrine.frozenDoctrineNodes().augmentModifiers());
        Map<String, DoctrineRewrite> rewrites = new LinkedHashMap<>();
        for (SkillNode node : rangeNodes) {
            SkillType originalType = node.resolveBaseType(data);
            if (originalType.getTemporaryAfterDeploymentSeconds() != null) {
                continue;
            }
            List<RolledModifier> frozenRolls = frozenModifiers.get(node.getId());
            List<DoctrineRewriter.AugmentLine> lines = frozenRolls == null || frozenRolls.isEmpty() ? null : DoctrineRewriter.augmentLines(archive, frozenRolls);
            if (lines == null) {
                List<RolledModifier> rolled = DoctrineRewriter.augmentModifiers(archive, doctrine.seed(), node.getId());
                if (!rolled.isEmpty()) {
                    doctrine.writableFrozenDoctrineNodes().freezeAugment(node.getId(), rolled);
                }
                lines = DoctrineRewriter.augmentLines(archive, rolled);
            }
            if (lines != null && !lines.isEmpty()) {
                rewrites.put(node.getId(), new DoctrineRewrite(node.getId(), archive.definitionId(), revision, originalType, null, lines));
            }
        }
        return rewrites;
    }

    private static <V> Map<String, V> byCurrentNodeId(Map<String, V> frozenByNodeId) {
        Map<String, V> byCurrentId = new HashMap<>(frozenByNodeId);
        frozenByNodeId.forEach((nodeId, value) -> byCurrentId.putIfAbsent(NodeReplacements.current(nodeId), value));
        return byCurrentId;
    }

    private static Map<String, DoctrineRewrite> rewritten(ShipSkillData data, List<SkillNode> rangeNodes, Subroutine doctrine,
                                                           DoctrineArchive archive, int revision, ShipFacts facts) {
        Set<String> rewritableIds = new HashSet<>();
        for (SkillNode node : rangeNodes) {
            if (!archive.replacementPool(node.getType().getTier()).isEmpty()) {
                rewritableIds.add(node.getId());
            }
        }
        Map<SkillTier, List<String>> frozenPools = frozenPools(doctrine, archive);
        Set<String> keptNodeIds = new HashSet<>();
        while (true) {
            Set<String> unresolvedNodeIds = new HashSet<>();
            Map<String, DoctrineRewrite> rewrites = rewritePass(data, rangeNodes, doctrine, archive, revision, facts, rewritableIds, keptNodeIds,
                    frozenPools, unresolvedNodeIds);
            if (unresolvedNodeIds.isEmpty()) {
                return rewrites;
            }
            keptNodeIds.addAll(unresolvedNodeIds);
        }
    }

    private static Map<SkillTier, List<String>> frozenPools(Subroutine doctrine, DoctrineArchive archive) {
        Map<String, List<String>> frozenByTierId = doctrine.frozenDoctrineNodes().replacementPools();
        Map<SkillTier, List<String>> frozenPools = new EnumMap<>(SkillTier.class);
        for (SkillTier tier : REWRITTEN_TIERS) {
            List<String> currentPool = archive.replacementPool(tier);
            List<String> frozenPool = frozenByTierId.get(tier.name());
            if (frozenPool == null) {
                if (currentPool.isEmpty()) {
                    continue;
                }
                doctrine.writableFrozenDoctrineNodes().freezeReplacementPool(tier.name(), currentPool);
                frozenPool = currentPool;
            }
            frozenPools.put(tier, frozenPool.stream().map(NodeReplacements::currentTypeId).distinct().toList());
        }
        return frozenPools;
    }

    private static Map<String, DoctrineRewrite> rewritePass(ShipSkillData data, List<SkillNode> rangeNodes, Subroutine doctrine,
                                                             DoctrineArchive archive, int revision, ShipFacts facts, Set<String> rewritableIds,
                                                             Set<String> keptNodeIds, Map<SkillTier, List<String>> frozenPools,
                                                             Set<String> unresolvedNodeIds) {
        List<AllocatedNode> context = new ArrayList<>();
        for (String nodeId : data.getAllocatedNodeIds()) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && !rewritableIds.contains(nodeId)) {
                SkillType baseType = node.resolveBaseType(data);
                context.add(new AllocatedNode(node, baseType));
            }
        }
        ShieldType shieldType = facts == null ? null : shieldTypeOf(facts, context);
        for (SkillNode node : rangeNodes) {
            if (keptNodeIds.contains(node.getId())) {
                SkillType baseType = node.resolveBaseType(data);
                context.add(new AllocatedNode(node, baseType));
            }
        }
        Map<String, DoctrineRewrite> rewrites = new LinkedHashMap<>();
        for (SkillNode node : rangeNodes) {
            if (!rewritableIds.contains(node.getId()) || keptNodeIds.contains(node.getId())) {
                continue;
            }
            SkillTier tier = node.getType().getTier();
            List<String> currentPool = archive.replacementPool(tier);
            SkillType replacement = null;
            for (String typeId : DoctrineRewriter.candidateOrder(doctrine.seed(), node.getId(), frozenPools.getOrDefault(tier, currentPool), currentPool)) {
                SkillType listedType = SkillTree.getType(typeId);
                SkillType candidate = listedType == null ? null : listedType.withoutAcquisitionCosts();
                if (candidate != null && !typeId.equals(node.getType().getId()) && eligible(node, candidate, context, facts, shieldType)) {
                    replacement = candidate;
                    break;
                }
            }
            if (replacement != null) {
                rewrites.put(node.getId(), new DoctrineRewrite(node.getId(), archive.definitionId(), revision, node.resolveBaseType(data), replacement,
                        List.of()));
                context.add(new AllocatedNode(rewrittenNode(node, replacement), replacement));
            } else {
                unresolvedNodeIds.add(node.getId());
            }
        }
        return rewrites;
    }

    private static boolean eligible(SkillNode node, SkillType candidate, List<AllocatedNode> context, ShipFacts facts, ShieldType shieldType) {
        if (candidate.isChoice()) {
            return false;
        }
        if (facts == null) {
            return context.stream().noneMatch(existing -> existing.isExclusiveWith(candidate));
        }
        NodeEligibility.Context eligibility = new NodeEligibility.Context(context, shieldType, facts, null, null);
        return NodeEligibility.check(rewrittenNode(node, candidate), null, eligibility) == null;
    }

    private static SkillNode rewrittenNode(SkillNode node, SkillType replacement) {
        return new SkillNode(node.getId(), replacement, node.getConnectedNodeIds(), node.getOffsetX(), node.getOffsetY(), SkillNodeDecoration.NONE,
                node.getTags());
    }

    private static ShieldType shieldTypeOf(ShipFacts facts, List<AllocatedNode> context) {
        List<SkillEffect> effectsInOrder = new ArrayList<>();
        for (AllocatedNode allocated : context) {
            for (SkillTypeEffect effect : allocated.effectiveType().effectsFor(facts.hullSize())) {
                effectsInOrder.add(effect.effect());
            }
        }
        return ShieldSkillEffect.resolveDisplayShieldType(facts.hullShieldType(), effectsInOrder);
    }

    private static Object fingerprint(DoctrineArchive archive, ShipFacts facts) {
        if (archive == null || facts == null) {
            return null;
        }
        Set<String> relevantHullModIds = new LinkedHashSet<>();
        for (SkillTier tier : REWRITTEN_TIERS) {
            for (String typeId : archive.replacementPool(tier)) {
                SkillType type = SkillTree.getType(typeId);
                if (type != null) {
                    relevantHullModIds.addAll(type.getExclusiveAndOwnHullModIds());
                    relevantHullModIds.addAll(type.getPhantomHullModIds());
                }
            }
        }
        Set<String> present = new LinkedHashSet<>();
        Set<String> fixed = new LinkedHashSet<>();
        for (String hullModId : relevantHullModIds) {
            if (facts.hasHullMod() != null && facts.hasHullMod().test(hullModId)) {
                present.add(hullModId);
            }
            if (facts.hasFixedHullMod() != null && facts.hasFixedHullMod().test(hullModId)) {
                fixed.add(hullModId);
            }
        }
        return new FactsFingerprint(facts.hullSize(), facts.hullId(), facts.hullShieldType(), facts.phaseHull(), facts.baseArmor(),
                facts.limitedSystemCharges(), facts.onlyBuiltInWings(), Set.copyOf(present), Set.copyOf(fixed));
    }
}
