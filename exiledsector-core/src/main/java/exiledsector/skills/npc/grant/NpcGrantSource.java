package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.GrantedNodeOrigin;
import exiledsector.effectsource.GrantedNodes;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.PlacedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.ModuleShare;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcGrantSource implements ShipEffectSource {

    public static final NpcGrantSource INSTANCE = new NpcGrantSource();
    public static final float ELITE_NOTABLE_EFFECT_PERCENT = 50f;
    static final String MOD_ID_PREFIX = "exiledSector_npcGrant_";
    static final String NODE_MOD_ID_PREFIX = MOD_ID_PREFIX + "node_";
    static final String ELITE_MOD_ID_PREFIX = MOD_ID_PREFIX + "elite_";

    record NodeOrigin(NpcGrantOrigin grantOrigin, String nodeId) {
    }

    record TreeNodeOrigin(NpcGrantOrigin grantOrigin, String nodeId, String skillTypeId, boolean notable) implements PlacedNode {
    }

    record EffectsOrigin(NpcGrantOrigin grantOrigin) {
    }

    record AuraOrigin(String hullItemId) {
    }

    record EliteOrigin(NpcGrantOrigin grantOrigin) {
    }

    record OriginEffects(NpcGrantOrigin grantOrigin, Map<SkillEffect, Float> effects) {
    }

    record MemberGrants(Map<String, NpcGrantOrigin> originByNodeId, List<OriginEffects> effects, Map<String, NpcGrantOrigin> originByAuraHullItemId,
                        NpcGrantOrigin eliteOrigin) {

        static final MemberGrants NONE = new MemberGrants(Map.of(), List.of(), Map.of(), null);

        boolean isEmpty() {
            return originByNodeId.isEmpty() && effects.isEmpty() && originByAuraHullItemId.isEmpty() && eliteOrigin == null;
        }

        Map<SkillEffect, Float> summedEffects() {
            Map<SkillEffect, Float> sums = new LinkedHashMap<>();
            effects.forEach(origin -> origin.effects().forEach((effect, magnitude) -> sums.merge(effect, magnitude, Float::sum)));
            return sums;
        }
    }

    private record CacheKey(MemberGrants grants, String hullId, Set<String> hullModIds, HullSize auraHullSize) {
    }

    private NpcGrantSource() {
    }

    static String effectsModIdPrefix(NpcGrantOrigin origin) {
        return originModIdPrefix(origin) + "effect_";
    }

    static String auraModIdPrefix(NpcGrantOrigin origin, String hullItemId) {
        return originModIdPrefix(origin) + "aura_" + hullItemId + "_";
    }

    private static String originModIdPrefix(NpcGrantOrigin origin) {
        return MOD_ID_PREFIX + origin.domainId() + "_" + origin.id() + "_";
    }

    static MemberGrants grantedTo(FleetMemberAPI member) {
        NpcGrantRecord record = member == null ? NpcGrantRecord.NONE : NpcGrants.activeFor(member);
        if (record.isEmpty()) {
            return MemberGrants.NONE;
        }
        String memberId = member.getId();
        Map<String, NpcGrantOrigin> originByNodeId = new LinkedHashMap<>();
        List<OriginEffects> effects = new ArrayList<>();
        Map<String, NpcGrantOrigin> originByAuraHullItemId = new LinkedHashMap<>();
        NpcGrantOrigin eliteOrigin = null;
        for (NpcGrantSet set : record.sets()) {
            NpcShipGrants fleetWide = set.fleetWide();
            NpcShipGrants own = set.memberGrants(memberId);
            for (NpcShipGrants grants : List.of(fleetWide, own)) {
                grants.nodeIds().forEach(nodeId -> originByNodeId.putIfAbsent(nodeId, set.origin()));
                grants.auraHullItemIds().forEach(hullItemId -> originByAuraHullItemId.putIfAbsent(hullItemId, set.origin()));
            }
            Map<SkillEffect, Float> setEffects = new LinkedHashMap<>(fleetWide.effects());
            own.effects().forEach((effect, magnitude) -> setEffects.merge(effect, magnitude, Float::sum));
            if (!setEffects.isEmpty()) {
                effects.add(new OriginEffects(set.origin(), setEffects));
            }
            if (eliteOrigin == null && (fleetWide.elite() || own.elite())) {
                eliteOrigin = set.origin();
            }
        }
        MemberGrants grants = new MemberGrants(originByNodeId, effects, originByAuraHullItemId, eliteOrigin);
        return grants.isEmpty() ? MemberGrants.NONE : grants;
    }

    @Override
    public Object cacheKey(ShipEffectContext context) {
        MemberGrants grants = grantedTo(context.member());
        if (grants.isEmpty()) {
            return MemberGrants.NONE;
        }
        ShipVariantAPI variant = context.variant();
        boolean readsHull = !grants.originByNodeId().isEmpty() && variant != null && variant.getHullSpec() != null;
        return new CacheKey(grants, readsHull ? variant.getHullSpec().getHullId() : null, readsHull ? Set.copyOf(variant.getHullMods()) : null,
                grants.originByAuraHullItemId().isEmpty() ? null : context.hullSize());
    }

    @Override
    public List<EffectContribution> contributions(ShipEffectContext context) {
        MemberGrants grants = grantedTo(context.member());
        if (grants.isEmpty()) {
            return List.of();
        }
        List<EffectContribution> contributions = new ArrayList<>(nodeContributions(grants.originByNodeId(), context));
        for (OriginEffects origin : grants.effects()) {
            contributions.add(new EffectContribution(new EffectsOrigin(origin.grantOrigin()), effectsModIdPrefix(origin.grantOrigin()),
                    effectList(origin.effects()), null, null, false, false));
        }
        grants.originByAuraHullItemId().forEach((hullItemId, grantOrigin) -> {
            List<SkillTypeEffect> auraEffects = NpcGrantAuras.effects(hullItemId, context.hullSize());
            if (!auraEffects.isEmpty()) {
                contributions.add(new EffectContribution(new AuraOrigin(hullItemId), auraModIdPrefix(grantOrigin, hullItemId),
                        auraEffects, null, null, false, false));
            }
        });
        if (grants.eliteOrigin() != null) {
            contributions.add(new EffectContribution(new EliteOrigin(grants.eliteOrigin()), ELITE_MOD_ID_PREFIX,
                    List.of(new SkillTypeEffect(SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT, ELITE_NOTABLE_EFFECT_PERCENT)), null, null, false, false));
        }
        return contributions;
    }

    private static List<EffectContribution> nodeContributions(Map<String, NpcGrantOrigin> originByNodeId, ShipEffectContext context) {
        if (originByNodeId.isEmpty()) {
            return List.of();
        }
        List<EffectContribution> contributions = new ArrayList<>();
        for (EffectContribution granted : GrantedNodes.withoutTree(List.copyOf(originByNodeId.keySet()), context, NODE_MOD_ID_PREFIX)) {
            NpcGrantOrigin grantOrigin = granted.origin() instanceof GrantedNodeOrigin node ? originByNodeId.get(node.nodeId()) : null;
            if (grantOrigin != null && grantOrigin.asTreeNodes()) {
                GrantedNodeOrigin node = (GrantedNodeOrigin) granted.origin();
                contributions.add(asTreeNode(granted, new TreeNodeOrigin(grantOrigin, node.nodeId(), node.skillTypeId(), node.notable())));
            } else if (grantOrigin != null) {
                contributions.add(withOrigin(granted, new NodeOrigin(grantOrigin, ((GrantedNodeOrigin) granted.origin()).nodeId())));
            } else {
                contributions.add(granted);
            }
        }
        return contributions;
    }

    private static EffectContribution asTreeNode(EffectContribution contribution, TreeNodeOrigin origin) {
        return new EffectContribution(origin, contribution.modIdPrefix(), contribution.effects(), contribution.temporarySeconds(),
                contribution.vanillaHullModId(), true, true);
    }

    public static boolean grantsTreeNodes(FleetMemberAPI member) {
        for (NpcGrantOrigin origin : grantedTo(member).originByNodeId().values()) {
            if (origin.asTreeNodes()) {
                return true;
            }
        }
        return false;
    }

    private static EffectContribution withOrigin(EffectContribution contribution, Object origin) {
        return new EffectContribution(origin, contribution.modIdPrefix(), contribution.effects(), contribution.temporarySeconds(),
                contribution.vanillaHullModId(), contribution.countsTowardBonusScale(), contribution.bonusScaled());
    }

    private static List<SkillTypeEffect> effectList(Map<SkillEffect, Float> effects) {
        List<SkillTypeEffect> list = new ArrayList<>(effects.size());
        effects.forEach((effect, magnitude) -> list.add(new SkillTypeEffect(effect, magnitude)));
        return list;
    }

    @Override
    public String originName(Object origin, ShipSkillData shipData) {
        if (origin instanceof AuraOrigin aura) {
            return NpcGrantAuras.displayName(aura.hullItemId());
        }
        if (origin instanceof NodeOrigin node) {
            return node.grantOrigin().displayName();
        }
        if (origin instanceof TreeNodeOrigin node) {
            return node.grantOrigin().displayName();
        }
        if (origin instanceof EffectsOrigin effects) {
            return effects.grantOrigin().displayName();
        }
        return origin instanceof EliteOrigin elite ? elite.grantOrigin().displayName() : null;
    }

    @Override
    public Map<SkillEffect, Float> moduleContributions(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        List<String> nodeIds = nodeIdsGrantedTo(parentTree);
        Map<SkillEffect, Float> effects = parentContext == null ? Map.of() : grantedTo(parentContext.member()).summedEffects();
        if (nodeIds.isEmpty() && effects.isEmpty()) {
            return Map.of();
        }
        Map<SkillEffect, Float> sums = new LinkedHashMap<>(effects);
        if (!nodeIds.isEmpty()) {
            ShipEffectContext moduleContext = new ShipEffectContext(new ShipSkillData(), null, moduleVariant, moduleVariant.getHullSize());
            for (EffectContribution contribution : GrantedNodes.withoutTree(nodeIds, moduleContext, NODE_MOD_ID_PREFIX)) {
                if (contribution.permanent()) {
                    contribution.effects().forEach(effect -> sums.merge(effect.effect(), effect.magnitude(), Float::sum));
                }
            }
        }
        sums.keySet().removeIf(effect -> effect.moduleShare() == ModuleShare.EXCLUDE || Aura.isAuraEffect(effect));
        return EffectTotals.permanentTotals(sums);
    }

    static List<String> nodeIdsGrantedTo(ResolvedTree resolvedTree) {
        if (resolvedTree == null) {
            return List.of();
        }
        List<String> nodeIds = new ArrayList<>();
        for (EffectContribution contribution : resolvedTree.contributions()) {
            if (contribution.origin() instanceof NodeOrigin origin) {
                nodeIds.add(origin.nodeId());
            } else if (contribution.origin() instanceof TreeNodeOrigin origin) {
                nodeIds.add(origin.nodeId());
            }
        }
        return nodeIds;
    }
}
