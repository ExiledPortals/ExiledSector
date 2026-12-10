package exiledsector.charts.atlas;

import exiledsector.charts.generation.ChartTiers;

public final class AtlasPoints {

    public static final int NO_RELEASE_TIER = 0;

    private AtlasPoints() {
    }

    public static int available(AtlasState state) {
        return Math.min(state.earnedAtlasPoints(), Math.max(cap(state), state.pointsSpentBeforeCaps()));
    }

    public static int held(AtlasState state) {
        return state.earnedAtlasPoints() - available(state);
    }

    public static int cap(AtlasState state) {
        int cap = ChartTiers.atlasPointCap(ChartTiers.LOWEST_TIER);
        for (int tier : state.clearedTiers()) {
            cap = Math.max(cap, ChartTiers.atlasPointCap(tier));
        }
        return cap;
    }

    public static int releaseTier(AtlasState state) {
        int cap = cap(state);
        for (int tier = ChartTiers.LOWEST_TIER; tier <= ChartTiers.HIGHEST_TIER; tier++) {
            if (ChartTiers.atlasPointCap(tier) > cap) {
                return tier;
            }
        }
        return NO_RELEASE_TIER;
    }
}
