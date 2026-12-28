package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.effectsource.NpcFleetLeveller;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.ShipSystemCharges;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.identity.NpcCriticalPointArmor;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcLayerBalance;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.WeaponKind;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcBuildaroundFit {

    private static final Set<WeaponType> NOT_MOUNTS = EnumSet.of(WeaponType.DECORATIVE, WeaponType.SYSTEM, WeaponType.STATION_MODULE,
            WeaponType.LAUNCH_BAY);
    public static final int UNREACHABLE = Integer.MAX_VALUE;
    private static final float FULL_COVERAGE = 360f;
    private static final Map<String, Integer> NODES_NEEDED_BY_HULL = new ConcurrentHashMap<>();
    private static final Map<String, String> CHOSEN_TYPE_BY_HULL = new ConcurrentHashMap<>();
    private static final Map<String, NpcDefenceLayer> MAIN_LAYER_BY_HULL = new ConcurrentHashMap<>();
    private static SkillTreeTopology cachedTopology;

    @FunctionalInterface
    public interface HullCheck {
        boolean meets(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec);
    }

    private NpcBuildaroundFit() {
    }

    public static HullCheck forFaction(FactionAPI faction) {
        List<WeaponSpecAPI> palette = knownWeapons(faction);
        Set<String> knownWingIds = faction == null || faction.getKnownFighters() == null ? Set.of() : Set.copyOf(faction.getKnownFighters());
        return (buildaround, hullSpec) -> meets(buildaround, hullSpec, palette, knownWingIds);
    }

    public static List<WeaponSpecAPI> knownWeapons(FactionAPI faction) {
        Set<String> weaponIds = faction == null ? null : faction.getKnownWeapons();
        List<WeaponSpecAPI> weapons = new ArrayList<>();
        if (weaponIds == null) {
            return weapons;
        }
        for (String weaponId : new TreeSet<>(weaponIds)) {
            WeaponSpecAPI weapon = GameSpecs.weaponOrNull(weaponId);
            if (weapon != null) {
                weapons.add(weapon);
            }
        }
        return weapons;
    }

    public static boolean meets(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette, Set<String> knownWingIds) {
        return shortfall(buildaround, hullSpec, palette, knownWingIds) == null;
    }

    public static NpcBuildaroundShortfall shortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette,
                                                    Set<String> knownWingIds) {
        NpcBuildaroundShortfall shortfall = usableShortfall(buildaround, knownWingIds);
        if (shortfall == null) {
            shortfall = hullSizeShortfall(buildaround, hullSpec);
        }
        if (shortfall == null) {
            shortfall = nodesShortfall(buildaround, hullSpec);
        }
        if (shortfall == null) {
            shortfall = wingsShortfall(buildaround, hullSpec);
        }
        if (shortfall == null) {
            shortfall = wingRoleShortfall(buildaround, hullSpec, knownWingIds);
        }
        return shortfall == null ? weaponsShortfall(buildaround.weaponRules(), hullSpec, palette) : shortfall;
    }

    public static NpcBuildaroundShortfall hullSizeShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        if (buildaround.takesHullSize(hullSpec.getHullSize())) {
            return null;
        }
        List<String> allowedHullSizeIds = NpcPlanHulls.HULL_SIZES_BY_ID.entrySet().stream().filter(entry -> buildaround.hullSizes().contains(entry.getValue()))
                .map(Map.Entry::getKey).toList();
        return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.HULL_SIZE_NOT_ALLOWED, hullSpec.getHullSize().name(),
                String.join(", ", allowedHullSizeIds));
    }

    public static boolean usable(NpcBuildaround buildaround, Set<String> knownWingIds) {
        return usableShortfall(buildaround, knownWingIds) == null;
    }

    public static NpcBuildaroundShortfall usableShortfall(NpcBuildaround buildaround, Set<String> knownWingIds) {
        for (NpcRequiredNode node : buildaround.nodes()) {
            boolean neverTurnsHullsAway = node.ifEligible() || node.sometimes() || node.optional() || node.conditional() || node.onlyOnSomeHullLayer();
            NpcBuildaroundShortfall shortfall = neverTurnsHullsAway ? null : nodeShortfall(node);
            if (shortfall != null) {
                return shortfall;
            }
        }
        for (String wingId : buildaround.wingIds()) {
            FighterWingSpecAPI wing = GameSpecs.wingOrNull(wingId);
            if (wing == null) {
                return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.UNKNOWN_WING, wingId);
            }
            if (!knownWingIds.contains(wingId) && NpcSplashStops.stops(wing)) {
                return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.SPLASH_EXCLUDED_WING, wingId);
            }
        }
        return null;
    }

    public static NpcBuildaroundShortfall nodeShortfall(NpcRequiredNode node) {
        NpcBuildaroundShortfall firstShortfall = null;
        for (String typeId : node.typeIds()) {
            NpcBuildaroundShortfall shortfall = typeShortfall(typeId, node.integrated());
            if (shortfall == null) {
                return null;
            }
            firstShortfall = firstShortfall == null ? shortfall : firstShortfall;
        }
        return firstShortfall;
    }

    public static NpcBuildaroundShortfall typeShortfall(String typeId, boolean integrated) {
        SkillType type = SkillTree.getType(typeId);
        if (type == null) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.MISSING_NODE, typeId);
        }
        if (lockedWormhole(type)) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.LOCKED_NODE, typeId);
        }
        if (reachableNodesOf(typeId).isEmpty()) {
            String gateTag = lockingGateTag(typeId);
            return gateTag == null ? NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NOT_IN_TREE, typeId)
                    : NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.GATED_NODE, typeId, gateTag);
        }
        if (integrated && !type.isIntegrable()) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NOT_INTEGRABLE, typeId);
        }
        return null;
    }

    private static String lockingGateTag(String typeId) {
        for (SkillNode node : SkillTree.topology().sortedById()) {
            if (node.getType().getId().equals(typeId) && (inCoreVolume(node) || volumeOpens(node.getVolume()))) {
                String gateTag = lockingGateTag(node);
                if (gateTag != null) {
                    return gateTag;
                }
            }
        }
        return null;
    }

    public static List<NpcRequiredNode> requiredNodes(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> required = new ArrayList<>();
        float shieldArc = frontShieldArc(hullSpec);
        for (NpcRequiredNode listedNode : buildaround.nodes()) {
            NpcRequiredNode node = resolved(listedNode, buildaround, hullSpec);
            if (node.sometimes() || node.optional() || node.conditional() || !appliesTo(node, hullSpec)
                    || (node.ifEligible() || node.onlyOnSomeHullLayer()) && !hullTakes(node, hullSpec)) {
                continue;
            }
            if (!node.hasArcTarget()) {
                required.add(node);
                continue;
            }
            float arcPerNode = flatArcOf(node.typeId(), hullSpec.getHullSize());
            int nodesInTree = reachableNodesOf(node.typeId()).size();
            for (int copy = 0; copy < nodesInTree && arcPerNode > 0f && shieldArc < node.arcTarget(); copy++) {
                required.add(node);
                shieldArc += arcPerNode;
            }
        }
        return required;
    }

    public static List<NpcRequiredNode> sometimesNodes(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> sometimesNodes = new ArrayList<>();
        for (NpcRequiredNode listedNode : buildaround.nodes()) {
            NpcRequiredNode node = resolved(listedNode, buildaround, hullSpec);
            if (node.sometimes() && !node.optional() && !node.conditional() && appliesTo(node, hullSpec) && hullTakes(node, hullSpec)) {
                sometimesNodes.add(node);
            }
        }
        return sometimesNodes;
    }

    public static List<NpcRequiredNode> conditionalNodes(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> conditionalNodes = new ArrayList<>();
        for (NpcRequiredNode listedNode : buildaround.nodes()) {
            NpcRequiredNode node = resolved(listedNode, buildaround, hullSpec);
            if (node.conditional() && !node.optional() && appliesTo(node, hullSpec) && hullTakes(node, hullSpec)) {
                conditionalNodes.add(node);
            }
        }
        return conditionalNodes;
    }

    public static List<NpcRequiredNode> optionalNodes(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> optionalNodes = new ArrayList<>();
        for (NpcRequiredNode listedNode : buildaround.nodes()) {
            NpcRequiredNode node = resolved(listedNode, buildaround, hullSpec);
            if (node.optional() && appliesTo(node, hullSpec) && hullTakes(node, hullSpec)) {
                optionalNodes.add(node);
            }
        }
        return optionalNodes;
    }

    private static boolean appliesTo(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        return node.appliesTo(hullSpec.getHullSize()) && (!node.onlyOnSomeHullLayer() || node.hullLayer() == mainLayer(hullSpec));
    }

    public static NpcDefenceLayer followedLayer(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return buildaround.nodes().stream().anyMatch(NpcRequiredNode::onlyOnSomeHullLayer) ? mainLayer(hullSpec) : null;
    }

    private static NpcDefenceLayer mainLayer(ShipHullSpecAPI hullSpec) {
        currentTopology();
        return MAIN_LAYER_BY_HULL.computeIfAbsent(hullSpec.getHullId(), unused -> NpcLayerBalance.mainLayer(hullSpec));
    }

    private static NpcRequiredNode resolved(NpcRequiredNode node, NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        if (node.alternativeTypeIds().isEmpty()) {
            return node;
        }
        SkillTreeTopology topology = currentTopology();
        String rootDesignType = rootDesignType(buildaround, hullSpec);
        String key = String.join("|", node.typeIds()) + "|" + node.integrated() + "|" + hullSpec.getHullId() + "|" + rootDesignType;
        return node.resolvedTo(CHOSEN_TYPE_BY_HULL.computeIfAbsent(key, unused -> nearestTypeId(node, topology, rootDesignType, hullSpec)));
    }

    private static String nearestTypeId(NpcRequiredNode node, SkillTreeTopology topology, String rootDesignType, ShipHullSpecAPI hullSpec) {
        List<String> rootIds = rootIdsFor(topology, rootDesignType);
        String nearestTypeId = null;
        int nearestPathNodes = UNREACHABLE;
        for (String typeId : node.typeIds()) {
            if (!hullTakes(node.resolvedTo(typeId), hullSpec)) {
                continue;
            }
            int pathNodes = pathNodes(topology, List.of(typeId), rootIds);
            if (nearestTypeId == null || pathNodes < nearestPathNodes) {
                nearestTypeId = typeId;
                nearestPathNodes = pathNodes;
            }
        }
        return nearestTypeId == null ? node.typeId() : nearestTypeId;
    }

    public static String rootDesignType(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        String rootDesignType = buildaround == null ? null : NpcTreeRoots.designTypeFor(buildaround.rootTag());
        return rootDesignType != null ? rootDesignType : NpcFleetLeveller.designType(hullSpec);
    }

    public static Map<String, List<String>> alternativeTypeIdsByTypeId(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        Map<String, List<String>> alternativesByTypeId = new LinkedHashMap<>();
        for (NpcRequiredNode listedNode : buildaround.nodes()) {
            if (!listedNode.alternativeTypeIds().isEmpty()) {
                String chosenTypeId = resolved(listedNode, buildaround, hullSpec).typeId();
                alternativesByTypeId.put(chosenTypeId, listedNode.typeIds().stream().filter(typeId -> !typeId.equals(chosenTypeId)).toList());
            }
        }
        return alternativesByTypeId;
    }

    private static float frontShieldArc(ShipHullSpecAPI hullSpec) {
        ShieldSpecAPI shield = hullSpec.getShieldSpec();
        return shield == null || hullSpec.getShieldType() != ShieldType.FRONT ? FULL_COVERAGE : shield.getArc();
    }

    private static float flatArcOf(String typeId, HullSize hullSize) {
        SkillType type = SkillTree.getType(typeId);
        float arc = 0f;
        for (SkillTypeEffect typeEffect : type == null ? List.<SkillTypeEffect>of() : type.effectsFor(hullSize, false)) {
            arc += typeEffect.effect() == ShieldSkillEffect.SHIELD_ARC_FLAT ? typeEffect.magnitude() : 0f;
        }
        return arc;
    }

    public static List<String> requiredTypeIds(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return requiredNodes(buildaround, hullSpec).stream().map(NpcRequiredNode::typeId).toList();
    }

    public static List<String> integratedTypeIds(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return requiredNodes(buildaround, hullSpec).stream().filter(NpcRequiredNode::integrated).map(NpcRequiredNode::typeId).toList();
    }

    public static boolean nodesFit(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return nodesShortfall(buildaround, hullSpec) == null;
    }

    public static NpcBuildaroundShortfall nodesShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        for (NpcRequiredNode node : requiredNodes(buildaround, hullSpec)) {
            NpcBuildaroundShortfall refusal = refusal(node, hullSpec);
            if (refusal != null) {
                return refusal;
            }
        }
        int nodesNeeded = nodesNeeded(buildaround, hullSpec);
        if (nodesNeeded == UNREACHABLE) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.UNREACHABLE_NODE, firstUnreachableTypeId(buildaround, hullSpec));
        }
        int nodeBudget = ShipLevelConfig.maxAllocatedNodesBesidesRoot();
        return nodesNeeded <= nodeBudget ? null
                : new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.TOO_MANY_NODES, null, null, nodesNeeded, nodeBudget);
    }

    private static String firstUnreachableTypeId(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        SkillTreeTopology topology = SkillTree.topology();
        List<String> rootIds = rootIdsFor(topology, rootDesignType(buildaround, hullSpec));
        for (String typeId : requiredTypeIds(buildaround, hullSpec)) {
            if (pathNodes(topology, List.of(typeId), rootIds) == UNREACHABLE) {
                return typeId;
            }
        }
        return null;
    }

    private static boolean hullTakes(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        return refusal(node, hullSpec) == null;
    }

    private static NpcBuildaroundShortfall refusal(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        SkillType type = SkillTree.getType(node.typeId());
        if (type != null && type.getTags().contains(SkillTags.AI_SUBSYSTEM)) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, node.typeId(), NpcBuildaroundShortfall.AI_SUBSYSTEM);
        }
        NpcBuildaroundShortfall typeShortfall = nodeShortfall(node);
        if (typeShortfall != null) {
            return typeShortfall;
        }
        String hullRefusal = hullRefusal(node.typeId(), hullSpec);
        if (hullRefusal != null) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, node.typeId(), hullRefusal);
        }
        NodeEligibility.Block block = NodeEligibility.check(reachableNodesOf(node.typeId()).get(0), null,
                hullContext(hullSpec).withCampaignTypes(Set.of(node.typeId())));
        return block == null ? null : NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, node.typeId(), blockDetail(block));
    }

    private static String blockDetail(NodeEligibility.Block block) {
        return block.detail() == null ? block.kind().name() : block.kind().name() + ": " + block.detail();
    }

    public static boolean wingsFit(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return wingsShortfall(buildaround, hullSpec) == null;
    }

    public static NpcBuildaroundShortfall wingsShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        if (buildaround.wingIds().isEmpty()) {
            return null;
        }
        int builtInWings = hullSpec.getBuiltInWings() == null ? 0 : hullSpec.getBuiltInWings().size();
        int freeBays = hullSpec.getFighterBays() - builtInWings;
        int wingsNeeded = buildaround.wingIds().size();
        return freeBays >= wingsNeeded ? null : new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.NO_FREE_BAY, null, null, freeBays, wingsNeeded);
    }

    public static NpcBuildaroundShortfall wingRoleShortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec, Set<String> knownWingIds) {
        if (buildaround.wingRole() == null) {
            return null;
        }
        if (knownWingIds.stream().map(GameSpecs::wingOrNull).noneMatch(wing -> wing != null && wing.getRole() == buildaround.wingRole())) {
            return NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NO_ROLE_WING, buildaround.wingRole().name());
        }
        int builtInWings = hullSpec.getBuiltInWings() == null ? 0 : hullSpec.getBuiltInWings().size();
        int freeBays = hullSpec.getFighterBays() - builtInWings;
        return freeBays > 0 ? null : new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.NO_FREE_BAY, null, null, freeBays, 1f);
    }

    public static int nodesNeeded(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        SkillTreeTopology topology = currentTopology();
        String designType = rootDesignType(buildaround, hullSpec);
        List<String> typeIds = requiredTypeIds(buildaround, hullSpec);
        String key = String.join(",", typeIds) + "|" + (NpcTreeRoots.hasRootFor(designType) ? designType.trim() : "") + "|" + openNodeCounts(typeIds);
        return NODES_NEEDED_BY_HULL.computeIfAbsent(key, unused -> pathNodes(topology, typeIds, rootIdsFor(topology, designType)));
    }

    private static SkillTreeTopology currentTopology() {
        SkillTreeTopology topology = SkillTree.topology();
        if (topology != cachedTopology) {
            NODES_NEEDED_BY_HULL.clear();
            CHOSEN_TYPE_BY_HULL.clear();
            MAIN_LAYER_BY_HULL.clear();
            cachedTopology = topology;
        }
        return topology;
    }

    private static String openNodeCounts(List<String> typeIds) {
        return String.join(",", typeIds.stream().map(typeId -> String.valueOf(reachableNodesOf(typeId).size())).toList());
    }

    public static boolean weaponsFit(NpcWeaponRules weaponRules, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette) {
        return weaponsShortfall(weaponRules, hullSpec, palette) == null;
    }

    public static NpcBuildaroundShortfall weaponsShortfall(NpcWeaponRules weaponRules, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette) {
        for (NpcWeaponRule rule : weaponRules.rules()) {
            if (rule.minimum() && rule.share() > 0f) {
                float reachable = reachableShare(rule, hullSpec, palette);
                if (reachable < rule.share()) {
                    return new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.WEAPON_SHARE, rule.property().id(), null, reachable, rule.share());
                }
            }
        }
        return null;
    }

    static float reachableShare(NpcWeaponRule rule, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette) {
        Map<String, String> builtInWeaponIds = hullSpec.getBuiltInWeapons() == null ? Map.of() : hullSpec.getBuiltInWeapons();
        float matchingWeight = 0f;
        float totalWeight = 0f;
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (!isMount(slot)) {
                continue;
            }
            float mountWeight = NpcWeaponShare.mountWeight(slot.getSlotSize());
            String builtInWeaponId = builtInWeaponIds.get(slot.getId());
            float bestMatch = 0f;
            if (builtInWeaponId != null) {
                bestMatch = rule.property().match(GameSpecs.weaponOrNull(builtInWeaponId));
            } else {
                for (WeaponSpecAPI weapon : palette) {
                    if (slot.weaponFits(weapon)) {
                        bestMatch = Math.max(bestMatch, rule.property().match(weapon));
                    }
                }
            }
            matchingWeight += mountWeight * bestMatch;
            totalWeight += mountWeight;
        }
        return totalWeight <= 0f ? 0f : matchingWeight / totalWeight;
    }

    private static String hullRefusal(String typeId, ShipHullSpecAPI hullSpec) {
        if (NpcSafetyOverrides.TYPE_ID.equals(typeId)) {
            if (hullSpec.getHullSize() == HullSize.CAPITAL_SHIP) {
                return NpcBuildaroundShortfall.CAPITAL;
            }
            return hullSpec.getFighterBays() > 0 ? NpcBuildaroundShortfall.CARRIER : null;
        }
        if (NpcCriticalPointArmor.TYPE_ID.equals(typeId)) {
            return NpcCriticalPointArmor.beatsHeavyArmor(hullSpec) ? null : NpcBuildaroundShortfall.HEAVY_ARMOR_AS_GOOD;
        }
        return NpcConvertedHangar.TYPE_ID.equals(typeId) && !NpcConvertedHangar.possibleOnHull(hullSpec) ? NpcBuildaroundShortfall.NO_HANGAR_CONVERSION : null;
    }

    private static boolean lockedWormhole(SkillType type) {
        return type.getTier().isWormhole() && SkillTypeUnlockStatus.lockedFor(null).test(type);
    }

    private static NodeEligibility.Context hullContext(ShipHullSpecAPI hullSpec) {
        Set<String> builtInMods = hullSpec.getBuiltInMods() == null ? Set.of() : new HashSet<>(hullSpec.getBuiltInMods());
        boolean automated = hullSpec.hasTag(Tags.AUTOMATED) || builtInMods.contains(HullMods.AUTOMATED);
        ShipProfile profile = new ShipProfile(hullSpec.getHullSize(), hullSpec.getShieldType(), hullSpec.getFighterBays(), mountableKinds(hullSpec), false,
                hullSpec.getArmorRating(), hullSpec.isPhase(), ShipSystemCharges.limited(hullSpec), ShipFacts.onlyBuiltInWings(hullSpec), false, automated,
                ShipProfile.scriptedHull(hullSpec), SecretsOfTheFrontierCompat.hasConcordShift(hullSpec), ShipProfile.hasLargeBallisticSlot(hullSpec));
        ShipFacts facts = ShipFacts.of(hullSpec, builtInMods::contains, builtInMods::contains);
        return new NodeEligibility.Context(List.of(), hullSpec.getShieldType(), facts, NpcBuildaroundFit::lockedWormhole, profile);
    }

    private static boolean isMount(WeaponSlotAPI slot) {
        WeaponType slotType = slot.getWeaponType();
        return slotType != null && !NOT_MOUNTS.contains(slotType) && !slot.isDecorative() && !slot.isSystemSlot() && !slot.isStationModule();
    }

    private static Set<WeaponKind> mountableKinds(ShipHullSpecAPI hullSpec) {
        Set<WeaponKind> kinds = EnumSet.noneOf(WeaponKind.class);
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (!isMount(slot)) {
                continue;
            }
            WeaponType slotType = slot.getWeaponType();
            if (mounts(slotType, WeaponType.BALLISTIC)) {
                kinds.add(WeaponKind.BALLISTIC);
            }
            if (mounts(slotType, WeaponType.MISSILE)) {
                kinds.add(WeaponKind.MISSILE);
            }
            if (mounts(slotType, WeaponType.ENERGY)) {
                kinds.addAll(EnumSet.of(WeaponKind.ENERGY, WeaponKind.NON_BEAM_ENERGY, WeaponKind.BEAM, WeaponKind.OFFENSIVE_BEAM));
            }
        }
        return kinds;
    }

    private static boolean mounts(WeaponType slotType, WeaponType weaponType) {
        return slotType == weaponType || slotType == WeaponType.UNIVERSAL
                || slotType == WeaponType.HYBRID && weaponType != WeaponType.MISSILE
                || slotType == WeaponType.COMPOSITE && weaponType != WeaponType.ENERGY
                || slotType == WeaponType.SYNERGY && weaponType != WeaponType.BALLISTIC;
    }

    private static List<SkillNode> reachableNodesOf(String typeId) {
        List<SkillNode> nodes = new ArrayList<>();
        for (SkillNode node : SkillTree.topology().sortedById()) {
            if (node.getType().getId().equals(typeId) && (inCoreVolume(node) || volumeOpens(node.getVolume())) && lockingGateTag(node) == null) {
                nodes.add(node);
            }
        }
        return nodes;
    }

    private static boolean volumeOpens(String volume) {
        String definitionId = WormholeAnchorDefinitions.definitionIdFor(volume);
        return definitionId != null && WormholeAnchorDefinitions.volumeActive(definitionId);
    }

    private static String lockingGateTag(SkillNode node) {
        String gateTag = NodeGates.lockingGateTag(node, null);
        if (gateTag != null || inCoreVolume(node)) {
            return gateTag;
        }
        String exitId = WormholeAnchorDefinitions.exitNodeId(WormholeAnchorDefinitions.definitionIdFor(node.getVolume()));
        return exitId == null ? null : NodeGates.lockingGateTag(SkillTree.get(exitId), null);
    }

    private static List<String> rootIdsFor(SkillTreeTopology topology, String designType) {
        List<String> rootIds = new ArrayList<>();
        for (SkillNode node : topology.sortedById()) {
            if (node.getType().getTier() == SkillTier.ROOT) {
                rootIds.add(node.getId());
            }
        }
        SkillNode designRoot = NpcTreeRoots.hasRootFor(designType) ? NpcTreeRoots.rootFor(designType) : null;
        return designRoot == null ? rootIds : List.of(designRoot.getId());
    }

    private static int pathNodes(SkillTreeTopology topology, List<String> typeIds, List<String> rootIds) {
        TreeSearch coreSearch = TreeSearch.from(topology, rootIds, node -> inCoreVolume(node) && !node.getType().getTier().isWormhole());
        Map<String, Integer> countByTypeId = new LinkedHashMap<>();
        typeIds.forEach(typeId -> countByTypeId.merge(typeId, 1, Integer::sum));
        Set<String> pathNodeIds = new HashSet<>();
        for (Map.Entry<String, Integer> typeCount : countByTypeId.entrySet()) {
            Set<String> typePaths = pathsTo(topology, coreSearch, typeCount.getKey(), typeCount.getValue());
            if (typePaths == null) {
                return UNREACHABLE;
            }
            pathNodeIds.addAll(typePaths);
        }
        return pathNodeIds.size();
    }

    private static Set<String> pathsTo(SkillTreeTopology topology, TreeSearch coreSearch, String typeId, int nodeCount) {
        List<Set<String>> paths = new ArrayList<>();
        for (SkillNode node : reachableNodesOf(typeId)) {
            Set<String> path = inCoreVolume(node) ? chain(coreSearch, node.getId()) : volumePath(topology, coreSearch, node);
            if (path != null) {
                paths.add(path);
            }
        }
        if (paths.size() < nodeCount) {
            return null;
        }
        paths.sort(Comparator.comparingInt(Set::size));
        Set<String> nearestPaths = new HashSet<>();
        paths.subList(0, nodeCount).forEach(nearestPaths::addAll);
        return nearestPaths;
    }

    private static Set<String> volumePath(SkillTreeTopology topology, TreeSearch coreSearch, SkillNode target) {
        String exitId = WormholeAnchorDefinitions.exitNodeId(WormholeAnchorDefinitions.definitionIdFor(target.getVolume()));
        Set<String> toStableLocation = null;
        for (SkillNode node : topology.sortedById()) {
            Set<String> path = node.getType().getTier() == SkillTier.STABLE_LOCATION ? chain(coreSearch, node.getId()) : null;
            if (path != null && (toStableLocation == null || path.size() < toStableLocation.size())) {
                toStableLocation = path;
            }
        }
        TreeSearch volumeSearch = TreeSearch.from(topology, List.of(exitId),
                node -> target.getVolume().equals(node.getVolume()) && !node.getType().getTier().isWormhole());
        Set<String> inVolume = chain(volumeSearch, target.getId());
        if (toStableLocation == null || inVolume == null) {
            return null;
        }
        Set<String> path = new HashSet<>(toStableLocation);
        path.addAll(inVolume);
        path.add(exitId);
        return path;
    }

    private static Set<String> chain(TreeSearch search, String nodeId) {
        if (!search.reaches(nodeId)) {
            return null;
        }
        Set<String> path = new HashSet<>();
        String pathNodeId = nodeId;
        while (pathNodeId != null && !search.isSeed(pathNodeId)) {
            path.add(pathNodeId);
            pathNodeId = search.parent(pathNodeId);
        }
        return path;
    }

    private static boolean inCoreVolume(SkillNode node) {
        return node.getVolume() == null || SkillTags.CORE_VOLUME.equals(node.getVolume());
    }
}
