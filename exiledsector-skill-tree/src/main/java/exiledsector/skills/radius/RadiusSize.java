package exiledsector.skills.radius;

import exiledsector.data.EnumKeys;

public enum RadiusSize {
    SMALL,
    MEDIUM,
    LARGE,
    EXTRA_LARGE;

    public String dataKey() {
        return EnumKeys.key(this);
    }

    public static String dataKeys() {
        return String.join(", ", EnumKeys.keys(RadiusSize.class));
    }

    public static RadiusSize byDataKeyOrNull(String key) {
        return EnumKeys.parse(RadiusSize.class, key);
    }
}
