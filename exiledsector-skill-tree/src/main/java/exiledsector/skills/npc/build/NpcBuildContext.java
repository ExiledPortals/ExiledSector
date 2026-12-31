package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.elite.NpcAuraReservation;
import exiledsector.skills.npc.elite.NpcCriticalStrikeNodes;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

final class NpcBuildContext {

    private final ShipSkillData shipData;
    private final SkillTreeTopology topology = SkillTree.topology();
    private final ShipProfile profile;
    private final NpcWeaponShare weaponShare;
    private final Predicate<SkillType> lockedTypes;
    private final Random random;
    private final NpcMomentum momentum;
    private final List<NpcBuildStep> steps = new ArrayList<>();
    private final Set<String> rejectedNodeIds = new HashSet<>();
    private final Map<SkillType, Boolean> neverTakenByType = new IdentityHashMap<>();
    private final Set<String> requiredTypeIds;
    private final NpcBuildaroundNeeds buildaroundNeeds;
    private final Set<String> integratedTypeIds;
    private final NpcTechLevel affinity;
    private final Set<String> openedVolumes = new HashSet<>();
    private final Map<SkillType, Boolean> eliteLeanByType = new IdentityHashMap<>();
    private NpcBuildIdentity identity;
    private NpcIdentityShares identityShares;
    private final NpcAffinityValue affinityValue;
    private final boolean safetyOverridesPossible;
    private final boolean fastHull;
    private final boolean carrier;
    private final NpcEliteModifiers eliteModifiers;
    private Boolean safetyOverridesDecision;
    private int raisedLogisticsSlots;

    NpcBuildContext(NpcBuildRequest request, ShipSkillData shipData, Random random) {
        this.shipData = shipData;
        this.profile = request.profile();
        this.weaponShare = request.weaponShare();
        this.lockedTypes = request.lockedTypes();
        this.buildaroundNeeds = request.buildaroundNeeds();
        Set<String> buildaroundTypeIds = new LinkedHashSet<>(buildaroundNeeds.requiredTypeIds());
        buildaroundTypeIds.addAll(buildaroundNeeds.optionalTypeIds());
        this.requiredTypeIds = Collections.unmodifiableSet(buildaroundTypeIds);
        this.integratedTypeIds = Set.copyOf(buildaroundNeeds.integratedTypeIds());
        this.affinity = buildaroundNeeds.affinity();
        this.random = random;
        this.momentum = NpcMomentum.over(topology);
        this.affinityValue = new NpcAffinityValue(profile.hullSize());
        this.identity = NpcBuildIdentity.focusOf(weaponShare, request.hullFrame());
        this.carrier = identity.frame() != NpcBuildIdentity.Frame.GUNSHIP;
        this.eliteModifiers = request.eliteModifiers();
        this.fastHull = NpcFastHulls.fast(request.hullId());
        this.safetyOverridesPossible = NpcSafetyOverrides.possibleOn(profile, request.hullFrame(), eliteModifiers);
    }

    boolean fastHull() {
        return fastHull;
    }

    boolean carrier() {
        return carrier;
    }

    NpcEliteModifiers eliteModifiers() {
        return eliteModifiers;
    }

    float reservedPercent(SkillType addedType) {
        List<SkillType> treeTypes = new ArrayList<>();
        for (AllocatedNode allocated : AllocatedNode.of(shipData)) {
            treeTypes.add(allocated.effectiveType());
        }
        if (addedType != null) {
            treeTypes.add(addedType);
        }
        return NpcAuraReservation.reservedPercent(eliteModifiers.auraHullItemIds(), treeTypes, profile.hullSize());
    }

    boolean eliteLeansOn(SkillType type) {
        if (type == null || NpcEliteModifiers.NONE.equals(eliteModifiers)) {
            return false;
        }
        return eliteLeanByType.computeIfAbsent(type, candidateType -> eliteModifiers.auraShip() && NpcAuraReservation.supportsAuras(candidateType)
                || eliteModifiers.criticalStrikes() && NpcCriticalStrikeNodes.servesFocus(candidateType, identity.focusFamilies()));
    }

    private boolean reservationCannotCarry(SkillType type) {
        return eliteModifiers.auraShip() && NpcAuraReservation.carriesReservingAura(type)
                && NpcAuraReservation.overThreshold(reservedPercent(type));
    }

    ShipSkillData shipData() {
        return shipData;
    }

    SkillTreeTopology topology() {
        return topology;
    }

    SkillNode node(String nodeId) {
        return topology.node(nodeId);
    }

    String rootId() {
        return StartingRoots.resolveId(shipData);
    }

    ShipProfile profile() {
        return profile;
    }

    NpcWeaponShare weaponShare() {
        return weaponShare;
    }

    Random random() {
        return random;
    }

    NpcMomentum momentum() {
        return momentum;
    }

    NpcBuildIdentity identity() {
        return identity;
    }

    void installIdentity(NpcBuildIdentity fullIdentity) {
        identity = fullIdentity;
        eliteLeanByType.clear();
        identityShares = new NpcIdentityShares(fullIdentity);
        affinityValue.clear();
        for (AllocatedNode allocated : AllocatedNode.of(shipData)) {
            affinityValue.record(allocated.effectiveType());
            if (isCharged(allocated.node())) {
                identityShares.record(allocated.effectiveType());
            }
        }
    }

