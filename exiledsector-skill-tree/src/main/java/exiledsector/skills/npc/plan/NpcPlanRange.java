package exiledsector.skills.npc.plan;

public enum NpcPlanRange {
    CLOSE("close"),
    MID("mid"),
    LONG("long");

    private final String id;

    NpcPlanRange(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static NpcPlanRange byId(String rangeId) {
        for (NpcPlanRange range : values()) {
            if (range.id.equals(rangeId)) {
                return range;
            }
        }
        return null;
    }
}
