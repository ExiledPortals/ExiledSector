package exiledsector.charts.officer.reward;

import exiledsector.data.EnumKeys;

public enum CraftingTier {
    LOW("low", 7),
    MID("mid", 3),
    HIGH("high", 1);

    private final String id;
    private final int maxCount;

    CraftingTier(String id, int maxCount) {
        this.id = id;
        this.maxCount = maxCount;
    }

    public String id() {
        return id;
    }

    public int maxCount() {
        return maxCount;
    }

    public static CraftingTier byId(String id) {
        return EnumKeys.byId(values(), CraftingTier::id, id);
    }
}
