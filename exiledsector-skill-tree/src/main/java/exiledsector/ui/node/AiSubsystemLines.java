package exiledsector.ui.node;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.AiSubsystemAccess;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;

import java.util.List;

enum AiSubsystemLines {
    NONE(List.of(), List.of()),
    INTEGRATION_NODE_CREWED(List.of(Keys.ALLOWS), List.of(Keys.VIEW_HINT)),
    INTEGRATION_NODE_INTEGRATED(List.of(Keys.ALLOWS), List.of(Keys.VIEW_HINT)),
    INTEGRATION_NODE_AUTOMATED(List.of(Keys.ALLOWS, "node.aiSubsystem.automated"), List.of(Keys.VIEW_HINT)),
    INTEGRATION_NODE_QUALIFIED_HULL(List.of(Keys.ALLOWS, "node.aiSubsystem.qualifiedHull"), List.of(Keys.VIEW_HINT)),
    INTEGRATION_NODE_MISSING_BLUEPRINT(List.of(Keys.ALLOWS), List.of(Keys.MISSING_BLUEPRINT, Keys.VIEW_HINT)),
    INTEGRATION_NODE_INCOMPATIBLE_HULL(List.of(Keys.ALLOWS), List.of(Keys.INCOMPATIBLE_HULL, Keys.VIEW_HINT)),
    SUBSYSTEM_INACTIVE(List.of(), List.of("node.aiSubsystem.subsystemInactive")),
    SUBSYSTEM_MISSING_BLUEPRINT(List.of(), List.of(Keys.MISSING_BLUEPRINT)),
    SUBSYSTEM_INCOMPATIBLE_HULL(List.of(), List.of(Keys.INCOMPATIBLE_HULL)),
    SUBSYSTEM_SELECTABLE(List.of(), List.of("node.aiSubsystem.selectHint"));

    private static final class Keys {
        private static final String ALLOWS = "node.aiSubsystem.allows";
        private static final String VIEW_HINT = "node.aiSubsystem.viewHint";
        private static final String MISSING_BLUEPRINT = "node.aiSubsystem.missingBlueprint";
        private static final String INCOMPATIBLE_HULL = "node.aiSubsystem.incompatibleHull";
    }

    private final List<String> leadingKeys;
    private final List<String> trailingKeys;

    AiSubsystemLines(List<String> leadingKeys, List<String> trailingKeys) {
        this.leadingKeys = leadingKeys;
        this.trailingKeys = trailingKeys;
    }

    static AiSubsystemLines of(SkillNode node, ShipSkillData data, AiSubsystemAccess access) {
        if (AiSubsystemNodes.isIntegrationNode(node)) {
            return integrationNodeLines(node, data, access);
        }
        if (!AiSubsystemNodes.isSubsystem(node) || data.isAllocated(node.getId())) {
            return NONE;
        }
        if (AiSubsystemNodes.isActive(data, access.isFree())) {
            return SUBSYSTEM_SELECTABLE;
        }
        return switch (access) {
            case MISSING_BLUEPRINT -> SUBSYSTEM_MISSING_BLUEPRINT;
            case INCOMPATIBLE_HULL -> SUBSYSTEM_INCOMPATIBLE_HULL;
            default -> SUBSYSTEM_INACTIVE;
        };
    }

    private static AiSubsystemLines integrationNodeLines(SkillNode integrationNode, ShipSkillData data, AiSubsystemAccess access) {
        if (access == AiSubsystemAccess.QUALIFIED_HULL) {
            return INTEGRATION_NODE_QUALIFIED_HULL;
        }
        if (access == AiSubsystemAccess.AUTOMATED) {
            return INTEGRATION_NODE_AUTOMATED;
        }
        if (data.isIntegrated(integrationNode.getId())) {
            return INTEGRATION_NODE_INTEGRATED;
        }
        return switch (access) {
            case MISSING_BLUEPRINT -> INTEGRATION_NODE_MISSING_BLUEPRINT;
            case INCOMPATIBLE_HULL -> INTEGRATION_NODE_INCOMPATIBLE_HULL;
            default -> INTEGRATION_NODE_CREWED;
        };
    }

    boolean offersIntegration() {
        return this != INTEGRATION_NODE_AUTOMATED && this != INTEGRATION_NODE_QUALIFIED_HULL && this != INTEGRATION_NODE_MISSING_BLUEPRINT
                && this != INTEGRATION_NODE_INCOMPATIBLE_HULL;
    }

    List<StyledText> leadingLines() {
        return leadingKeys.stream().map(Translation::styled).toList();
    }

    List<DescriptionLine> trailingLines() {
        return trailingKeys.stream().map(key -> new DescriptionLine(Translation.styled(key), false)).toList();
    }
}
