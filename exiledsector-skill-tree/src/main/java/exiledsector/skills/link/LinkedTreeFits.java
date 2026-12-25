package exiledsector.skills.link;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.OpReserveParity;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.progression.ShipOpBudget;
import exiledsector.skills.progression.SkillNodeOpCost;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class LinkedTreeFits {

    private record OpRoom(int availableOp, int opCostPerNode) {
    }

    private record Fit(ShipSkillData parentTree, int parentRevision, int parentLevel, OpRoom room, List<String> heldBackNodeIds,
                       ShipSkillData fittedTree) {

        boolean currentFor(ShipSkillData currentParentTree, OpRoom currentRoom) {
            return parentTree == currentParentTree && parentRevision == currentParentTree.revision()
                    && parentLevel == currentParentTree.getLevel() && Objects.equals(room, currentRoom);
        }
    }

    private static final Map<String, OpRoom> ROOM_BY_SHIP_ID = new HashMap<>();
    private static final Map<String, Fit> FIT_BY_SHIP_ID = new HashMap<>();
    private static int roomRevision;

    private LinkedTreeFits() {
    }

    static ShipSkillData fittedTree(String shipId, ShipSkillData parentTree) {
        return parentTree == null ? null : fit(shipId, parentTree).fittedTree();
    }

    static List<String> heldBackNodeIds(String shipId, ShipSkillData parentTree) {
        return parentTree == null ? List.of() : fit(shipId, parentTree).heldBackNodeIds();
    }

    static boolean measure(FleetMemberAPI member, ShipVariantAPI variant, ShipSkillData parentTree) {
        String shipId = member.getId();
        List<String> heldBackBefore = heldBackNodeIds(shipId, parentTree);
        OpRoom room = new OpRoom(OpReserveParity.availableOp(ShipOpBudget.of(member, variant), OpReserveParity.reservedOp(variant)),
                SkillNodeOpCost.perNode(member.getHullSpec()));
        if (!room.equals(ROOM_BY_SHIP_ID.put(shipId, room))) {
            roomRevision++;
        }
        return !heldBackBefore.equals(heldBackNodeIds(shipId, parentTree));
    }

    static int roomRevision() {
        return roomRevision;
    }

    static void forget(String shipId) {
        if (ROOM_BY_SHIP_ID.remove(shipId) != null) {
            roomRevision++;
        }
        FIT_BY_SHIP_ID.remove(shipId);
    }

    static void clear() {
        ROOM_BY_SHIP_ID.clear();
        FIT_BY_SHIP_ID.clear();
    }

    private static Fit fit(String shipId, ShipSkillData parentTree) {
        OpRoom room = ROOM_BY_SHIP_ID.get(shipId);
        Fit fit = FIT_BY_SHIP_ID.get(shipId);
        if (fit == null || !fit.currentFor(parentTree, room)) {
            List<String> heldBackNodeIds = room == null ? List.of()
                    : ShipTrees.newestNodesOverOp(parentTree, room.opCostPerNode(), room.availableOp());
            fit = new Fit(parentTree, parentTree.revision(), parentTree.getLevel(), room, heldBackNodeIds,
                    ShipTrees.withoutNodes(parentTree, heldBackNodeIds));
            FIT_BY_SHIP_ID.put(shipId, fit);
        }
        return fit;
    }
}
