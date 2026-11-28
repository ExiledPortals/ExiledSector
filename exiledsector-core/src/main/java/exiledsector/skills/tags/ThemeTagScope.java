package exiledsector.skills.tags;

import exiledsector.data.EnumKeys;

public enum ThemeTagScope {
    SHIP("ship"),
    STAR_CHART("star_chart");

    private final String id;

    ThemeTagScope(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static ThemeTagScope byId(String id) {
        return EnumKeys.byId(values(), ThemeTagScope::id, id);
    }
}
