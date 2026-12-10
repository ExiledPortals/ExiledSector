package exiledsector.skills.npc.build;

import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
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

    NpcBuildContext(NpcBuildRequest request, ShipSkillData shipData, Random random) {
        this.shipData = shipData;
        this.profile = request.profile();
        this.weaponShare = request.weaponShare();
        this.lockedTypes = request.lockedTypes();
        this.random = random;
        this.momentum = NpcMomentum.over(topology);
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
        return ShipTrees.resolveStartingRootId(shipData);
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

    boolean neverTaken(SkillType type) {
        return neverTakenByType.computeIfAbsent(type, candidateType -> NpcNodeTags.neverTakenBy(candidateType, profile, weaponShare));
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
