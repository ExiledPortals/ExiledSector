package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.ModuleTrees;

import java.util.List;

record ModularShip(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, List<String> moduleSlots) {

    static ModularShip of(FleetMemberAPI shownMember, ShipVariantAPI shownVariant, ModularShip carried) {
        if (shownMember == null || !ModuleTrees.active()) {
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
        }
        if (!ModuleTrees.hasModuleTrees(parentMember, parentVariant)) {
            return null;
        }
        return new ModularShip(parentMember, parentVariant, List.copyOf(ModuleTrees.moduleSlots(parentMember, parentVariant)));
    }

    boolean hasTree(String slotId) {
        return slotId == null || moduleSlots.contains(slotId);
    }

    boolean isParent(FleetMemberAPI member) {
        return member == parentMember;
    }
}
