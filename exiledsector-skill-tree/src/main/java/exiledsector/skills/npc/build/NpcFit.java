package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.AllocationCheck;
import exiledsector.skills.NodeEligibility;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

final class NpcFit {

    private static final String SHIELD_THEME = "shield";
    private static final String SHIELD_REQUIREMENT = "req_shields";

    private final NpcBuildContext context;
    private final String hullId;
    private final NpcHullMods hullMods;
    private final NpcFreedOp freedOp;
    private final int maxNodes;
    private final Set<String> installedHullModIds;
    private final List<String> strippedHullModIds = new ArrayList<>();

    NpcFit(NpcBuildContext context, NpcBuildRequest request, int maxNodes) {
        this.context = context;
        this.hullId = request.hullId();
        this.hullMods = request.hullMods();
        this.freedOp = request.freedOp();
        this.maxNodes = maxNodes;
        this.installedHullModIds = new TreeSet<>(hullMods.installed());
    }

    NpcHullMods hullMods() {
        return hullMods;
    }

    int opCostPerNode() {
        return freedOp.opCostPerNode();
    }

    int opCost(String hullModId) {
        return Math.max(0, freedOp.hullModOpCosts().getOrDefault(hullModId, 0));
    }

    List<String> stripped() {
        return strippedHullModIds;
    }

    void strip(String hullModId) {
        strippedHullModIds.add(hullModId);
    }

    void stripAll(Collection<String> hullModIds) {
        strippedHullModIds.addAll(hullModIds);
    }

    Set<String> currentInstalled() {
        Set<String> remainingInstalled = new TreeSet<>(installedHullModIds);
        remainingInstalled.removeAll(strippedHullModIds);
        return remainingInstalled;
    }

    NpcFitState stateFor(Set<String> fitInstalled) {
        ShipSkillData shipData = context.shipData();
        ShipProfile profile = context.profile();
        List<AllocatedNode> allocatedNodes = AllocatedNode.of(shipData);
        ShieldType shieldType = NodeEligibility.currentShieldType(shipData, profile.hullSize(), profile.shieldType());
        int fighterBays = profile.fighterBays();
        for (String hullModId : hullMods.installed()) {
            if (!fitInstalled.contains(hullModId)) {
                fighterBays -= freedOp.hullModFighterBays().getOrDefault(hullModId, 0);
            }
        }
        ShipProfile fittedProfile = new ShipProfile(profile.hullSize(), shieldType, Math.max(0, fighterBays), profile.weaponKinds(),
                profile.flagship(), profile.baseArmor(), profile.phaseHull(), profile.limitedSystemCharges(), profile.onlyBuiltInWings(),
                profile.station(), profile.automated(), profile.scriptedHull(), profile.concordShift());
        boolean shieldInvested = false;
        for (AllocatedNode node : allocatedNodes) {
            List<String> tags = node.effectiveType().getTags();
            shieldInvested |= tags.contains(SHIELD_THEME) || tags.contains(SHIELD_REQUIREMENT);
        }
        ShipFacts fittedFacts = fittedProfile.facts(fitInstalled::contains, hullId,
                hullModId -> fitInstalled.contains(hullModId) && hullMods.permanent().contains(hullModId));
        NodeEligibility.Context eligibility = new NodeEligibility.Context(allocatedNodes, shieldType, fittedFacts,
                context::isLockedWormhole, fittedProfile).withLogistics(NodeEligibility.LogisticsRule.forShip(shipData));
        AllocationCheck.Budget budget = new AllocationCheck.Budget(Integer.MAX_VALUE, freedOp.opCostPerNode(), maxNodes + 1);
        return new NpcFitState(new AllocationCheck(shipData, context.topology(), context.rootId(), budget, eligibility), shieldInvested);
    }
}
