package exiledsector.skills.npc.plan;

public record NpcBuildaroundShortfall(Reason reason, String subjectId, String detail, float value, float needed) {

    public enum Reason {
        MISSING_NODE, LOCKED_NODE, GATED_NODE, NOT_IN_TREE, NOT_INTEGRABLE, UNKNOWN_WING, SPLASH_EXCLUDED_WING, HULL_SIZE_NOT_ALLOWED, NODE_NOT_ALLOWED,
        UNREACHABLE_NODE, TOO_MANY_NODES, NO_FREE_BAY, NO_ROLE_WING, WEAPON_SHARE
    }

    public static final String CAPITAL = "capital";
    public static final String CARRIER = "carrier";
    public static final String NO_HANGAR_CONVERSION = "no_hangar_conversion";
    public static final String HEAVY_ARMOR_AS_GOOD = "heavy_armor_as_good";
    public static final String AI_SUBSYSTEM = "ai_subsystem";

    static NpcBuildaroundShortfall of(Reason reason, String subjectId) {
        return new NpcBuildaroundShortfall(reason, subjectId, null, 0f, 0f);
    }

    static NpcBuildaroundShortfall of(Reason reason, String subjectId, String detail) {
        return new NpcBuildaroundShortfall(reason, subjectId, detail, 0f, 0f);
    }
}
