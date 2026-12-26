package exiledsector.skills.npc.record;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.items.drop.NpcItems;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.NodeEntry;
import exiledsector.skills.shiptree.NodeReplacements;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.NpcTreeRoots;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcTreeTag {

    public static final String PREFIX = "exiledSector_npcTree|";
    private static final String FIELD_SEPARATOR = "|";
    private static final String NODE_SEPARATOR = ",";
    private static final String OPTION_SEPARATOR = "=";
    private static final int CHARGED_NODE_COST = 1;
    static final String GENERATED = "generated";
    static final String SOCKETS_MARKER = "sockets:";
    static final String GRANTED_MARKER = "granted:";
    static final String INTEGRATED_MARKER = "integrated:";
    static final String AI_SUBSYSTEM_MARKER = "subsystem:";
    static final String OLD_AI_SUBSYSTEM_MARKER = "station:";
    static final String ROLE_MARKER = "role:";
    private static final int MIN_FIELDS = 3;
    private static final int MAX_FIELDS = 8;
    private static final String[] NO_FIELDS = new String[0];

    private NpcTreeTag() {
    }

    public static String encode(ShipSkillData shipData, String roleId) {
        List<String> nodeEntries = new ArrayList<>();
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            if (shipData.isFleetGranted(nodeId) || AiSubsystemNodes.isAiSubsystemNodeId(nodeId)) {
                continue;
            }
            nodeEntries.add(new NodeEntry(nodeId, shipData.getChoiceSelection(nodeId)).format());
        }
        String tag = PREFIX + GENERATED + FIELD_SEPARATOR + shipData.getLevel() + FIELD_SEPARATOR + String.join(NODE_SEPARATOR, nodeEntries);
        List<String> socketEntries = new ArrayList<>();
        shipData.getSocketedItems().forEach((nodeId, itemId) -> {
            if (NpcItems.isNpcId(itemId)) {
                socketEntries.add(nodeId + OPTION_SEPARATOR + itemId);
            }
        });
        if (!socketEntries.isEmpty()) {
            tag += FIELD_SEPARATOR + SOCKETS_MARKER + String.join(NODE_SEPARATOR, socketEntries);
        }
        Set<String> grantedNodeIds = shipData.getFleetGrantNodeIds();
        if (!grantedNodeIds.isEmpty()) {
            tag += FIELD_SEPARATOR + GRANTED_MARKER + String.join(NODE_SEPARATOR, grantedNodeIds);
        }
        SkillNode aiSubsystem = AiSubsystemNodes.selectedSubsystem(shipData);
        if (aiSubsystem != null) {
            tag += FIELD_SEPARATOR + AI_SUBSYSTEM_MARKER + aiSubsystem.getId();
        }
        List<String> integratedNodeIds = new ArrayList<>(shipData.getIntegratedNodeIds());
        integratedNodeIds.removeIf(AiSubsystemNodes::isAiSubsystemNodeId);
        if (!integratedNodeIds.isEmpty()) {
            tag += FIELD_SEPARATOR + INTEGRATED_MARKER + String.join(NODE_SEPARATOR, integratedNodeIds);
        }
        return isRoleId(roleId) ? tag + FIELD_SEPARATOR + ROLE_MARKER + roleId : tag;
    }

    private static boolean isRoleId(String roleId) {
        return roleId != null && !roleId.isEmpty() && !roleId.contains(FIELD_SEPARATOR) && !roleId.contains(NODE_SEPARATOR);
    }

    public static String roleId(String tag) {
        String[] tagFields = fields(tag);
        for (int fieldIndex = MIN_FIELDS; fieldIndex < tagFields.length; fieldIndex++) {
            if (tagFields[fieldIndex].startsWith(ROLE_MARKER)) {
                String roleId = tagFields[fieldIndex].substring(ROLE_MARKER.length());
                return roleId.isEmpty() ? null : roleId;
            }
        }
        return null;
    }

    public static String find(ShipVariantAPI variant) {
        if (variant == null || variant.getTags() == null) {
            return null;
        }
        for (String tag : variant.getTags()) {
            if (prefixLength(tag) > 0) {
                return tag;
            }
        }
        return null;
    }

    public static void removeAll(ShipVariantAPI variant) {
        for (String tag = find(variant); tag != null; tag = find(variant)) {
            variant.removeTag(tag);
        }
    }

    public static int allocatedNodeCount(String tag) {
        String[] tagFields = fields(tag);
        if (tagFields.length == 0 || tagFields[2].isEmpty()) {
            return 0;
        }
        return tagFields[2].split(NODE_SEPARATOR, -1).length - 1;
    }

    public static ShipSkillData decode(String tag) {
        String[] tagFields = fields(tag);
        if (tagFields.length == 0) {
            return null;
        }
        int shipLevel;
        try {
            shipLevel = Integer.parseInt(tagFields[1]);
        } catch (NumberFormatException e) {
            return null;
        }
        String[] nodeEntries = tagFields[2].isEmpty() ? new String[0] : tagFields[2].split(NODE_SEPARATOR, -1);
        NodeEntry rootEntry = nodeEntries.length == 0 ? null : NodeEntry.parse(nodeEntries[0]);
        SkillNode rootNode = rootEntry == null ? null : SkillTree.get(rootEntry.nodeId());
        ShipSkillData shipData = NpcTreeRoots.rootedTree(rootNode, shipLevel);
        if (shipData == null) {
            return NpcTreeRoots.emptyTree();
        }
        Map<String, String> anchorsBySocketId = new LinkedHashMap<>();
        List<String> integratedNodeIds = new ArrayList<>();
        String aiSubsystemId = null;
        for (int fieldIndex = MIN_FIELDS; fieldIndex < tagFields.length; fieldIndex++) {
            if (tagFields[fieldIndex].startsWith(INTEGRATED_MARKER)) {
                for (String integratedEntry : tagFields[fieldIndex].substring(INTEGRATED_MARKER.length()).split(NODE_SEPARATOR)) {
                    integratedNodeIds.add(NodeReplacements.current(integratedEntry));
                }
            } else if (tagFields[fieldIndex].startsWith(GRANTED_MARKER)) {
                restoreGrants(shipData, tagFields[fieldIndex].substring(GRANTED_MARKER.length()));
            } else if (tagFields[fieldIndex].startsWith(AI_SUBSYSTEM_MARKER)) {
                aiSubsystemId = NodeReplacements.current(tagFields[fieldIndex].substring(AI_SUBSYSTEM_MARKER.length()));
            } else if (tagFields[fieldIndex].startsWith(OLD_AI_SUBSYSTEM_MARKER)) {
                aiSubsystemId = NodeReplacements.current(tagFields[fieldIndex].substring(OLD_AI_SUBSYSTEM_MARKER.length()));
            } else if (tagFields[fieldIndex].startsWith(SOCKETS_MARKER)) {
                readAnchors(anchorsBySocketId, tagFields[fieldIndex].substring(SOCKETS_MARKER.length()));
            }
        }
        Map<String, String> anchorsByStableLocationId = anchorsInStableLocations(anchorsBySocketId, nodeEntries);
        for (int i = 1; i < nodeEntries.length; i++) {
            NodeEntry entry = NodeEntry.parse(nodeEntries[i]);
            if (entry != null) {
                restore(shipData, entry, anchorsByStableLocationId);
            }
        }
        ShipTrees.releaseUnreachable(shipData, SkillTree.topology(), rootNode.getId());
        NpcIntegratedNodes.restore(shipData, integratedNodeIds);
        if (aiSubsystemId != null) {
            NpcAiSubsystem.restore(shipData, aiSubsystemId);
        }
        return shipData;
    }

    private static void restoreGrants(ShipSkillData shipData, String grantedEntries) {
        for (String grantedEntry : grantedEntries.split(NODE_SEPARATOR)) {
            String nodeId = NodeReplacements.current(grantedEntry);
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && !shipData.isAllocated(nodeId)) {
                ShipTrees.allocateFleetGrant(shipData, node);
            }
        }
    }

    private static void readAnchors(Map<String, String> anchorsBySocketId, String socketEntries) {
        for (String entry : socketEntries.split(NODE_SEPARATOR)) {
            int separator = entry.indexOf(OPTION_SEPARATOR);
            String itemId = separator <= 0 ? null : entry.substring(separator + 1);
            if (itemId != null && NpcItems.isAnchor(itemId)) {
                anchorsBySocketId.putIfAbsent(NodeReplacements.current(entry.substring(0, separator)), itemId);
            }
        }
    }

    private static Map<String, String> anchorsInStableLocations(Map<String, String> anchorsBySocketId, String[] nodeEntries) {
        List<SkillNode> allocatedStableLocations = new ArrayList<>();
        for (int i = 1; i < nodeEntries.length; i++) {
            NodeEntry entry = NodeEntry.parse(nodeEntries[i]);
            SkillNode node = entry == null ? null : SkillTree.get(entry.nodeId());
            if (node != null && node.getType().getTier() == SkillTier.STABLE_LOCATION) {
                allocatedStableLocations.add(node);
            }
        }
        Map<String, String> anchorsByStableLocationId = new LinkedHashMap<>();
        anchorsBySocketId.forEach((socketId, anchorItemId) -> {
            SkillNode socket = SkillTree.get(socketId);
            if (socket != null && socket.getType().getTier() == SkillTier.STABLE_LOCATION) {
                anchorsByStableLocationId.put(socketId, anchorItemId);
            }
        });
        anchorsBySocketId.forEach((socketId, anchorItemId) -> {
            SkillNode socket = SkillTree.get(socketId);
            if (socket == null || socket.getType().getTier() == SkillTier.STABLE_LOCATION) {
                return;
            }
            SkillNode stableLocation = nearestEmpty(socket, allocatedStableLocations, anchorsByStableLocationId.keySet());
            if (stableLocation != null) {
                anchorsByStableLocationId.put(stableLocation.getId(), anchorItemId);
            }
        });
        return anchorsByStableLocationId;
    }

    private static SkillNode nearestEmpty(SkillNode socket, List<SkillNode> stableLocations, Set<String> filledIds) {
        SkillNode nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (SkillNode stableLocation : stableLocations) {
            double distance = Math.hypot(stableLocation.getOffsetX() - socket.getOffsetX(), stableLocation.getOffsetY() - socket.getOffsetY());
            if (!filledIds.contains(stableLocation.getId()) && distance < nearestDistance) {
                nearest = stableLocation;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static void restore(ShipSkillData shipData, NodeEntry entry, Map<String, String> anchorsBySocketId) {
        String nodeId = entry.nodeId();
        SkillNode node = SkillTree.get(nodeId);
        if (node == null || shipData.isAllocated(nodeId)) {
            return;
        }
        if (node.getType().getTier() == SkillTier.WORMHOLE_EXIT && ShipTreeLinks.anchorSocket(shipData, nodeId) != null) {
            ShipTrees.openAnchorWormholes(shipData, Integer.MAX_VALUE);
            if (shipData.isAllocated(nodeId)) {
                return;
            }
        }
        if (!node.getType().isChoice()) {
            ShipTrees.allocate(shipData, node, CHARGED_NODE_COST);
            socketAnchor(shipData, node, anchorsBySocketId.get(nodeId));
            return;
        }
        SkillType optionType = entry.optionId() == null ? null : NodeEligibility.validOption(node.getType(), entry.optionId());
        if (optionType != null) {
            ShipTrees.selectOption(shipData, node, optionType, CHARGED_NODE_COST);
        }
    }

    private static void socketAnchor(ShipSkillData shipData, SkillNode node, String anchorItemId) {
        if (anchorItemId != null && node.getType().getTier() == SkillTier.STABLE_LOCATION) {
            shipData.socketItem(node.getId(), anchorItemId);
        }
    }

    private static String[] fields(String tag) {
        int prefixLength = prefixLength(tag);
        if (prefixLength == 0) {
            return NO_FIELDS;
        }
        String[] tagFields = tag.substring(prefixLength).split("\\" + FIELD_SEPARATOR, -1);
        return tagFields.length >= MIN_FIELDS && tagFields.length <= MAX_FIELDS && !tagFields[0].isEmpty() ? tagFields : NO_FIELDS;
    }

    private static int prefixLength(String tag) {
        return tag != null && tag.startsWith(PREFIX) ? PREFIX.length() : 0;
    }
}
