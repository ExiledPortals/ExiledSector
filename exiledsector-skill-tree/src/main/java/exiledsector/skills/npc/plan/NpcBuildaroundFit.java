package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.NodeEligibility;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.ShipSystemCharges;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.WeaponKind;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcBuildaroundFit {

    private static final Set<WeaponType> NOT_MOUNTS = EnumSet.of(WeaponType.DECORATIVE, WeaponType.SYSTEM, WeaponType.STATION_MODULE,
            WeaponType.LAUNCH_BAY);
    public static final int UNREACHABLE = Integer.MAX_VALUE;
    private static final Map<String, Integer> NODES_NEEDED_BY_HULL = new ConcurrentHashMap<>();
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
        return usable(buildaround, knownWingIds) && nodesFit(buildaround, hullSpec) && wingsFit(buildaround, hullSpec)
                && weaponsFit(buildaround.weaponRules(), hullSpec, palette);
    }

    public static boolean usable(NpcBuildaround buildaround, Set<String> knownWingIds) {
        for (NpcRequiredNode node : buildaround.nodes()) {
            SkillType type = SkillTree.getType(node.typeId());
            if (node.ifEligible()) {
                continue;
            }
            if (type == null || lockedWormhole(type) || reachableNodesOf(node.typeId()).isEmpty() || node.integrated() && !type.isIntegrable()) {
                return false;
            }
        }
        for (String wingId : buildaround.wingIds()) {
            FighterWingSpecAPI wing = GameSpecs.wingOrNull(wingId);
            if (wing == null || !knownWingIds.contains(wingId) && NpcSplashStops.stops(wing)) {
                return false;
            }
        }
        return true;
    }

    public static List<NpcRequiredNode> requiredNodes(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> required = new ArrayList<>();
        int logisticsNodes = 0;
        for (NpcRequiredNode node : buildaround.nodes()) {
            if (node.appliesTo(hullSpec.getHullSize()) && !node.ifEligible()) {
                required.add(node);
                logisticsNodes += isLogistics(node) ? 1 : 0;
            }
        }
        for (NpcRequiredNode node : buildaround.nodes()) {
            if (node.appliesTo(hullSpec.getHullSize()) && node.ifEligible() && hullTakes(node, hullSpec)
                    && (!isLogistics(node) || logisticsNodes < LogisticsNodes.DEFAULT_CAP)) {
                required.add(node);
                logisticsNodes += isLogistics(node) ? 1 : 0;
            }
        }
        return required;
    }

    private static boolean isLogistics(NpcRequiredNode node) {
        SkillType type = SkillTree.getType(node.typeId());
        return type != null && LogisticsNodes.isLogistics(type);
    }

    public static List<String> requiredTypeIds(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return requiredNodes(buildaround, hullSpec).stream().map(NpcRequiredNode::typeId).toList();
    }

    public static List<String> integratedTypeIds(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        return requiredNodes(buildaround, hullSpec).stream().filter(NpcRequiredNode::integrated).map(NpcRequiredNode::typeId).toList();
    }

    public static boolean nodesFit(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        List<NpcRequiredNode> required = requiredNodes(buildaround, hullSpec);
        if (required.stream().filter(NpcBuildaroundFit::isLogistics).count() > LogisticsNodes.DEFAULT_CAP) {
            return false;
        }
        for (NpcRequiredNode node : required) {
            if (!hullTakes(node, hullSpec)) {
                return false;
            }
        }
        return nodesNeeded(buildaround, hullSpec) <= ShipLevelConfig.maxAllocatedNodesBesidesRoot();
    }

    private static boolean hullTakes(NpcRequiredNode node, ShipHullSpecAPI hullSpec) {
        SkillType type = SkillTree.getType(node.typeId());
        List<SkillNode> nodes = reachableNodesOf(node.typeId());
        return type != null && !type.getTags().contains(SkillTags.STATION_SUBSYSTEM) && !lockedWormhole(type) && !nodes.isEmpty()
                && (!node.integrated() || type.isIntegrable()) && hullAllows(node.typeId(), hullSpec)
                && NodeEligibility.check(nodes.get(0), null, hullContext(hullSpec).withCampaignTypes(Set.of(node.typeId()))) == null;
    }

    public static boolean wingsFit(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        if (buildaround.wingIds().isEmpty()) {
            return true;
        }
        int builtInWings = hullSpec.getBuiltInWings() == null ? 0 : hullSpec.getBuiltInWings().size();
        return hullSpec.getFighterBays() - builtInWings >= buildaround.wingIds().size();
    }

    public static int nodesNeeded(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
        SkillTreeTopology topology = SkillTree.topology();
        if (topology != cachedTopology) {
            NODES_NEEDED_BY_HULL.clear();
            cachedTopology = topology;
        }
        String designType = NpcFleetLeveller.designType(hullSpec);
        List<String> typeIds = requiredTypeIds(buildaround, hullSpec);
        String key = String.join(",", typeIds) + "|" + (NpcTreeRoots.hasRootFor(designType) ? designType.trim() : "");
        return NODES_NEEDED_BY_HULL.computeIfAbsent(key, unused -> pathNodes(topology, typeIds, rootIdsFor(topology, designType)));
    }

    public static boolean weaponsFit(NpcWeaponRules weaponRules, ShipHullSpecAPI hullSpec, Collection<WeaponSpecAPI> palette) {
        for (NpcWeaponRule rule : weaponRules.rules()) {
            if (rule.minimum() && rule.share() > 0f && reachableShare(rule, hullSpec, palette) < rule.share()) {
                return false;
            }
        }
        return true;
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

    private static boolean hullAllows(String typeId, ShipHullSpecAPI hullSpec) {
        if (NpcSafetyOverrides.TYPE_ID.equals(typeId)) {
            return hullSpec.getFighterBays() <= 0 && hullSpec.getHullSize() != HullSize.CAPITAL_SHIP;
        }
        return !NpcConvertedHangar.TYPE_ID.equals(typeId) || NpcConvertedHangar.possibleOnHull(hullSpec);
    }

    private static boolean lockedWormhole(SkillType type) {
        return type.getTier().isWormhole() && SkillTypeUnlockStatus.lockedFor(null).test(type);
    }

    private static NodeEligibility.Context hullContext(ShipHullSpecAPI hullSpec) {
        Set<String> builtInMods = hullSpec.getBuiltInMods() == null ? Set.of() : new HashSet<>(hullSpec.getBuiltInMods());
        boolean automated = hullSpec.hasTag(Tags.AUTOMATED) || builtInMods.contains(HullMods.AUTOMATED);
        ShipProfile profile = new ShipProfile(hullSpec.getHullSize(), hullSpec.getShieldType(), hullSpec.getFighterBays(), mountableKinds(hullSpec), false,
                hullSpec.getArmorRating(), hullSpec.isPhase(), ShipSystemCharges.limited(hullSpec), ShipFacts.onlyBuiltInWings(hullSpec), false, automated,
                ShipProfile.scriptedHull(hullSpec), SecretsOfTheFrontierCompat.hasConcordShift(hullSpec));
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
            if (node.getType().getId().equals(typeId) && (inCoreVolume(node) || volumeOpens(node.getVolume()))) {
                nodes.add(node);
            }
        }
        return nodes;
    }

    private static boolean volumeOpens(String volume) {
        String definitionId = WormholeAnchorDefinitions.definitionIdFor(volume);
        return definitionId != null && WormholeAnchorDefinitions.volumeActive(definitionId);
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
        Set<String> pathNodeIds = new HashSet<>();
        for (String typeId : typeIds) {
            Set<String> typePath = pathTo(topology, coreSearch, typeId);
            if (typePath == null) {
                return UNREACHABLE;
            }
            pathNodeIds.addAll(typePath);
        }
        return pathNodeIds.size();
    }

    private static Set<String> pathTo(SkillTreeTopology topology, TreeSearch coreSearch, String typeId) {
        Set<String> bestPath = null;
        for (SkillNode node : reachableNodesOf(typeId)) {
            Set<String> path = inCoreVolume(node) ? chain(coreSearch, node.getId()) : volumePath(topology, coreSearch, node);
            if (path != null && (bestPath == null || path.size() < bestPath.size())) {
                bestPath = path;
            }
        }
        return bestPath;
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
