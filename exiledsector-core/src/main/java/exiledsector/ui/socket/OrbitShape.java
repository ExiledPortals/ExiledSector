package exiledsector.ui.socket;

record OrbitShape(float socketX, float socketY, float radiusX, float radiusY, boolean fullCircle) {

    static final float CIRCLE_RADIUS_X = 82f;
    static final float CIRCLE_RADIUS_Y = 72f;
    static final float CIRCLE_TILE_SIZE = 28f;
    static final float CIRCLE_SLOT_RADIUS = 36f;

    static OrbitShape arc(BenchMode mode) {
        return new OrbitShape(mode.socketX(), mode.socketY(), mode.orbitRadiusX(), mode.orbitRadiusY(), false);
    }

    static OrbitShape circle(BenchMode mode) {
        return new OrbitShape(mode.socketX(), BenchScene.ART_HEIGHT / 2f, CIRCLE_RADIUS_X, CIRCLE_RADIUS_Y, true);
    }

    float tileAngle(int index, int tileCount) {
        if (!fullCircle) {
            return CraftingBenchGeometry.tileAngle(index, tileCount);
        }
        double middleIndex = (tileCount - 1) / 2.0;
        return (float) (Math.PI / 2.0 + (middleIndex - index) * 2.0 * Math.PI / Math.max(1, tileCount));
    }

    float tileSize(float scale) {
        return fullCircle ? CIRCLE_TILE_SIZE * scale : BenchScene.tileSize(scale);
    }

    float slotRadius(float scale) {
        return (fullCircle ? CIRCLE_SLOT_RADIUS : BenchScene.SLOT_RADIUS) * scale;
    }

    float sideReach(float scale, float tileSize) {
        float across = fullCircle ? radiusX : radiusX * (float) Math.cos(BenchScene.ORBIT_DROP_RADIANS);
        return across * scale + tileSize / 2f;
    }
}
