package exiledsector.ui.socket;

public record BenchMode(String artPath, float socketX, float socketY, float orbitRadiusX, float orbitRadiusY) {

    public static final BenchMode HULL_ITEMS = new BenchMode(null, 160f, 60f, 58f, 42f);

    boolean drawsStarfield() {
        return artPath == null;
    }
}
