package exiledsector.skills.npc.faction;

public enum NpcTechLevel {
    LOW_TECH("Low Tech", 0f),
    MIDLINE("Midline", 50f),
    HIGH_TECH("High Tech", 100f);

    private final String designType;
    private final float position;

    NpcTechLevel(String designType, float position) {
        this.designType = designType;
        this.position = position;
    }

    public float position() {
        return position;
    }

    public static NpcTechLevel byDesignType(String designType) {
        if (designType == null) {
            return null;
        }
        for (NpcTechLevel techLevel : values()) {
            if (techLevel.designType.equals(designType.trim())) {
                return techLevel;
            }
        }
        return null;
    }
}
