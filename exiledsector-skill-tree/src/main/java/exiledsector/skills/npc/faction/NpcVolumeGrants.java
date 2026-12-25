package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.Easing;
import exiledsector.data.WeightedPick;
import exiledsector.items.ItemDefinition;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrantWriter;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcBuildRequest;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcRelevance;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcRoleProfile;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.tags.WeaponKind;
import exiledsector.skills.unlock.NodeGates;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

public final class NpcVolumeGrants {

    public record Offer(int notables, int smallNodes) {
    }

    public record Grant(String nodeId, String reason, String wheelOf) {
    }

    public record Picks(String volume, List<Grant> notables, List<Grant> smallNodes) {

        public static final Picks NONE = new Picks(null, List.of(), List.of());

        public List<String> nodeIds() {
            List<String> nodeIds = new ArrayList<>(notables.size() + smallNodes.size());
            notables.forEach(grant -> nodeIds.add(grant.nodeId()));
            smallNodes.forEach(grant -> nodeIds.add(grant.nodeId()));
            return nodeIds;
        }

        public Set<String> notablesMissingFrom(Predicate<String> placed) {
            Set<String> missing = new LinkedHashSet<>();
            notables.forEach(grant -> {
                if (!placed.test(grant.nodeId())) {
                    missing.add(grant.nodeId());
                }
            });
            return missing;
        }

        public List<String> keptIn(Predicate<String> placed) {
            List<String> kept = new ArrayList<>();
            notables.forEach(grant -> {
                if (placed.test(grant.nodeId())) {
                    kept.add(grant.nodeId());
                }
            });
            smallNodes.forEach(grant -> {
                if (placed.test(grant.nodeId()) && placed.test(grant.wheelOf())) {
                    kept.add(grant.nodeId());
                }
            });
            return kept;
        }
    }

    private record Fit(float score, String reason) {
    }

    static final Offer LOW_OFFER = new Offer(1, 2);
    static final Offer FACTION_OFFER = new Offer(2, 3);
    static final Offer ELITE_OFFER = new Offer(5, 6);
    static final float FAMILY_SHARE_FLOOR = 0.25f;
    static final float FAMILY_FIT_SHARE = 0.6f;
    static final float AXIS_FLOOR = 0.35f;
    static final float AXIS_BESIDE_FAMILY_BASE = 0.75f;
    static final float AXIS_BESIDE_FAMILY_SHARE = 0.5f;
    static final float BROAD_FAMILY_SHARE = 0.5f;
    static final float REQUIRED_FAMILY_LEAN = 1.5f;
    static final float LOADOUT_NEUTRAL = 0.05f;
    static final float RELEVANCE_SHARE = 0.1f;
    static final float FLEET_LEAD_LEAN = 3f;
    static final float DEFENCE_LAYER_LEAN = 1.5f;
    static final float OTHER_DEFENCE_LAYER_LEAN = 0.5f;
    static final int MAX_WHEEL_DISTANCE = 3;
    static final String FLEET_LEAD_JOB = "anchor";
    private static final String STRIKECRAFT_TAG = "strikecraft";
    private static final String BROAD_FAMILY_TAG = "energy";
    private static final String REQUIREMENT_PREFIX = "req_";
    private static final String NEUTRAL_REASON = "general";
    private static final String FLEET_LEAD_REASON = "leads the fleet";
    private static final String FIRST_REASON = "first";
    private static final String LAYER_REASON_SUFFIX = " layer";
    private static final String WHEEL_REASON = "wheel of ";
    private static final String ORIGIN_PREFIX = "volume_";
    private static final String VOLUME_NAME_PREFIX = "hyperspace.volume.";
    private static final Set<String> FLEET_LEAD_TAGS = Set.of("aura", "fleet_support", "nearby_ships");
    private static final Map<String, WeaponKind> KIND_BY_FAMILY_TAG = Map.of(
            "ballistic", WeaponKind.BALLISTIC, "energy", WeaponKind.ENERGY, "non_beam_energy", WeaponKind.NON_BEAM_ENERGY,
            "beam", WeaponKind.OFFENSIVE_BEAM, "missile", WeaponKind.MISSILE);

