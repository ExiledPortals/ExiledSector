package exiledsector.skills.shiptree;

import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AiSubsystemNodes {

    public static final String INTEGRATION_TYPE_ID = "ai_subsystem_integration";

    private static SkillTreeTopology indexedTopology;
    private static SkillNode indexedIntegrationNode;
    private static List<SkillNode> indexedSubsystems = List.of();

    private AiSubsystemNodes() {
    }

    public static SkillNode integrationNode() {
        index();
        return indexedIntegrationNode;
    }

    public static List<SkillNode> subsystems() {
        index();
        return indexedSubsystems;
    }

    public static boolean isIntegrationNode(SkillNode node) {
        return node != null && node.getType() != null && INTEGRATION_TYPE_ID.equals(node.getType().getId());
    }

    public static boolean isSubsystem(SkillNode node) {
        return node != null && node.getType() != null && node.getType().getTags().contains(SkillTags.AI_SUBSYSTEM);
    }

    public static boolean isAiSubsystemNode(SkillNode node) {
        return isIntegrationNode(node) || isSubsystem(node);
    }

    public static boolean isAiSubsystemNodeId(String nodeId) {
        return isAiSubsystemNode(SkillTree.get(nodeId));
    }

    public static boolean isActive(ShipSkillData data, boolean freeIntegration) {
        SkillNode integrationNode = integrationNode();
        return data != null && integrationNode != null && data.startingRootId != null && (freeIntegration || data.isIntegrated(integrationNode.getId()));
    }

    public static boolean countsAsIntegration(ShipSkillData data) {
        SkillNode integrationNode = integrationNode();
        return data != null && integrationNode != null && data.isIntegrated(integrationNode.getId());
    }

    public static SkillNode selectedSubsystem(ShipSkillData data) {
        if (data == null) {
            return null;
        }
        for (SkillNode subsystem : subsystems()) {
            if (data.isAllocated(subsystem.getId())) {
                return subsystem;
            }
        }
        return null;
    }

    public static boolean sync(ShipSkillData data, boolean freeIntegration) {
        SkillNode integrationNode = integrationNode();
        if (data == null || integrationNode == null) {
            return false;
        }
        boolean active = isActive(data, freeIntegration);
        boolean changed = false;
        if (active && !data.isAllocated(integrationNode.getId())) {
            ShipTrees.allocateGranted(data, integrationNode);
            changed = true;
        } else if (!active && data.isAllocated(integrationNode.getId())) {
            ShipTrees.deallocate(data, integrationNode);
            changed = true;
        }
        boolean keepOne = active;
        for (SkillNode subsystem : subsystems()) {
            if (!data.isAllocated(subsystem.getId())) {
                continue;
            }
            if (keepOne) {
                keepOne = false;
            } else {
                ShipTrees.deallocate(data, subsystem);
                changed = true;
            }
        }
        return changed;
    }

    public static void select(ShipSkillData data, SkillNode subsystem) {
        release(data);
        ShipTrees.allocateGranted(data, subsystem);
    }

    static boolean holdsOnlyFreeAiSubsystemNodesBeside(ShipSkillData data, String rootId) {
        for (String nodeId : data.allocatedNodeIds) {
            if (!nodeId.equals(rootId) && (!isAiSubsystemNodeId(nodeId) || countsAsIntegration(data))) {
                return false;
            }
        }
        return true;
    }

    static void releaseAll(ShipSkillData data) {
        release(data);
        SkillNode integrationNode = integrationNode();
        if (integrationNode != null && data.isAllocated(integrationNode.getId())) {
            ShipTrees.deallocate(data, integrationNode);
        }
    }

    public static boolean release(ShipSkillData data) {
        boolean released = false;
        for (SkillNode subsystem : subsystems()) {
            if (data.isAllocated(subsystem.getId())) {
                ShipTrees.deallocate(data, subsystem);
                released = true;
            }
        }
        return released;
    }

    private static void index() {
        SkillTreeTopology topology = SkillTree.topology();
        if (topology == indexedTopology) {
            return;
        }
        SkillNode integrationNode = null;
        List<SkillNode> subsystems = new ArrayList<>();
        for (SkillNode node : SkillTree.getAllNodes().values()) {
            if (isIntegrationNode(node)) {
                integrationNode = node;
            } else if (isSubsystem(node)) {
                subsystems.add(node);
            }
        }
        if (integrationNode != null) {
            SkillNode centre = integrationNode;
            subsystems.sort(Comparator.comparingDouble(node -> ringAngle(centre, node)));
        }
        indexedIntegrationNode = integrationNode;
        indexedSubsystems = List.copyOf(subsystems);
        indexedTopology = topology;
    }

    private static double ringAngle(SkillNode integrationNode, SkillNode node) {
        double angle = Math.atan2(node.getY() - integrationNode.getY(), node.getX() - integrationNode.getX()) + Math.PI / 2;
        return angle < 0 ? angle + 2 * Math.PI : angle;
    }
}
