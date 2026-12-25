package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.effectsource.phantom.PhantomConflictWatch;
import exiledsector.effectsource.phantom.PhantomHullMods;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.HullItem;
import exiledsector.items.HullItemOrigin;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.SocketedHullItemRequirements;
import exiledsector.items.doctrine.DoctrineLayer;
import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.subroutine.RadiusLineOrigin;
import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.skills.npc.grant.NpcGrantSource;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.AllocatedSkillEffects;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.hullmod.HullModNames;
import exiledsector.skills.HullForms;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.ui.VanillaText;
import exiledsector.effectsource.module.ModuleShareSetting;
import exiledsector.effectsource.module.ModuleTreeShare;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SkillTreeEffectSource implements ShipEffectSource {

    public static final SkillTreeEffectSource INSTANCE = new SkillTreeEffectSource();
    static final String MOD_ID_PREFIX = "exiledSector_skill_";
    static final String SUBROUTINE_MOD_ID_PART = "subroutine_";
    static final String SECTION_ITEM_MOD_ID_PART = "hullItem_";
    static final String DOCTRINE_MOD_ID_PART = "doctrine_";
    static final Set<String> UNSCALED_NODE_TAGS = Set.of("logistics", "fleet_support", "campaign_only");

    private static final float MODULE_TOOLTIP_PAD = 10f;
    private static final Object NODE_EFFECTS_KEY = new Object();
    private static final Object ALLOCATED_KEY = new Object();
    private static final Object PHANTOM_HULL_MOD_IDS_KEY = new Object();

    public record NodeEffects(AllocatedNode node, List<SkillTypeEffect> effects, List<SkillTypeEffect> socketedEffects) {

        public NodeEffects(AllocatedNode node, List<SkillTypeEffect> effects) {
            this(node, effects, List.of());
        }
    }

    private record CacheKey(DoctrineLayer doctrineLayer, boolean treeOpen, Set<String> formHullModIds, boolean moduleTreeDormant, int sModCount,
                            Set<String> hullModIds) {
    }

    private SkillTreeEffectSource() {
    }

    @Override
    public float bonusScale(ShipEffectContext context) {
        boolean scaledLikeNpcTree = SkillDataResolver.isNpcTree(context.variant()) || NpcGrantSource.grantsTreeNodes(context.member());
        return scaledLikeNpcTree ? NpcBonusScale.forShip(context.member(), context.variant()) : 1f;
    }

    @Override
    public Object cacheKey(ShipEffectContext context) {
        Set<String> formHullModIds = HullForms.bindHull(context.shipData(), context.variant());
        return new CacheKey(DoctrineOverrides.layer(context.shipData()), MasterSchematic.treeOpen(context.shipData()), formHullModIds,
                moduleTreeDormant(context), sModCount(context.variant()), hullModIds(context.variant()));
    }

    @Override
    public List<EffectContribution> contributions(ShipEffectContext context) {
        if (!MasterSchematic.treeOpen(context.shipData()) || moduleTreeDormant(context)) {
            return List.of();
        }
        return contributions(context.shipData(), context.hullSize(), sModCount(context.variant()));
    }

    private static Set<String> hullModIds(ShipVariantAPI variant) {
        return variant == null ? Set.of() : Set.copyOf(variant.getHullMods());
    }

    private static int sModCount(ShipVariantAPI variant) {
        return variant == null ? 0 : variant.getSMods().size();
    }

    static boolean moduleTreeDormant(ShipEffectContext context) {
        String recordId = context.member() == null ? null : context.member().getId();
        return ShipRecords.isModuleRecordId(recordId) && !recordId.equals(ShipRecords.taggedShipId(context.variant()));
    }

    public static List<EffectContribution> contributions(ShipSkillData shipData, HullSize hullSize) {
        return contributions(shipData, hullSize, 0);
    }

    public static List<EffectContribution> contributions(ShipSkillData shipData, HullSize hullSize, int sModCount) {
        List<EffectContribution> contributions = new ArrayList<>();
        RadiusUniques.Shaping shaping = RadiusUniques.of(shipData);
        String doctrineSocketId = DoctrineOverrides.layer(shipData).socketNodeId();
        for (AllocatedNode node : AllocatedNode.of(shipData)) {
            if (shaping.silences(node.node().getId())) {
                continue;
            }
            SkillType type = node.effectiveType();
            boolean vanillaPassthrough = AllocatedSkillEffects.isVanillaPassthrough(node);
            boolean scaled = scalesNode(node);
            String modIdPrefix = MOD_ID_PREFIX + node.node().getId() + "_";
            AllocatedSkillEffects.NodeParts parts = AllocatedSkillEffects.nodeParts(shipData, node, hullSize, shaping);
            Float temporarySeconds = type.getTemporaryAfterDeploymentSeconds();
            boolean bonusScaled = scaled && !vanillaPassthrough;
            contributions.add(new EffectContribution(node, modIdPrefix, parts.own(), temporarySeconds,
                    vanillaPassthrough ? type.getVanillaHullModId() : null, scaled, bonusScaled));
            if (!parts.socketed().isEmpty()) {
                Item socketed = ItemStore.lookup(shipData.getSocketedItem(node.node().getId()));
                if (socketed instanceof HullItem hullItem) {
                    String modIdPart = hullItem.section() != null ? SECTION_ITEM_MOD_ID_PART : SUBROUTINE_MOD_ID_PART;
                    contributions.add(new EffectContribution(new HullItemOrigin(node, hullItem), modIdPrefix + modIdPart,
                            perSMod(parts.socketed(), sModCount), temporarySeconds, null, scaled, bonusScaled));
                }
            }
            if (!parts.doctrine().isEmpty()) {
                contributions.add(new EffectContribution(new RadiusLineOrigin(node, doctrineSocketId), modIdPrefix + DOCTRINE_MOD_ID_PART,
                        parts.doctrine(), temporarySeconds, null, scaled, bonusScaled));
            }
        }
        return contributions;
    }

    private static List<SkillTypeEffect> perSMod(List<SkillTypeEffect> effects, int sModCount) {
        return effects.stream().map(effect -> effect.effect() == SpecialSkillEffect.HIGHEST_AFFINITY_FLAT_PER_S_MOD
                ? new SkillTypeEffect(effect.effect(), effect.magnitude() * sModCount) : effect).toList();
    }

    static List<AllocatedNode> placingNodes(ShipSkillData shipData) {
        RadiusUniques.Shaping shaping = RadiusUniques.of(shipData);
        return AllocatedNode.of(shipData).stream().filter(node -> !shaping.silences(node.node().getId())).toList();
    }

    static boolean scalesNode(AllocatedNode node) {
        return Collections.disjoint(node.node().effectiveTags(node.effectiveType()), UNSCALED_NODE_TAGS);
    }

    @Override
    public AuraSwitchOff auraSwitchOff() {
        return AuraSwitchOff.FIRST;
    }

    @Override
    public String originName(Object origin, ShipSkillData shipData) {
        if (origin instanceof HullItemOrigin socketed) {
            String itemId = shipData == null ? null : shipData.getSocketedItem(socketed.socket().node().getId());
            Item item = itemId == null ? null : ItemStore.lookup(itemId);
            return item != null ? item.name() : socketed.socket().effectiveType().getDisplayName();
        }
        AllocatedNode node = nodeOf(origin);
        return node == null ? null : node.effectiveType().getDisplayName();
    }

    @Override
    public void beforeStatsApplied(ShipEffectContext context) {
        ShipSkillData shipData = context.shipData();
        FleetMemberAPI member = context.member();
        ShipVariantAPI variant = context.variant();
        if (variant != null && !shipData.isNpcBuild() && !shipData.getSocketedItems().isEmpty() && !SkillDataResolver.isNpcTree(variant)) {
            SocketedHullItemRequirements.bindVariant(shipData, variant);
            if (member != null) {
                DoctrineOverrides.bindShipFacts(shipData, () -> PlayerShipFacts.of(member, variant));
            }
        }
    }

    @Override
    public void afterStatsApplied(ShipEffectContext context, ResolvedTree resolvedTree) {
        ShipTreeSync.syncVariant(context.member(), context.variant(), allocated(resolvedTree), phantomHullModIds(resolvedTree));
    }

    @Override
    public void afterShipCreation(ShipAPI ship, ResolvedTree resolvedTree) {
        FleetMemberAPI member = SkillTreeHullMod.memberOf(ship);
        boolean playerTree = !SkillDataResolver.isNpcTree(ship.getVariant());
        PhantomConflictWatch.inspect(member, ship.getVariant(), phantomHullModIds(resolvedTree), playerTree);
        HullModConflictResolver.removeHullModsThatTriedToStripAPhantom(allocated(resolvedTree), ship.getVariant(), playerTree);
    }

    @Override
    public Map<SkillEffect, Float> moduleContributions(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        return ModuleTreeShare.moduleTotals(parentContext, parentTree, moduleVariant);
    }

    @Override
    public void describeModule(TooltipMakerAPI tooltip, ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        int sharePercent = Math.round(ModuleTreeShare.share(parentContext) * 100f);
        if (sharePercent < ModuleShareSetting.MAX_PERCENT) {
            VanillaText.addPara(tooltip, Translation.msg("hullmod.exiledSector_module.share").arg("percent", sharePercent).styled(),
                    MODULE_TOOLTIP_PAD, Misc.getTextColor());
        }
        List<StyledText> hullModNames = new ArrayList<>();
        for (String hullModId : ModuleTreeShare.providedHullModIds(parentContext, parentTree, moduleVariant)) {
            hullModNames.add(StyledText.styled(HullModNames.displayName(hullModId), Style.HIGHLIGHT));
        }
        if (!hullModNames.isEmpty()) {
            VanillaText.addPara(tooltip, Translation.msg("hullmod.exiledSector_module.hullMods").arg("names", Translation.list(hullModNames)).styled(),
                    MODULE_TOOLTIP_PAD, Misc.getTextColor());
        }
    }

    public static List<NodeEffects> nodeEffects(ResolvedTree resolvedTree) {
        return resolvedTree.derived(NODE_EFFECTS_KEY, () -> nodeEffectsOf(resolvedTree.contributions()));
    }

    static List<NodeEffects> nodeEffectsOf(List<EffectContribution> contributions) {
        Map<String, AllocatedNode> nodesById = new LinkedHashMap<>();
        Map<String, List<SkillTypeEffect>> effectsById = new HashMap<>();
        Map<String, List<SkillTypeEffect>> socketedById = new HashMap<>();
        for (EffectContribution contribution : contributions) {
            AllocatedNode node = nodeOf(contribution.origin());
            if (node != null) {
                String nodeId = node.node().getId();
                if (contribution.origin() instanceof AllocatedNode) {
                    nodesById.putIfAbsent(nodeId, node);
                }
                effectsById.computeIfAbsent(nodeId, id -> new ArrayList<>()).addAll(contribution.effects());
                if (contribution.origin() instanceof HullItemOrigin) {
                    socketedById.computeIfAbsent(nodeId, id -> new ArrayList<>()).addAll(contribution.effects());
                }
            }
        }
        List<NodeEffects> nodeEffects = new ArrayList<>(nodesById.size());
        nodesById.forEach((nodeId, node) -> nodeEffects.add(new NodeEffects(node, List.copyOf(effectsById.get(nodeId)),
                List.copyOf(socketedById.getOrDefault(nodeId, List.of())))));
        return List.copyOf(nodeEffects);
    }

    private static AllocatedNode nodeOf(Object origin) {
        if (origin instanceof AllocatedNode node) {
            return node;
        }
        if (origin instanceof HullItemOrigin socketed) {
            return socketed.socket();
        }
        return origin instanceof RadiusLineOrigin radiusLine ? radiusLine.node() : null;
    }

    static List<AllocatedNode> allocated(ResolvedTree resolvedTree) {
        return resolvedTree.derived(ALLOCATED_KEY, () -> nodeEffects(resolvedTree).stream().map(NodeEffects::node).toList());
    }

    static Set<String> phantomHullModIds(ResolvedTree resolvedTree) {
        return resolvedTree.derived(PHANTOM_HULL_MOD_IDS_KEY, () -> phantomHullModIdsOf(allocated(resolvedTree)));
    }

    static Set<String> phantomHullModIdsOf(List<AllocatedNode> allocatedNodes) {
        Set<String> phantomIds = new LinkedHashSet<>();
        for (AllocatedNode node : allocatedNodes) {
            for (String phantomHullModId : node.effectiveType().getPhantomHullModIds()) {
                if (PhantomHullMods.isActive(phantomHullModId)) {
                    phantomIds.add(phantomHullModId);
                }
            }
        }
        return Collections.unmodifiableSet(phantomIds);
    }
}
