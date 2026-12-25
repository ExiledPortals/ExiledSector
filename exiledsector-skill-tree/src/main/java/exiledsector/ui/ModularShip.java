package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.effectsource.module.ModuleTrees;
import exiledsector.skills.SkillTreeSetting;

import java.util.List;
import java.util.Map;

record ModularShip(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, List<String> moduleSlots, Map<String, String> dockedShips) {

    static ModularShip of(FleetMemberAPI shownMember, ShipVariantAPI shownVariant, ModularShip carried) {
        if (shownMember == null || !SkillTreeSetting.enabled()) {
            return null;
        }
        FleetMemberAPI parentMember = shownMember;
        ShipVariantAPI parentVariant = shownVariant;
        if (ModuleTrees.isModule(shownMember)) {
            String parentId = ModuleTrees.parentIdOf(shownMember.getId());
            if (carried == null || parentId == null || !parentId.equals(carried.parentMember().getId())) {
                return null;
            }
            parentMember = carried.parentMember();
            parentVariant = carried.parentVariant();
        } else if (carried != null && carried.dockedShips().containsValue(shownMember.getId())) {
            parentMember = carried.parentMember();
            parentVariant = carried.parentVariant();
        } else if (PlayerFleet.member(shownMember.getId()) != shownMember) {
            FleetMemberAPI dockedParent = ModuleTrees.dockedParentOf(shownMember.getId());
            if (dockedParent != null) {
                parentMember = dockedParent;
                parentVariant = dockedParent.getVariant();
            }
        }
        List<String> moduleSlots = ModuleTrees.hasModuleTrees(parentMember, parentVariant)
                ? List.copyOf(ModuleTrees.moduleSlots(parentMember, parentVariant)) : List.of();
        Map<String, String> dockedShips = Map.copyOf(ModuleTrees.dockedShips(parentMember, parentVariant));
        if (moduleSlots.isEmpty() && dockedShips.isEmpty()) {
            return null;
        }
        return new ModularShip(parentMember, parentVariant, moduleSlots, dockedShips);
    }

    boolean hasTree(String slotId) {
        return slotId == null || moduleSlots.contains(slotId) || dockedShips.containsKey(slotId);
    }

    boolean isParent(FleetMemberAPI member) {
        return member == parentMember;
    }

    boolean holdsDockedShip(String slotId) {
        return dockedShips.containsKey(slotId);
    }

    String slotOf(FleetMemberAPI member) {
        if (member == null || isParent(member)) {
            return null;
        }
        if (ModuleTrees.isModule(member)) {
            return ModuleTrees.slotOf(member);
        }
        for (Map.Entry<String, String> docked : dockedShips.entrySet()) {
            if (docked.getValue().equals(member.getId())) {
                return docked.getKey();
            }
        }
        return null;
    }
}
