package exiledsector.skills.decoration;

import exiledsector.data.EnumKeys;

public enum DecorationKind {
    STAR("star"),
    IMAGE("image"),
    RING_BELT("ringBelt"),
    THREAT_UNIT("threatUnit"),
    SERPENT("serpent"),
    SHROUDED_MAW("shroudedMaw"),
    HYPERSHUNT("hypershunt");

    private final String dataKey;

    DecorationKind(String dataKey) {
        this.dataKey = dataKey;
    }

    public String dataKey() {
        return dataKey;
    }

    public static DecorationKind byDataKey(String dataKey) {
        return EnumKeys.byId(values(), DecorationKind::dataKey, dataKey);
    }
}