    private NpcVolumeGrants() {
    }

    public static Offer offerFor(NpcBuildQuality quality, float levelShare) {
        if (quality == NpcBuildQuality.LOW) {
            return LOW_OFFER;
        }
        if (quality != NpcBuildQuality.UNCAPPED) {
            return FACTION_OFFER;
        }
        float share = Easing.unit(levelShare);
        return new Offer(Math.round(Easing.lerp(FACTION_OFFER.notables(), ELITE_OFFER.notables(), share)),
                Math.round(Easing.lerp(FACTION_OFFER.smallNodes(), ELITE_OFFER.smallNodes(), share)));
    }

    public static String volumeOf(String factionId) {
        if (factionId == null) {
            return null;
        }
        String volume = NpcFactionVolumes.volumeFor(factionId);
        if (volume == null) {
            for (ItemDefinition anchor : WormholeAnchorDefinitions.factionAnchors(factionId)) {
                volume = WormholeAnchorDefinitions.volume(anchor.id());
                if (volume != null) {
                    break;
                }
            }
        }
        return volume == null || SkillTags.CORE_VOLUME.equals(volume) ? null : volume;
    }

    public static NpcGrantOrigin originFor(String volume) {
        return new NpcGrantOrigin(SkillTreeDomain.ID, ORIGIN_PREFIX + volume, VOLUME_NAME_PREFIX + volume, true, NpcTreeConfig.NPC_TREES_ON);
    }

    public static List<NpcGrantOrigin> origins() {
        List<NpcGrantOrigin> origins = new ArrayList<>();
        for (String volume : SkillTags.VOLUME) {
            if (!SkillTags.CORE_VOLUME.equals(volume)) {
                origins.add(originFor(volume));
            }
        }
        return origins;
    }

    public static Picks pick(String volume, NpcBuildRequest request, float levelShare, Random random) {
        return pick(volume, request, levelShare, Set.of(), random);
    }

    public static Picks pick(String volume, NpcBuildRequest request, float levelShare, Set<String> rejectedNotableIds, Random random) {
        if (volume == null || SkillTags.CORE_VOLUME.equals(volume) || request == null || request.profile() == null) {
            return Picks.NONE;
        }
        return new Selection(volume, request, rejectedNotableIds, random).pick(offerFor(request.buildQuality(), levelShare));
    }

