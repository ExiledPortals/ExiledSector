package exiledsector.ui.socket;

import exiledsector.Easing;

final class CraftingBenchGeometry {

    static final float FRAME_INSET = 8f;
    static final float TRAY_SIDE_INSET = 20f;
    static final float PLATE_PAD = 6f;
    static final float SIDE_DETAILS_MIN_WIDTH = 220f;

    private final BenchMode benchMode;
    private final float sceneScale;
    private final float sideDetailsWidth;
    private final boolean docked;
    private final BenchLayout embeddedLayout;
    private final FreeArea trayPane;
    private final float panelHeight;
    private final float headerBottom;
    private BenchSpread.Contents spreadContents;
    private BenchSpread spread;

    private CraftingBenchGeometry(BenchMode benchMode, float sceneScale, float sideDetailsWidth, boolean docked, BenchLayout embeddedLayout,
                                  FreeArea trayPane, float panelHeight, float headerBottom) {
        this.benchMode = benchMode;
        this.sceneScale = sceneScale;
        this.sideDetailsWidth = sideDetailsWidth;
        this.docked = docked;
        this.embeddedLayout = embeddedLayout;
        this.trayPane = trayPane;
        this.panelHeight = panelHeight;
        this.headerBottom = headerBottom;
    }

    static CraftingBenchGeometry embedded(BenchMode benchMode, BenchLayout layout, float headerBottom) {
        return new CraftingBenchGeometry(benchMode, layout.socketRadius() / BenchScene.SLOT_RADIUS, 0f, false, layout, null, layout.panel().height(),
                headerBottom);
    }

    static CraftingBenchGeometry floating(BenchMode benchMode, float sceneScale, float headerBottom) {
        return new CraftingBenchGeometry(benchMode, sceneScale, 0f, false, null, null, sizeFor(sceneScale, BenchScene.ART_HEIGHT), headerBottom);
    }

    static CraftingBenchGeometry docked(BenchMode benchMode, SocketPanelPlacement area, FreeArea trayPane, float headerBottom) {
        float sceneScale = dockedScale(area.panelWidth(), area.panelHeight());
        return new CraftingBenchGeometry(benchMode, sceneScale, area.panelWidth() - sizeFor(sceneScale, BenchScene.ART_WIDTH), true, null, trayPane,
                area.panelHeight(), headerBottom);
    }

    static float dockedScale(float areaWidth, float areaHeight) {
        return BenchScene.scaleFor(areaWidth - SIDE_DETAILS_MIN_WIDTH - FRAME_INSET * 2f, areaHeight - HoloPanel.VANILLA_TAB_HEIGHT - FRAME_INSET * 2f);
    }

    static float scaleFor(float areaWidth, float areaHeight) {
        return BenchScene.scaleFor(areaWidth - FRAME_INSET * 2f, areaHeight - FRAME_INSET * 2f);
    }

    static float sizeFor(float scale, float artSize) {
        return artSize * scale + FRAME_INSET * 2f;
    }

    static float tileAngle(int index, int tileCount) {
        if (tileCount <= 1) {
            return (float) (Math.PI / 2.0);
        }
        float firstAngle = (float) Math.PI + BenchScene.ORBIT_DROP_RADIANS;
        float lastAngle = -BenchScene.ORBIT_DROP_RADIANS;
        return firstAngle - index * (firstAngle - lastAngle) / (tileCount - 1);
    }

    static float columnTileTop(int index, int tileCount, float centreY, float tileSize, float gap, float areaHeight) {
        float columnHeight = tileCount * tileSize + Math.max(0, tileCount - 1) * gap;
        float columnTop = Math.max(0f, Math.min(centreY - columnHeight / 2f, areaHeight - columnHeight));
        return columnTop + index * (tileSize + gap);
    }

    float sceneScale() {
        return sceneScale;
    }

    float sideDetailsWidth() {
        return sideDetailsWidth;
    }

    boolean docked() {
        return docked;
    }

    BenchLayout embeddedLayout() {
        return embeddedLayout;
    }

    boolean embedded() {
        return embeddedLayout != null;
    }

    FreeArea trayPane() {
        return trayPane;
    }

    BenchSpread spread() {
        return spread;
    }

    boolean offersTrays() {
        return spreadContents.trays();
    }

    void refreshContents(BenchModeSupport support) {
        boolean orbit = support.craftingItems().stream().anyMatch(support::inOrbit);
        spreadContents = new BenchSpread.Contents(orbit, support.reservesColumn(), embeddedLayout == null && !support.trays().isEmpty());
    }

