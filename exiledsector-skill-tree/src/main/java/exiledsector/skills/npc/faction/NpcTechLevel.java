package exiledsector.skills.npc.faction;

import java.util.Arrays;
import java.util.List;

public enum NpcTechLevel {
    LOW_TECH("Low Tech", "low_tech", 0f),
    MIDLINE("Midline", "midline", 50f),
    HIGH_TECH("High Tech", "high_tech", 100f);

    private static final String ROOT_TYPE_PREFIX = "root_";

    private final String designType;
    private final String tag;
    private final float position;

    NpcTechLevel(String designType, String tag, float position) {
        this.designType = designType;
        this.tag = tag;
        this.position = position;
    }

    public String tag() {
        return tag;
    }

    public String rootTypeId() {
        return ROOT_TYPE_PREFIX + tag;
    }

    public float position() {
        return position;
    }

    public static List<String> tags() {
        return Arrays.stream(values()).map(NpcTechLevel::tag).toList();
    }

    public static NpcTechLevel byTag(String tag) {
        for (NpcTechLevel techLevel : values()) {
            if (techLevel.tag.equals(tag)) {
                return techLevel;
            }
        }
        return null;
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
