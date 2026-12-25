package exiledsector.ui.node;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.ResearchStationAccess;
import exiledsector.skills.shiptree.ResearchStationNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;

import java.util.List;

enum ResearchStationLines {
    NONE(List.of(), List.of()),
    STATION_CREWED(List.of(Keys.ALLOWS), List.of(Keys.VIEW_HINT)),
    STATION_INTEGRATED(List.of(Keys.ALLOWS), List.of(Keys.VIEW_HINT)),
    STATION_AUTOMATED(List.of(Keys.ALLOWS, "node.researchStation.automated"), List.of(Keys.VIEW_HINT)),
    STATION_QUALIFIED_HULL(List.of(Keys.ALLOWS, "node.researchStation.qualifiedHull"), List.of(Keys.VIEW_HINT)),
    STATION_MISSING_BLUEPRINT(List.of(Keys.ALLOWS), List.of(Keys.MISSING_BLUEPRINT, Keys.VIEW_HINT)),
    STATION_INCOMPATIBLE_HULL(List.of(Keys.ALLOWS), List.of(Keys.INCOMPATIBLE_HULL, Keys.VIEW_HINT)),
    SUBSYSTEM_INACTIVE(List.of(), List.of("node.researchStation.subsystemInactive")),
    SUBSYSTEM_MISSING_BLUEPRINT(List.of(), List.of(Keys.MISSING_BLUEPRINT)),
    SUBSYSTEM_INCOMPATIBLE_HULL(List.of(), List.of(Keys.INCOMPATIBLE_HULL)),
    SUBSYSTEM_SELECTABLE(List.of(), List.of("node.researchStation.selectHint"));

    private static final class Keys {
        private static final String ALLOWS = "node.researchStation.allows";
        private static final String VIEW_HINT = "node.researchStation.viewHint";
        private static final String MISSING_BLUEPRINT = "node.researchStation.missingBlueprint";
        private static final String INCOMPATIBLE_HULL = "node.researchStation.incompatibleHull";
    }

    private final List<String> leadingKeys;
    private final List<String> trailingKeys;

    ResearchStationLines(List<String> leadingKeys, List<String> trailingKeys) {
        this.leadingKeys = leadingKeys;
        this.trailingKeys = trailingKeys;
    }

    static ResearchStationLines of(SkillNode node, ShipSkillData data, ResearchStationAccess access) {
        if (ResearchStationNodes.isStation(node)) {
            return stationLines(node, data, access);
        }
        if (!ResearchStationNodes.isSubsystem(node) || data.isAllocated(node.getId())) {
            return NONE;
        }
        if (ResearchStationNodes.isActive(data, access.isFree())) {
            return SUBSYSTEM_SELECTABLE;
        }
        return switch (access) {
            case MISSING_BLUEPRINT -> SUBSYSTEM_MISSING_BLUEPRINT;
            case INCOMPATIBLE_HULL -> SUBSYSTEM_INCOMPATIBLE_HULL;
            default -> SUBSYSTEM_INACTIVE;
        };
    }

    private static ResearchStationLines stationLines(SkillNode station, ShipSkillData data, ResearchStationAccess access) {
        if (access == ResearchStationAccess.QUALIFIED_HULL) {
            return STATION_QUALIFIED_HULL;
        }
        if (access == ResearchStationAccess.AUTOMATED) {
            return STATION_AUTOMATED;
        }
        if (data.isIntegrated(station.getId())) {
            return STATION_INTEGRATED;
        }
        return switch (access) {
            case MISSING_BLUEPRINT -> STATION_MISSING_BLUEPRINT;
            case INCOMPATIBLE_HULL -> STATION_INCOMPATIBLE_HULL;
            default -> STATION_CREWED;
        };
    }

    boolean offersIntegration() {
        return this != STATION_AUTOMATED && this != STATION_QUALIFIED_HULL && this != STATION_MISSING_BLUEPRINT
                && this != STATION_INCOMPATIBLE_HULL;
    }

    List<StyledText> leadingLines() {
        return leadingKeys.stream().map(Translation::styled).toList();
    }

    List<DescriptionLine> trailingLines() {
        return trailingKeys.stream().map(key -> new DescriptionLine(Translation.styled(key), false)).toList();
    }
}
