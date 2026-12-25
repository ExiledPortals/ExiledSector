package exiledsector.effectsource.module;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.effectsource.HullModConflictResolver;
import exiledsector.effectsource.ModuleLinks;
import exiledsector.effectsource.SkillConflictWarningHullMod;
import exiledsector.effectsource.SkillConflictWarnings;

import java.util.List;
import java.util.Set;

public final class ModuleHullModCopies {

    private ModuleHullModCopies() {
    }

    public static boolean remove(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, ShipSkillData parentData, List<AllocatedNode> allocatedNodes) {
        if (parentMember == null || parentVariant == null || allocatedNodes.isEmpty() || !ModuleLinks.hasModules(parentVariant) || ModuleTrees.active()
                || ModuleShareSetting.shareFor(parentMember.isStation()) < 1f) {
            return false;
        }
        HullSize parentHullSize = parentVariant.getHullSize();
        Set<String> integratedNodeIds = parentData == null ? Set.of() : parentData.getIntegratedNodeIds();
        boolean removed = false;
        for (String slotId : parentVariant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = parentVariant.getModuleVariant(slotId);
            if (sharesTheTree(moduleVariant, parentMember.getId())) {
                removed |= removeFrom(moduleVariant, allocatedNodes, parentHullSize, integratedNodeIds);
            }
        }
        return removed;
    }

    private static boolean sharesTheTree(ShipVariantAPI moduleVariant, String parentMemberId) {
        return moduleVariant != null && moduleVariant.getSource() != VariantSource.STOCK
                && parentMemberId.equals(ModuleLinks.parentId(moduleVariant)) && ShipRecords.taggedTree(moduleVariant) == null;
    }

    private static boolean removeFrom(ShipVariantAPI moduleVariant, List<AllocatedNode> allocatedNodes, HullSize parentHullSize,
                                      Set<String> integratedNodeIds) {
        boolean removed = false;
        for (AllocatedNode node : allocatedNodes) {
            if (!ModuleTreeShare.reachesModules(node, parentHullSize, integratedNodeIds.contains(node.node().getId()))) {
                continue;
            }
            for (String hullModId : node.effectiveType().getOwnHullModIds()) {
                if (HullModConflictResolver.isRemovableConflict(moduleVariant, hullModId)) {
                    moduleVariant.removeMod(hullModId);
                    moduleVariant.addMod(SkillConflictWarningHullMod.ID);
                    SkillConflictWarnings.recordRemoval(moduleVariant, hullModId, node.effectiveType().getId());
                    removed = true;
                }
            }
        }
        return removed;
    }
}