    public static void detach(ShipSkillData shipData, Collection<String> volumeNodeIds) {
        for (String nodeId : volumeNodeIds) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && shipData.isFleetGranted(nodeId)) {
                ShipTrees.deallocate(shipData, node);
            }
        }
    }

    public static void record(CampaignFleetAPI npcFleet, String memberId, String volume, List<String> nodeIds) {
        if (npcFleet == null || memberId == null || volume == null) {
            return;
        }
        NpcGrantOrigin origin = originFor(volume);
        NpcGrantSet recorded = NpcGrants.recorded(npcFleet).set(origin);
        if (nodeIds.isEmpty() && (recorded == null || !recorded.byMemberId().containsKey(memberId))) {
            return;
        }
        NpcGrantWriter writer = NpcGrants.writer(origin);
        if (recorded != null) {
            Set<String> memberIds = memberIdsOf(npcFleet);
            recorded.byMemberId().forEach((recordedMemberId, grants) -> {
                if (!recordedMemberId.equals(memberId) && memberIds.contains(recordedMemberId)) {
                    writer.memberNodes(recordedMemberId, grants.nodeIds());
                }
            });
        }
        writer.memberNodes(memberId, nodeIds).writeTo(npcFleet);
    }

    private static Set<String> memberIdsOf(CampaignFleetAPI npcFleet) {
        if (npcFleet.getFleetData() == null) {
            return Set.of();
        }
        Set<String> memberIds = new HashSet<>();
        for (FleetMemberAPI member : npcFleet.getFleetData().getMembersListCopy()) {
            memberIds.add(member.getId());
        }
        return memberIds;
    }

    private static final class Selection {

        private final String volume;
        private final NpcBuildRequest request;
        private final Random random;
        private final SkillTreeTopology topology = SkillTree.topology();
        private final NpcMomentum momentum;
        private final NpcRelevance relevance;
        private final NpcRoleProfile loadout;
        private final ShipFacts facts;
        private final Set<NpcDefenceLayer> defenceLayers;
        private final Set<String> excluded;
        private final List<AllocatedNode> held = new ArrayList<>();
        private final List<SkillNode> volumeGoals = new ArrayList<>();
        private final boolean leadsFleet;
        private final boolean fastHull;

        Selection(String volume, NpcBuildRequest request, Set<String> rejectedNotableIds, Random random) {
            this.volume = volume;
            this.request = request;
            this.random = random;
            this.momentum = NpcMomentum.over(topology);
            this.relevance = NpcRelevance.of(request.profile(), request.weaponShare(), request.hullMods().permanent(), request.focusSources());
            this.loadout = NpcWeaponProfiles.loadoutOf(request.fittedWeaponIds(), weapon -> true).profile();
            Set<String> installed = request.hullMods().installed();
            this.facts = request.profile().facts(installed::contains, request.hullId(), request.hullMods().permanent()::contains);
            this.defenceLayers = defenceLayersOf(request.profile());
            this.excluded = new HashSet<>(rejectedNotableIds);
            this.leadsFleet = request.profile().flagship() || FLEET_LEAD_JOB.equals(request.jobId());
            this.fastHull = NpcFastHulls.fast(request.hullId());
            for (String grantedNodeId : request.grantedNodeIds()) {
                if (topology.node(grantedNodeId) != null && !excluded.contains(grantedNodeId)) {
                    take(grantedNodeId);
                }
            }
            for (SkillNode node : topology.sortedById()) {
                if (volume.equals(node.getVolume()) && NpcGoalTier.isGoal(node.getType().getTier())) {
                    volumeGoals.add(node);
                }
            }
        }

        private static Set<NpcDefenceLayer> defenceLayersOf(ShipProfile profile) {
            if (NpcRoleFact.PHASE.valueFor(profile, NpcWeaponShare.NONE) > 0f) {
                return EnumSet.of(NpcDefenceLayer.PHASE, NpcDefenceLayer.ARMOUR);
            }
            if (NpcRoleFact.SHIELD.valueFor(profile, NpcWeaponShare.NONE) <= 0f) {
                return EnumSet.of(NpcDefenceLayer.ARMOUR);
            }
            return NpcRoleFact.heavilyArmoured(profile) ? EnumSet.of(NpcDefenceLayer.SHIELD, NpcDefenceLayer.ARMOUR) : EnumSet.of(NpcDefenceLayer.SHIELD);
        }

        Picks pick(Offer offer) {
            List<Grant> notables = pickNotables(offer.notables());
            if (notables.isEmpty()) {
                return Picks.NONE;
            }
            return new Picks(volume, notables, pickSmallNodes(notables, offer.smallNodes()));
        }

        private List<Grant> pickNotables(int count) {
            List<Grant> picked = new ArrayList<>();
            while (picked.size() < count) {
                Map<String, Fit> candidates = notableCandidates();
                if (candidates.isEmpty()) {
                    break;
                }
                List<String> takenFirst = new ArrayList<>(candidates.keySet());
                takenFirst.removeIf(nodeId -> !NpcNodeTags.takenFirstBy(topology.node(nodeId).getType(), request.profile(), request.weaponShare()));
                List<String> pool = takenFirst.isEmpty() ? List.copyOf(candidates.keySet()) : takenFirst;
                String nodeId = picked.isEmpty() || !takenFirst.isEmpty() ? bestMatch(pool, candidates)
                        : WeightedPick.pick(pool, id -> candidates.get(id).score(), random);
                if (nodeId == null) {
                    break;
                }
                take(nodeId);
                String reason = candidates.get(nodeId).reason();
                picked.add(new Grant(nodeId, takenFirst.isEmpty() ? reason : FIRST_REASON + ", " + reason, null));
            }
            return picked;
        }

        private static String bestMatch(List<String> pool, Map<String, Fit> candidates) {
            return pool.stream()
                    .max(Comparator.comparingDouble((String nodeId) -> candidates.get(nodeId).score()).thenComparing(Comparator.reverseOrder()))
                    .orElse(null);
        }

        private Map<String, Fit> notableCandidates() {
            Map<String, Fit> candidates = new LinkedHashMap<>();
            for (SkillNode node : volumeGoals) {
                if (!grantable(node)) {
                    continue;
                }
                Fit fit = notableFit(node.getType());
                if (fit != null && fit.score() > 0f) {
                    candidates.put(node.getId(), fit);
                }
            }
            if (fastHull && candidates.keySet().stream().anyMatch(nodeId -> !mainlyMobility(nodeId))) {
                candidates.keySet().removeIf(this::mainlyMobility);
            }
            return candidates;
        }

        private boolean mainlyMobility(String nodeId) {
            return NpcMobility.mainlyServes(topology.node(nodeId).getType());
        }

        private Fit notableFit(SkillType type) {
            if (!scoresOnRequiredAxes(type)) {
                return null;
            }
            List<String> reasons = new ArrayList<>();
            float loadoutFit = 1f;
            boolean related = false;
            Set<String> familyTags = familyTags(type);
            if (!familyTags.isEmpty()) {
                String strongestTag = null;
                float strongestShare = 0f;
                float strongestFit = 0f;
                for (String familyTag : familyTags) {
                    float share = familyShare(familyTag);
                    float fit = BROAD_FAMILY_TAG.equals(familyTag) ? share * BROAD_FAMILY_SHARE : share;
                    if (share >= FAMILY_SHARE_FLOOR && fit > strongestFit) {
                        strongestShare = share;
                        strongestFit = fit;
                        strongestTag = familyTag;
                    }
                }
                if (strongestTag == null) {
                    return null;
                }
                loadoutFit *= FAMILY_FIT_SHARE * strongestFit * (requires(type, strongestTag) ? REQUIRED_FAMILY_LEAN : 1f);
                reasons.add(String.format(Locale.ROOT, "%s weapons %.0f%%", strongestTag, strongestShare * 100f));
                related = true;
            }
            Set<String> keys = keysOf(type);
            Map<NpcWeaponAxis, Float> axisWeights = axisWeights(keys);
            if (!axisWeights.isEmpty()) {
                NpcWeaponAxis strongestAxis = null;
                float strongestFit = 0f;
                for (Map.Entry<NpcWeaponAxis, Float> axis : axisWeights.entrySet()) {
                    float fit = axis.getValue() * loadout.score(axis.getKey());
                    if (fit > strongestFit) {
                        strongestFit = fit;
                        strongestAxis = axis.getKey();
                    }
                }
                if (familyTags.isEmpty() && strongestFit < AXIS_FLOOR) {
                    return null;
                }
                if (strongestAxis != null) {
                    loadoutFit *= familyTags.isEmpty() ? strongestFit : AXIS_BESIDE_FAMILY_BASE + AXIS_BESIDE_FAMILY_SHARE * strongestFit;
                    reasons.add(String.format(Locale.ROOT, "%s %.2f", strongestAxis.id(), strongestFit));
                    related = true;
                }
            }
            if (!related) {
                loadoutFit = LOADOUT_NEUTRAL;
                reasons.add(NEUTRAL_REASON);
            }
            float score = loadoutFit * (1f + RELEVANCE_SHARE * relevance.of(type.getTags(), NpcNodeTags.of(type))) * momentum.multiplier(type)
                    * request.buildQuality().powerMultiplier(NpcNodeTags.powerOf(type));
            Set<NpcDefenceLayer> servedLayers = NpcDefenceLayer.servedBy(keys);
            if (!servedLayers.isEmpty()) {
                Set<NpcDefenceLayer> ownLayers = EnumSet.copyOf(servedLayers);
                ownLayers.retainAll(defenceLayers);
                if (ownLayers.isEmpty()) {
                    score *= OTHER_DEFENCE_LAYER_LEAN;
                } else {
                    score *= DEFENCE_LAYER_LEAN;
                    reasons.add(ownLayers.iterator().next().name().toLowerCase(Locale.ROOT) + LAYER_REASON_SUFFIX);
                }
            }
            if (leadsFleet && type.getTags().stream().anyMatch(FLEET_LEAD_TAGS::contains)) {
                score *= FLEET_LEAD_LEAN;
                reasons.add(FLEET_LEAD_REASON);
            }
            return new Fit(score, String.join(", ", reasons));
        }

        private boolean scoresOnRequiredAxes(SkillType type) {
            for (String axisId : NpcNodeTags.requiredAxisIds(type)) {
                NpcWeaponAxis axis = NpcWeaponAxis.byId(axisId);
                if (axis == null || loadout.score(axis) < AXIS_FLOOR) {
                    return false;
                }
            }
            return true;
        }

        private static boolean requires(SkillType type, String familyTag) {
            return type.getTags().stream().anyMatch(tag -> tag.startsWith(REQUIREMENT_PREFIX + familyTag));
        }

        private static Set<String> familyTags(SkillType type) {
            Set<String> familyTags = new LinkedHashSet<>();
            for (String tag : type.getTags()) {
                if (KIND_BY_FAMILY_TAG.containsKey(tag) || STRIKECRAFT_TAG.equals(tag)) {
                    familyTags.add(tag);
                }
            }
            return familyTags;
        }

        private float familyShare(String familyTag) {
            if (STRIKECRAFT_TAG.equals(familyTag)) {
                return request.profile().fighterBays() > 0 ? 1f : 0f;
            }
            return request.weaponShare().of(KIND_BY_FAMILY_TAG.get(familyTag));
        }

        private static Set<String> keysOf(SkillType type) {
            Set<String> keys = new LinkedHashSet<>(type.getTags());
            NpcNodeTags.of(type).forEach((tag, weight) -> {
                if (weight > 0f) {
                    keys.add(tag);
                }
            });
            return keys;
        }

        private static Map<NpcWeaponAxis, Float> axisWeights(Set<String> keys) {
            Map<NpcWeaponAxis, Float> weightByAxis = new LinkedHashMap<>();
            for (String key : keys) {
                for (NpcWeaponAxis axis : NpcAxisTags.axesServedBy(key)) {
                    float weight = NpcAxisTags.tagsFor(axis).getOrDefault(key, 0f);
                    weightByAxis.merge(axis, weight, Math::max);
                }
            }
            return weightByAxis;
        }

        private List<Grant> pickSmallNodes(List<Grant> notables, int count) {
            List<Grant> picked = new ArrayList<>();
            Map<String, List<String>> wheelByNotable = new LinkedHashMap<>();
            notables.forEach(notable -> wheelByNotable.put(notable.nodeId(), wheelOf(notable.nodeId())));
            if (fastHull) {
                pickFromWheels(wheelByNotable, count, nodeId -> !mainlyMobility(nodeId), picked);
            }
            pickFromWheels(wheelByNotable, count, nodeId -> true, picked);
            return picked;
        }

        private void pickFromWheels(Map<String, List<String>> wheelByNotable, int count, Predicate<String> allowed, List<Grant> picked) {
            wheelByNotable.forEach((notableId, wheelNodeIds) -> {
                Deque<String> wheel = new ArrayDeque<>(wheelNodeIds);
                while (picked.size() < count && !wheel.isEmpty()) {
                    String nodeId = wheel.poll();
                    if (allowed.test(nodeId) && grantable(topology.node(nodeId))) {
                        take(nodeId);
                        picked.add(new Grant(nodeId, WHEEL_REASON + notableId, notableId));
                    }
                }
            });
        }

        private List<String> wheelOf(String notableId) {
            SkillType notableType = topology.node(notableId).getType();
            Set<String> notableKeys = NpcMomentum.linkKeys(notableType);
            Map<String, Integer> distanceById = new HashMap<>();
            Deque<String> frontier = new ArrayDeque<>();
            distanceById.put(notableId, 0);
            frontier.add(notableId);
            List<String> wheel = new ArrayList<>();
            while (!frontier.isEmpty()) {
                String nodeId = frontier.poll();
                int distance = distanceById.get(nodeId);
                if (distance >= MAX_WHEEL_DISTANCE) {
                    continue;
                }
                for (String neighbourId : neighbours(nodeId)) {
                    SkillNode neighbour = topology.node(neighbourId);
                    if (neighbour == null || distanceById.containsKey(neighbourId) || !volume.equals(neighbour.getVolume())
                            || neighbour.getType().getTier() != SkillTier.SMALL || neighbour.getType().isChoice()) {
                        continue;
                    }
                    distanceById.put(neighbourId, distance + 1);
                    wheel.add(neighbourId);
                    frontier.add(neighbourId);
                }
            }
            Collections.shuffle(wheel, random);
            wheel.sort(Comparator.comparingInt((String nodeId) -> distanceById.get(nodeId))
                    .thenComparing(nodeId -> Collections.disjoint(NpcMomentum.linkKeys(topology.node(nodeId).getType()), notableKeys)));
            return wheel;
        }

        private Set<String> neighbours(String nodeId) {
            Set<String> neighbours = new LinkedHashSet<>(topology.node(nodeId).getConnectedNodeIds());
            topology.dependents(nodeId).forEach(dependent -> neighbours.add(dependent.getId()));
            return neighbours;
        }

        private boolean grantable(SkillNode node) {
            SkillType type = node.getType();
            if (excluded.contains(node.getId()) || !ShipTrees.isFleetGrantable(node) || type.isChoice() || NpcMomentum.doesNothingInBattle(type)
                    || NpcNodeTags.neverTakenBy(type, request.profile(), request.weaponShare()) || momentum.conflicts(type)
                    || NodeGates.isLocked(node, null)) {
                return false;
            }
            ShieldType fittedShieldType = shieldType();
            ShipProfile profile = request.profile();
            NodeEligibility.Context eligibility = fittedShieldType == profile.shieldType()
                    ? new NodeEligibility.Context(held, fittedShieldType, facts, null, profile)
                    : fittedContext(profile.withShieldTypeAndFighterBays(fittedShieldType, profile.fighterBays()));
            return NodeEligibility.check(node, null, eligibility) == null;
        }

        private NodeEligibility.Context fittedContext(ShipProfile fittedProfile) {
            Set<String> installed = request.hullMods().installed();
            ShipFacts fittedFacts = fittedProfile.facts(installed::contains, request.hullId(), request.hullMods().permanent()::contains);
            return new NodeEligibility.Context(held, fittedProfile.shieldType(), fittedFacts, null, fittedProfile);
        }

        private ShieldType shieldType() {
            List<SkillEffect> heldEffects = new ArrayList<>();
            for (AllocatedNode allocated : held) {
                for (SkillTypeEffect effect : allocated.effectiveType().effectsFor(request.profile().hullSize())) {
                    heldEffects.add(effect.effect());
                }
            }
            return ShieldSkillEffect.resolveDisplayShieldType(request.profile().shieldType(), heldEffects);
        }

        private void take(String nodeId) {
            SkillNode node = topology.node(nodeId);
            AllocatedNode allocated = AllocatedNode.planned(node, null);
            held.add(allocated);
            excluded.add(nodeId);
            momentum.record(allocated.effectiveType());
        }
    }
}
