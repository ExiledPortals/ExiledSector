package exiledsector.ui.node;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.link.TreeLinks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class HeldBackNodes {

    private final FleetMemberAPI parent;
    private ShipSkillData markedTree;
    private int markedTreeRevision;
    private int markedLinksRevision = -1;
    private int markedOpRoomRevision = -1;
    private Map<String, List<String>> shipNamesByNodeId = Map.of();

    HeldBackNodes(FleetMemberAPI parent) {
        this.parent = parent;
    }

    void refresh() {
        ShipSkillData parentTree = parent == null ? null : ShipSkillDataManager.find(parent.getId());
        int treeRevision = parentTree == null ? 0 : parentTree.revision();
        if (parentTree == markedTree && treeRevision == markedTreeRevision && TreeLinks.activeRevision() == markedLinksRevision
                && TreeLinks.opRoomRevision() == markedOpRoomRevision) {
            return;
        }
        markedTree = parentTree;
        markedTreeRevision = treeRevision;
        markedLinksRevision = TreeLinks.activeRevision();
        markedOpRoomRevision = TreeLinks.opRoomRevision();
        Map<String, List<String>> namesByNodeId = new HashMap<>();
        for (FleetMemberAPI child : TreeLinks.activeChildren(parent)) {
            for (String nodeId : TreeLinks.heldBackNodeIds(child.getId())) {
                namesByNodeId.computeIfAbsent(nodeId, id -> new ArrayList<>()).add(child.getShipName());
            }
        }
        shipNamesByNodeId = namesByNodeId;
    }

    boolean isHeldBack(String nodeId) {
        return shipNamesByNodeId.containsKey(nodeId);
    }

    List<String> shipNamesSkipping(String nodeId) {
        return shipNamesByNodeId.getOrDefault(nodeId, List.of());
    }
}
