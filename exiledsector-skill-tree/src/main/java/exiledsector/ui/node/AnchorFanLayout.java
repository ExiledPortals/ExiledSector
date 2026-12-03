package exiledsector.ui.node;

final class AnchorFanLayout {

    private static final double TOP_RADIANS = Math.PI / 2;

    private AnchorFanLayout() {
    }

    static float radius(int slotCount, float slotSize, float slotGap, float minimumRadius) {
        if (slotCount < 2) {
            return minimumRadius;
        }
        float neighbourSpacing = (float) ((slotSize + slotGap) / (2 * Math.sin(Math.PI / slotCount)));
        return Math.max(minimumRadius, neighbourSpacing);
    }

    static double angleRadians(int slot, int slotCount) {
        return TOP_RADIANS - 2 * Math.PI * slot / Math.max(1, slotCount);
    }
}
