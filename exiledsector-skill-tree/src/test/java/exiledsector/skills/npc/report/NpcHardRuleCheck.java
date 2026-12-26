package exiledsector.skills.npc.report;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcLayerBalance;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

record NpcHardRuleCheck(Set<String> unmet, boolean splitLayer, boolean mixJob, float mountFocusShare, NpcMixFacts mix) {

    static final String TREE_FOCUS = "tree focus";
    static final String SHIELD_LAYER = "shield layer";
    static final String HARDENED_SHIELDS = "hardened shields";
    static final Set<String> TREE_FLOORS = Set.of(TREE_FOCUS, SHIELD_LAYER, HARDENED_SHIELDS);
    static final NpcHardRuleCheck NONE = new NpcHardRuleCheck(Set.of(), false, false, 1f, null);
    private static final String HARDENED_SHIELDS_TYPE_ID = "hardened_shields";

    static NpcHardRuleCheck of(FleetMemberAPI member, MemoryAPI fleetMemory, ShipSkillData treeData) {
        ShipVariantAPI variant = member.getVariant();
        NpcBuildIdentity focus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(variant), NpcHullFrame.of(member, ShipProfile.of(member)));
        String jobId = NpcShipJobs.stored(fleetMemory, member);
        NpcArmamentRules rules = NpcFluxBalance.armamentRulesOf(member, NpcShipSlot.focusFamiliesOf(member, variant), jobId);
        Set<String> unmet = new TreeSet<>();
        rules.broken(NpcArmamentRules.fittedWeapons(variant)).forEach(rule -> unmet.add(rule.name().toLowerCase().replace('_', ' ')));
        boolean splitLayer = NpcLayerBalance.balanced(variant.getHullSpec());
        if (treeData != null) {
            unmet.addAll(treeFloorsUnmet(AllocatedNode.of(treeData).stream().map(AllocatedNode::effectiveType).toList(), focus,
                    shielded(variant), splitLayer));
        }
        return new NpcHardRuleCheck(unmet, splitLayer, rules.needsDamageMix(), rules.focusShare(NpcArmamentRules.fittedWeapons(variant)),
                NpcMixFacts.of(member, jobId, rules));
    }

    private static boolean shielded(ShipVariantAPI variant) {
        ShieldType shieldType = variant.getHullSpec().getShieldType();
        return shieldType == ShieldType.FRONT || shieldType == ShieldType.OMNI;
    }

    private static Set<String> treeFloorsUnmet(List<SkillType> allocatedTypes, NpcBuildIdentity focus, boolean shielded, boolean splitLayer) {
        Set<String> unmet = new TreeSet<>();
        int allocated = (int) allocatedTypes.stream().filter(type -> type != null).count();
        if (allocated == 0) {
            return unmet;
        }
        for (Map.Entry<NpcWeaponFamily, Float> familyShare : focus.focusShares().entrySet()) {
            long familyNodes = allocatedTypes.stream().filter(type -> type != null && focus.focusFamiliesServedBy(type).contains(familyShare.getKey())).count();
            if (familyNodes < Math.floor(familyShare.getValue() * allocated)) {
                unmet.add(TREE_FOCUS);
            }
        }
        if (!shielded) {
            return unmet;
        }
        long shieldNodes = allocatedTypes.stream().filter(type -> type != null && focus.serves(type, NpcDefenceLayer.SHIELD)).count();
        long armourNodes = allocatedTypes.stream().filter(type -> type != null && focus.serves(type, NpcDefenceLayer.ARMOUR)).count();
        if (!splitLayer && shieldNodes < armourNodes) {
            return unmet;
        }
        float shieldWeight = splitLayer ? NpcLayerBalance.SPLIT_LAYER_SHARE : 1f;
        if (shieldNodes < Math.floor(NpcBuildIdentity.LAYER_SHARE * shieldWeight * allocated)) {
            unmet.add(SHIELD_LAYER);
        }
        if (allocatedTypes.stream().noneMatch(type -> type != null && HARDENED_SHIELDS_TYPE_ID.equals(type.getId()))) {
            unmet.add(HARDENED_SHIELDS);
        }
        return unmet;
    }
}
