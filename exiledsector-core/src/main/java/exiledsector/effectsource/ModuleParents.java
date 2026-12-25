package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.combat.LiveCombat;
import exiledsector.PlayerFleet;
import exiledsector.persistence.CombatData;
import exiledsector.persistence.ShipRecords;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ModuleParents {

    static final String COMBAT_REGISTRY_KEY = "exiledSector_moduleParents";

    private ModuleParents() {
    }

    public static ModuleParent find(FleetMemberAPI moduleMember, ShipVariantAPI moduleVariant) {
        String parentMemberId = ModuleLinks.parentId(moduleVariant);
        if (parentMemberId == null || moduleMember == null) {
            return null;
        }
        FleetDataAPI fleetData = moduleMember.getFleetData();
        if (fleetData != null) {
            List<FleetMemberAPI> fleetMembers = fleetData.getMembersListCopy();
            return fleetMembers.contains(moduleMember) ? null : parentFrom(fleetMembers, parentMemberId);
        }
        CombatEngineAPI engine = LiveCombat.engineOrNull();
        return engine == null
                ? parentFrom(PlayerFleet.members(), parentMemberId)
                : combatRegistry(engine).computeIfAbsent(parentMemberId, unregisteredId -> parentFrom(PlayerFleet.members(), unregisteredId));
    }

    public static FleetMemberAPI parentOfOwnTree(ShipVariantAPI moduleVariant) {
        FleetMemberAPI playerParent = playerParentOfOwnTree(moduleVariant);
        if (playerParent == null) {
            return null;
        }
        CombatEngineAPI engine = LiveCombat.engineOrNull();
        ModuleParent combatParent = engine == null ? null : combatRegistry(engine).get(playerParent.getId());
        return combatParent != null ? combatParent.context().member() : playerParent;
    }

    public static FleetMemberAPI playerParentOfOwnTree(ShipVariantAPI moduleVariant) {
        String taggedShipId = ShipRecords.taggedShipId(moduleVariant);
        if (taggedShipId == null) {
            return null;
        }
        if (ShipRecords.isModuleRecordId(taggedShipId)) {
            return PlayerFleet.member(ShipRecords.moduleParentId(taggedShipId));
        }
        if (PlayerFleet.member(taggedShipId) != null) {
            return null;
        }
        for (FleetMemberAPI member : PlayerFleet.members()) {
            if (holdsModuleTaggedWith(member.getVariant(), taggedShipId)) {
                return member;
            }
        }
        return null;
    }

    private static boolean holdsModuleTaggedWith(ShipVariantAPI parentVariant, String taggedShipId) {
        if (!ModuleLinks.hasModules(parentVariant)) {
            return false;
        }
        for (String slotId : parentVariant.getModuleSlots()) {
            if (taggedShipId.equals(ShipRecords.taggedShipId(parentVariant.getModuleVariant(slotId)))) {
                return true;
            }
        }
        return false;
    }

    static void register(ShipEffectContext parentContext, ResolvedTree parentTree) {
        CombatEngineAPI engine = LiveCombat.engineOrNull();
        ShipVariantAPI parentVariant = parentContext.variant();
        if (engine != null && parentContext.member() != null && ModuleLinks.hasModules(parentVariant)) {
            combatRegistry(engine).put(parentContext.member().getId(), new ModuleParent(parentContext, parentTree));
        }
    }

    private static ModuleParent parentFrom(List<FleetMemberAPI> fleetMembers, String parentMemberId) {
        for (FleetMemberAPI member : fleetMembers) {
            if (parentMemberId.equals(member.getId())) {
                ShipVariantAPI variant = member.getVariant();
                ShipEffectContext context = new ShipEffectContext(ShipRecords.resolve(member, variant), member, variant, variant.getHullSize());
                ResolvedTree resolvedTree = SkillTreeHullMod.resolve(context);
                return resolvedTree == null ? null : new ModuleParent(context, resolvedTree);
            }
        }
        return null;
    }

    private static Map<String, ModuleParent> combatRegistry(CombatEngineAPI engine) {
        return CombatData.getOrCreate(engine, COMBAT_REGISTRY_KEY, Map.class, HashMap::new);
    }
}
