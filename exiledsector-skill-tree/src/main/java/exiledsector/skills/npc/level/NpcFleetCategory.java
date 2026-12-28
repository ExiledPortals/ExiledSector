package exiledsector.skills.npc.level;

import exiledsector.data.EnumKeys;

public enum NpcFleetCategory {
    PIRATE("pirate"),
    FACTION("faction"),
    AI("ai");

    private final String csvId;

    NpcFleetCategory(String csvId) {
        this.csvId = csvId;
    }

    public String csvId() {
        return csvId;
    }

    public static NpcFleetCategory fromCsvId(String csvId) {
        return EnumKeys.byId(values(), NpcFleetCategory::csvId, csvId);
    }
}
