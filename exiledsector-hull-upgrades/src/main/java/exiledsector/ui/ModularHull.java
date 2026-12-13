package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import exiledsector.PlayerFleet;
import exiledsector.items.hull.ModuleHullItems;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.skilleffect.Flagships;
import exiledsector.ui.refit.RefitModuleTabs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ModularHull {

    record PartShip(FleetMemberAPI member, ShipVariantAPI variant) {
    }

    private final FleetMemberAPI parentMember;
    private final ShipVariantAPI parentVariant;
    private final List<String> moduleSlots;
    private final Map<String, PartShip> moduleShipsBySlot = new HashMap<>();

    private ModularHull(FleetMemberAPI parentMember, ShipVariantAPI parentVariant, List<String> moduleSlots) {
        this.parentMember = parentMember;
        this.parentVariant = parentVariant;
        this.moduleSlots = moduleSlots;
    }

    static ModularHull of(FleetMemberAPI shownMember, ShipVariantAPI shownVariant, ModularHull carried) {
        if (shownMember == null) {
            return null;
        }
        if (carried != null && (carried.parentMember == shownMember || carried.slotOf(shownMember) != null)) {
            return carried;
        }
        String shownId = shownMember.getId();
        boolean shownIsParent = !ShipRecords.isModuleRecordId(shownId) && PlayerFleet.member(shownId) == shownMember;
        FleetMemberAPI parent = shownIsParent ? shownMember : parentOf(shownId);
        ShipVariantAPI parentVariant = shownIsParent ? shownVariant : parent == null ? null : parent.getVariant();
        List<String> moduleSlots = moduleSlotsWithOwnItems(parentVariant);
        if (parent == null || moduleSlots.isEmpty()) {
            return null;
        }
        ModularHull modularHull = new ModularHull(parent, parentVariant, moduleSlots);
        if (shownIsParent) {
            return modularHull;
        }
        String shownSlot = modularHull.slotHolding(shownId);
        if (shownSlot == null) {
            return null;
        }
        modularHull.moduleShipsBySlot.put(shownSlot, new PartShip(shownMember, shownVariant));
        return modularHull;
    }

    FleetMemberAPI parentMember() {
        return parentMember;
    }

    ShipVariantAPI parentVariant() {
        return parentVariant;
    }

    List<String> moduleSlots() {
        return moduleSlots;
    }

    String slotOf(FleetMemberAPI member) {
        for (Map.Entry<String, PartShip> moduleShip : moduleShipsBySlot.entrySet()) {
            if (moduleShip.getValue().member() == member) {
                return moduleShip.getKey();
            }
        }
        return null;
    }

    PartShip ship(String slotId) {
        if (slotId == null) {
            return new PartShip(parentMember, parentVariant);
        }
        if (!moduleSlots.contains(slotId)) {
            return null;
        }
        return moduleShipsBySlot.computeIfAbsent(slotId, this::moduleShip);
    }

    private PartShip moduleShip(String slotId) {
        ShipVariantAPI moduleVariant = parentVariant.getModuleVariant(slotId);
        String recordId = recordIdOf(moduleVariant);
        if (recordId == null) {
            return null;
        }
        FleetMemberAPI moduleMember = Global.getFactory().createFleetMember(FleetMemberType.SHIP, moduleVariant);
        moduleMember.setId(recordId);
        moduleMember.setFleetCommanderForStats(Flagships.fleetCommanderOf(parentMember), parentMember.getFleetData());
        return new PartShip(moduleMember, moduleVariant);
    }

    private String slotHolding(String recordId) {
        for (String slotId : moduleSlots) {
            if (recordId.equals(recordIdOf(parentVariant.getModuleVariant(slotId)))) {
                return slotId;
            }
        }
        return null;
    }

    private static FleetMemberAPI parentOf(String shownId) {
        if (ShipRecords.isModuleRecordId(shownId)) {
            return PlayerFleet.member(ShipRecords.moduleParentId(shownId));
        }
        for (FleetMemberAPI member : PlayerFleet.members()) {
            ShipVariantAPI variant = member.getVariant();
            if (hasModules(variant) && variant.getModuleSlots().stream().anyMatch(slotId -> shownId.equals(dockedShipIdIn(variant, slotId)))) {
                return member;
            }
        }
        return null;
    }

    static List<String> moduleSlotsWithOwnItems(ShipVariantAPI parentVariant) {
        List<String> slotIds = new ArrayList<>();
        if (!hasModules(parentVariant)) {
            return slotIds;
        }
        for (String slotId : parentVariant.getModuleSlots()) {
            if (recordIdOf(parentVariant.getModuleVariant(slotId)) != null) {
                slotIds.add(slotId);
            }
        }
        return slotIds;
    }

    private static String recordIdOf(ShipVariantAPI moduleVariant) {
        if (moduleVariant == null) {
            return null;
        }
        String dockedShipId = RefitModuleTabs.dockedShipIdOf(moduleVariant);
        return dockedShipId != null ? dockedShipId : ModuleHullItems.ownRecordId(moduleVariant);
    }

    private static String dockedShipIdIn(ShipVariantAPI parentVariant, String slotId) {
        ShipVariantAPI moduleVariant = parentVariant.getModuleVariant(slotId);
        return moduleVariant == null ? null : RefitModuleTabs.dockedShipIdOf(moduleVariant);
    }

    private static boolean hasModules(ShipVariantAPI variant) {
        return variant != null && variant.getStationModules() != null && !variant.getStationModules().isEmpty();
    }
}
