package exiledsector.skills.npc.plan;

public enum NpcPlanRange {
    CLOSE("close", 0f, 600f),
    MID("mid", 600f, 900f),
    LONG("long", 900f, Float.MAX_VALUE);

    private final String id;
    private final float minAnchor;
    private final float maxAnchor;

    NpcPlanRange(String id, float minAnchor, float maxAnchor) {
        this.id = id;
        this.minAnchor = minAnchor;
        this.maxAnchor = maxAnchor;
    }

    public String id() {
        return id;
    }

    public float minAnchor() {
        return minAnchor;
    }

    public float maxAnchor() {
        return maxAnchor;
    }

    public boolean holds(float weaponRange) {
        return weaponRange >= minAnchor && weaponRange < maxAnchor;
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