    void respread(float contractProgress, float trayProgress, float trayWidth) {
        OrbitShape shape = orbitShape();
        BenchSpread full = BenchSpread.full(shape, sceneScale, spreadContents);
        BenchSpread contracted = full.towards(BenchSpread.contracted(shape, sceneScale, spreadContents), Easing.smooth(contractProgress));
        if (traysBeside()) {
            spread = contracted;
            return;
        }
        spread = contracted.towards(BenchSpread.trayOpen(shape, sceneScale, spreadContents, trayWidth), Easing.smooth(trayProgress));
    }

    float fittedPanelWidth() {
        return spread.artWidth() + FRAME_INSET * 2f + sideDetailsWidth;
    }

    float artY(float artPixels) {
        return sceneTop() + artPixels * sceneScale;
    }

    float sceneLeft() {
        return FRAME_INSET + sideDetailsWidth;
    }

    float sceneTop() {
        return docked ? HoloPanel.VANILLA_TAB_HEIGHT + FRAME_INSET : FRAME_INSET;
    }

    OrbitShape orbitShape() {
        return docked ? OrbitShape.circle(benchMode) : OrbitShape.arc(benchMode);
    }

    float tileSize() {
        return orbitShape().tileSize(sceneScale);
    }

    float slotRadius() {
        return embeddedLayout != null ? embeddedLayout.socketRadius() : orbitShape().slotRadius(sceneScale);
    }

    float socketX() {
        return embeddedLayout != null ? embeddedLayout.socketX() : sceneLeft() + spread.socketX();
    }

    float socketY() {
        return embeddedLayout != null ? embeddedLayout.socketY() : artY(orbitShape().socketY());
    }

    boolean traysBeside() {
        return trayPane != null && embeddedLayout == null;
    }

    boolean detailsBeside() {
        return sideDetailsWidth > 0f;
    }

    float detailsLeft() {
        return detailsBeside() ? FRAME_INSET + PLATE_PAD : detailsLeftX();
    }

    float detailsTop() {
        return detailsBeside() ? headerBottom + FRAME_INSET : artY(BenchScene.detailsTop(benchMode));
    }

    float detailsWidth() {
        return detailsBeside() ? sideDetailsWidth - FRAME_INSET * 2f - PLATE_PAD : BenchScene.DETAILS_WIDTH * sceneScale;
    }

    float detailsHeight(boolean showsOpenButton) {
        return detailsBeside() ? panelHeight - detailsTop() - FRAME_INSET : detailsArtHeight(showsOpenButton) * sceneScale;
    }

    float detailsLeftX() {
        return FRAME_INSET + spread.socketX() - BenchScene.DETAILS_WIDTH / 2f * sceneScale;
    }

    float detailsArtHeight(boolean showsOpenButton) {
        float detailsBottom = showsOpenButton ? BenchScene.CHART_DETAILS_BOTTOM : BenchScene.DETAILS_BOTTOM;
        return detailsBottom - BenchScene.detailsTop(benchMode);
    }

    float openButtonTop() {
        float plateBottom = artY(BenchScene.CHART_DETAILS_BOTTOM) + PLATE_PAD;
        return Math.max(artY(BenchScene.OPEN_BUTTON_TOP), plateBottom + PLATE_PAD);
    }

    float wantedTrayWidth(BenchTray tray) {
        if (tray.iconColumns() > 0) {
            return TRAY_SIDE_INSET * 2f + BenchTrayList.tileColumnsWidth(tray.iconColumns(), tileSize());
        }
        return BenchSpread.maxTrayWidth(orbitShape(), sceneScale, spreadContents);
    }

    float trayPlateTop() {
        if (traysBeside()) {
            return trayPane.top();
        }
        return headerBottom + HoloPanel.GAP;
    }

    float trayHeight() {
        if (traysBeside()) {
            return trayPane.height();
        }
        return artY(BenchScene.TRAY_BOTTOM) - trayPlateTop();
    }

    float trayLeft() {
        if (traysBeside()) {
            return trayPane.left() + TRAY_SIDE_INSET;
        }
        return sceneLeft() + spread.trayLeft() + TRAY_SIDE_INSET;
    }

    float trayTop() {
        return trayPlateTop() + HoloPanel.PAD;
    }

    float trayListWidth() {
        if (traysBeside()) {
            return trayPane.width() - TRAY_SIDE_INSET * 2f;
        }
        return spread.trayWidth() - TRAY_SIDE_INSET * 2f;
    }
}