    boolean hasFullIdentity() {
        return identityShares != null;
    }

    NpcAffinityValue affinityValue() {
        return affinityValue;
    }

    private boolean isCharged(SkillNode node) {
        SkillTier tier = node.getType().getTier();
        return tier != SkillTier.ROOT && !tier.isWormhole() && !shipData.isFleetGranted(node.getId());
    }

    void recordPlaced(SkillNode placedNode, SkillType effectiveType) {
        affinityValue.record(effectiveType);
        if (identityShares != null && isCharged(placedNode)) {
            identityShares.record(effectiveType);
        }
    }

    float identityPressure(SkillType candidateType) {
        return identityShares == null ? 1f : identityShares.pressure(candidateType);
    }

    boolean identityFloorUnmet() {
        return identityShares != null && identityShares.floorUnmet();
    }

    boolean servesUnmetIdentityFloor(SkillType candidateType) {
        return identityShares != null && identityShares.servesUnmetFloor(candidateType);
    }

    int layerNodes(NpcDefenceLayer layer) {
        return identityShares == null ? 0 : identityShares.layerNodes(layer);
    }

    float layerShare(NpcDefenceLayer layer) {
        return identityShares == null ? 0f : identityShares.layerShare(layer);
    }

    boolean supplementRoomLeft() {
        return identityShares != null && identityShares.supplementRoomLeft();
    }

    boolean routeKeepsSupplementShare(List<NpcPathStep> pathSteps) {
        if (identityShares == null) {
            return true;
        }
        int newChargedNodes = 0;
        int newSupplementNodes = 0;
        for (NpcPathStep step : pathSteps) {
            if (step.wormholeExit() || shipData.isAllocated(step.node().getId()) || !isCharged(step.node())) {
                continue;
            }
            newChargedNodes++;
            if (identityShares.isSupplement(AllocatedNode.planned(step.node(), step.option()).effectiveType())) {
                newSupplementNodes++;
            }
        }
        return newSupplementNodes == 0 || identityShares.admitsRoute(newChargedNodes, newSupplementNodes);
    }

    boolean safetyOverridesPossible() {
        return safetyOverridesPossible;
    }

    void decideSafetyOverrides(boolean safetyOverrides) {
        safetyOverridesDecision = safetyOverrides;
    }

    NpcBuildaroundNeeds buildaroundNeeds() {
        return buildaroundNeeds;
    }

    Set<String> requiredTypeIds() {
        return requiredTypeIds;
    }

    NpcTechLevel affinity() {
        return affinity;
    }

    NodeEligibility.LogisticsRule logisticsRule() {
        return new NodeEligibility.LogisticsRule(LogisticsNodes.cap(shipData) + raisedLogisticsSlots, true);
    }

    boolean logisticsCapFull() {
        return LogisticsNodes.allocated(shipData) >= logisticsRule().cap();
    }

    void raiseLogisticsCap() {
        raisedLogisticsSlots++;
    }

    void lowerLogisticsCap() {
        raisedLogisticsSlots--;
    }

    boolean mustIntegrate(SkillType effectiveType) {
        return effectiveType != null && integratedTypeIds.contains(effectiveType.getId());
    }

    boolean neverTaken(SkillType type) {
        if (requiredTypeIds.contains(type.getId())) {
            return false;
        }
        boolean bannedSafetyOverrides = NpcSafetyOverrides.isSafetyOverrides(type)
                && (!safetyOverridesPossible || Boolean.FALSE.equals(safetyOverridesDecision));
        if (bannedSafetyOverrides || Boolean.TRUE.equals(safetyOverridesDecision) && NpcTargetingCore.isTargetingCore(type)
                || carrier && NpcTargetingCore.isTargetingCore(type) && !NpcTargetingCore.isUnifiedTargetingCore(type)
                || reservationCannotCarry(type) || identity.lacksLayerFor(type)) {
            return true;
        }
        return neverTakenByType.computeIfAbsent(type, candidateType -> NpcNodeTags.neverTakenBy(candidateType, profile, weaponShare)
                || removesTheBaysOfAStrikecraftFocus(candidateType));
    }

    private boolean removesTheBaysOfAStrikecraftFocus(SkillType type) {
        if (!identity.focusFamilies().contains(NpcWeaponFamily.STRIKECRAFT)) {
            return false;
        }
        for (SkillTypeEffect effect : type.getEffects()) {
            if (effect.effect() == FighterSkillEffect.REMOVE_ALL_FIGHTER_BAYS) {
                return true;
            }
        }
        return false;
    }

    boolean opensVolume(String volume) {
        return volume != null && openedVolumes.contains(volume);
    }

    void openVolume(String volume) {
        openedVolumes.add(volume);
    }

    boolean isLockedWormhole(SkillType type) {
        return type.getTier().isWormhole() && lockedTypes.test(type);
    }

    void log(String nodeId, String outcome) {
        steps.add(new NpcBuildStep(nodeId, outcome));
    }

    List<NpcBuildStep> steps() {
        return steps;
    }

    void forgetStepsFrom(int stepCount) {
        steps.subList(stepCount, steps.size()).clear();
    }

    void reject(String nodeId) {
        rejectedNodeIds.add(nodeId);
    }

    boolean isRejected(String nodeId) {
        return rejectedNodeIds.contains(nodeId);
    }
}
