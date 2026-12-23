package exiledsector.skills.link;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.FleetMembers;
import exiledsector.PlayerFleet;
import exiledsector.persistence.SaveData;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class TreeLinks {

    static final String SAVE_KEY = "exiledSector_treeLinks";

    private static Map<String, String> activeParentIdByChildId;
    private static Map<String, String> syncedParentIdByChildId = Map.of();
    private static int revision;
    private static int activeRevision;
    private static Map<String, String> lastBuiltActive = Map.of();

    private TreeLinks() {
    }

    public static String parentOf(String childId) {
        return childId == null ? null : saved().get(childId);
    }

    public static boolean isParent(String shipId) {
        return shipId != null && saved().containsValue(shipId);
    }

    public static List<String> childrenOf(String parentId) {
        List<String> childIds = new ArrayList<>();
        saved().forEach((childId, linkedParentId) -> {
            if (linkedParentId.equals(parentId)) {
                childIds.add(childId);
            }
        });
        return childIds;
    }

    public static String activeParentId(String shipId) {
        return shipId == null ? null : active().get(shipId);
    }

    public static FleetMemberAPI activeParent(FleetMemberAPI member) {
        String parentId = member == null ? null : activeParentId(member.getId());
        return parentId == null ? null : PlayerFleet.member(parentId);
    }

    public static List<FleetMemberAPI> activeChildren(FleetMemberAPI parent) {
        Map<String, String> active = active();
        if (parent == null || active.isEmpty() || !active.containsValue(parent.getId())) {
            return List.of();
        }
        List<FleetMemberAPI> children = new ArrayList<>();
        for (FleetMemberAPI member : PlayerFleet.members()) {
            if (parent.getId().equals(active.get(member.getId()))) {
                children.add(member);
            }
        }
        return children;
    }

    public static ShipSkillData linkedRecord(FleetMemberAPI member, ShipVariantAPI variant) {
        String shipId = member != null ? member.getId() : ShipRecords.taggedShipId(variant);
        return shipId == null ? null : linkedTree(shipId);
    }

    public static ShipSkillData runningTree(String shipId) {
        ShipSkillData linkedTree = linkedTree(shipId);
        return linkedTree != null ? linkedTree : ShipSkillDataManager.find(shipId);
    }

    public static boolean runsLinkedTree(String shipId) {
        return linkedRecordId(shipId) != null;
    }

    public static boolean measureOpRoom(FleetMemberAPI member, ShipVariantAPI variant) {
        String linkedRecordId = member == null || variant == null ? null : linkedRecordId(member.getId());
        return linkedRecordId != null && LinkedTreeFits.measure(member, variant, ShipSkillDataManager.find(linkedRecordId));
    }

    public static List<String> heldBackNodeIds(String shipId) {
        String linkedRecordId = linkedRecordId(shipId);
        return linkedRecordId == null ? List.of() : LinkedTreeFits.heldBackNodeIds(shipId, ShipSkillDataManager.find(linkedRecordId));
    }

    private static ShipSkillData linkedTree(String shipId) {
        String linkedRecordId = linkedRecordId(shipId);
        return linkedRecordId == null ? null : LinkedTreeFits.fittedTree(shipId, ShipSkillDataManager.find(linkedRecordId));
    }

    private static String linkedRecordId(String shipId) {
        Map<String, String> active = active();
        if (shipId == null || active.isEmpty()) {
            return null;
        }
        String parentId = active.get(shipId);
        if (parentId != null) {
            return parentId;
        }
        String moduleOwnerId = ShipRecords.moduleParentId(shipId);
        String ownerParentId = moduleOwnerId == null ? null : active.get(moduleOwnerId);
        return ownerParentId == null ? null : ShipRecords.moduleRecordId(ownerParentId, ShipRecords.moduleSlotId(shipId));
    }

    public static int revision() {
        return revision;
    }

    public static int activeRevision() {
        active();
        return activeRevision;
    }

    public static int opRoomRevision() {
        return LinkedTreeFits.roomRevision();
    }

    static void link(String parentId, String childId) {
        Map<String, String> links = SaveData.getOrCreate(SAVE_KEY, LinkedHashMap::new);
        links.put(childId, parentId);
        changed();
    }

    static boolean unlink(String childId) {
        Map<String, String> links = saved();
        if (childId == null || !links.containsKey(childId)) {
            return false;
        }
        links.remove(childId);
        LinkedTreeFits.forget(childId);
        changed();
        return true;
    }

    public static void forgetShip(String shipId) {
        LinkedTreeFits.forget(shipId);
        Map<String, String> links = saved();
        boolean removed = links.remove(shipId) != null;
        removed |= links.values().removeIf(shipId::equals);
        if (removed) {
            changed();
        }
    }

    public static void moveShip(String fromShipId, String toShipId) {
        Map<String, String> links = saved();
        if (fromShipId == null || toShipId == null || fromShipId.equals(toShipId) || links.isEmpty()) {
            return;
        }
        Map<String, String> movedLinks = new LinkedHashMap<>();
        links.forEach((childId, parentId) -> movedLinks.put(childId.equals(fromShipId) ? toShipId : childId,
                parentId.equals(fromShipId) ? toShipId : parentId));
        movedLinks.entrySet().removeIf(link -> link.getKey().equals(link.getValue()));
        if (!movedLinks.equals(links)) {
            links.clear();
            links.putAll(movedLinks);
            changed();
        }
    }

    public static void keepOnly(Set<String> keptShipIds) {
        Map<String, String> links = saved();
        if (links.entrySet().removeIf(link -> !keptShipIds.contains(link.getKey()) || !keptShipIds.contains(link.getValue()))) {
            changed();
        }
    }

    public static void playerFleetSynced() {
        activeParentIdByChildId = null;
    }

    public static void gameLoaded() {
        activeParentIdByChildId = null;
        syncedParentIdByChildId = Map.of();
        LinkedTreeFits.clear();
    }

    public static Set<String> takeChildrenChangedSinceLastSync() {
        Map<String, String> active = active();
        if (active.equals(syncedParentIdByChildId)) {
            return Set.of();
        }
        Set<String> changedChildIds = new HashSet<>(active.keySet());
        changedChildIds.addAll(syncedParentIdByChildId.keySet());
        changedChildIds.removeIf(childId -> Objects.equals(active.get(childId), syncedParentIdByChildId.get(childId)));
        syncedParentIdByChildId = Map.copyOf(active);
        return changedChildIds;
    }

    private static void changed() {
        revision++;
        activeParentIdByChildId = null;
    }

    private static Map<String, String> saved() {
        if (Global.getSector() == null) {
            return new HashMap<>();
        }
        Map<String, String> links = SaveData.findOrNull(SAVE_KEY, Map.class);
        return links == null ? new HashMap<>() : links;
    }

    private static Map<String, String> active() {
        if (activeParentIdByChildId != null) {
            return activeParentIdByChildId;
        }
        Map<String, String> links = saved();
        if (links.isEmpty()) {
            if (Global.getSector() != null) {
                cacheActive(Map.of());
            }
            return Map.of();
        }
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet == null || playerFleet.getFleetData() == null) {
            return Map.of();
        }
        Map<String, FleetMemberAPI> membersById = new HashMap<>();
        for (FleetMemberAPI member : FleetMembers.of(playerFleet)) {
            membersById.put(member.getId(), member);
        }
        Map<String, String> active = new HashMap<>();
        links.forEach((childId, parentId) -> {
            FleetMemberAPI child = membersById.get(childId);
            FleetMemberAPI parent = membersById.get(parentId);
            if (TreeLinkRules.linkable(child) && TreeLinkRules.linkable(parent) && HullTypes.of(child).equals(HullTypes.of(parent))) {
                active.put(childId, parentId);
            }
        });
        cacheActive(Map.copyOf(active));
        return activeParentIdByChildId;
    }

    private static void cacheActive(Map<String, String> active) {
        activeParentIdByChildId = active;
        if (!active.equals(lastBuiltActive)) {
            lastBuiltActive = active;
            activeRevision++;
        }
    }
}
