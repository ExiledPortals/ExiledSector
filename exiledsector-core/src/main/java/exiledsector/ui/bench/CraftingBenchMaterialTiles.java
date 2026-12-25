package exiledsector.ui.bench;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemDefinition;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.GrowableMaterial;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.ui.ScreenRect;
import exiledsector.ui.tooltip.TooltipTextSize;
import exiledsector.ui.VanillaText;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.CargoIconLooks;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class CraftingBenchMaterialTiles {

    private interface TileLeft {

        float in(BenchSpread spread);
    }

    private enum TileGroup {ORBIT, COLUMN, TRAY}

    private record TileSpot(PositionAPI tile, PositionAPI count, TileLeft left, float top, float size, TileGroup group) {
    }

    private static final float COUNT_INSET = 4f;
    private static final String FALLBACK_ICON = ItemDefinition.FALLBACK_ICON;

    private final CraftingBenchPanel bench;
    private final List<TileSpot> tileSpots = new ArrayList<>();
    private UIComponentAPI recipesElement;
    private BenchMaterialsPanel materialsPanel;

    CraftingBenchMaterialTiles(CraftingBenchPanel bench) {
        this.bench = bench;
    }

    UIComponentAPI recipesElement() {
        return recipesElement;
    }

    ScreenRect orbitBounds() {
        return tileBounds(spot -> spot.group() == TileGroup.ORBIT);
    }

    private ScreenRect tileBounds(Predicate<TileSpot> wanted) {
        CraftingBenchGeometry geometry = bench.geometry();
        if (!bench.laidOut() || geometry.embedded()) {
            return null;
        }
        ScreenRect bounds = null;
        float recipesLeft = bench.panelPosition.getX() + geometry.sceneLeft();
        float recipesTop = bench.panelPosition.getY() + bench.panelHeight - geometry.sceneTop();
        for (TileSpot spot : tileSpots) {
            if (wanted.test(spot)) {
                ScreenRect tile = new ScreenRect(recipesLeft + spot.left().in(geometry.spread()), recipesTop - spot.top() - spot.size(), spot.size(),
                        spot.size());
                bounds = bounds == null ? tile : bounds.union(tile);
            }
        }
        return bounds;
    }

    void applySpread() {
        CraftingBenchGeometry geometry = bench.geometry();
        if (recipesElement != null) {
            recipesElement.getPosition().setSize(geometry.spread().artWidth(), BenchScene.ART_HEIGHT * geometry.sceneScale());
        }
        placeTiles();
    }

    void rebuild() {
        CraftingBenchGeometry geometry = bench.geometry();
        if (geometry.embedded()) {
            rebuildMaterials();
            return;
        }
        float sceneScale = geometry.sceneScale();
        float artHeight = BenchScene.ART_HEIGHT * sceneScale;
        TooltipMakerAPI element = bench.panelRoot.createUIElement(geometry.spread().artWidth(), artHeight, false);
        tileSpots.clear();
        CraftingMaterials materials = HoloPanel.playerMaterials();
        BenchModeSupport support = bench.support();
        List<CraftingMaterialFamily> shownCraftingItems = support.craftingItems();
        List<CraftingMaterialFamily> orbitCraftingItems = shownCraftingItems.stream().filter(support::inOrbit).toList();
        List<CraftingMaterialFamily> columnCraftingItems = shownCraftingItems.stream().filter(craftingItem -> !support.inOrbit(craftingItem)).toList();
        float tileSize = geometry.tileSize();
        OrbitShape shape = geometry.orbitShape();
        float socketY = shape.socketY() * sceneScale;
        for (int i = 0; i < orbitCraftingItems.size(); i++) {
            float angle = shape.tileAngle(i, orbitCraftingItems.size());
            float socketOffsetX = shape.radiusX() * sceneScale * (float) Math.cos(angle) - tileSize / 2f;
            float tileCentreY = socketY - shape.radiusY() * sceneScale * (float) Math.sin(angle);
            addTile(element, orbitCraftingItems.get(i), placed -> placed.socketX() + socketOffsetX, tileCentreY - tileSize / 2f, tileSize, materials, TileGroup.ORBIT);
        }
        float columnGap = BenchScene.COLUMN_GAP * sceneScale;
        for (int i = 0; i < columnCraftingItems.size(); i++) {
            float tileTop = CraftingBenchGeometry.columnTileTop(i, columnCraftingItems.size(), socketY, tileSize, columnGap, artHeight);
            addTile(element, columnCraftingItems.get(i), BenchSpread::columnLeft, tileTop, tileSize, materials, TileGroup.COLUMN);
        }
        List<BenchTray> offeredTrays = geometry.offersTrays() ? support.trays() : List.of();
        for (int i = 0; i < offeredTrays.size(); i++) {
            float tileTop = CraftingBenchGeometry.columnTileTop(i, offeredTrays.size(), socketY, tileSize, columnGap, artHeight);
            addTrayControl(element, offeredTrays.get(i), tileTop, tileSize);
        }
        recipesElement = bench.replaceElement(recipesElement, element, geometry.sceneLeft(), geometry.sceneTop());
    }

    private void addTrayControl(TooltipMakerAPI element, BenchTray tray, float tileTop, float tileSize) {
        CraftingBenchTrayDock trayDock = bench.trayDock();
        CraftingBenchTile control = CraftingBenchTile.entry(BenchTrayEntry.shownIcons(tray.iconPaths()), null, bench::traysUsable,
                () -> trayDock.isOpen(tray), bench.tileHandler(tray, anchor -> trayDock.showControlTooltip(tray, anchor), skipConfirm -> trayDock.toggle(tray),
                        skipConfirm -> {
                        }));
        PositionAPI tile = element.addCustom(Global.getSettings().createCustom(tileSize, tileSize, control), 0f).getPosition();
        tileSpots.add(new TileSpot(tile, null, BenchSpread::controlsLeft, tileTop, tileSize, TileGroup.TRAY));
        tile.inTL(bench.geometry().spread().controlsLeft(), tileTop);
    }

    private void placeTiles() {
        for (TileSpot spot : tileSpots) {
            float tileLeft = spot.left().in(bench.geometry().spread());
            spot.tile().inTL(tileLeft, spot.top());
            if (spot.count() != null) {
                placeCount(spot.count(), tileLeft, spot.top(), spot.size());
            }
        }
    }

    private void rebuildMaterials() {
        if (bench.isClosing()) {
            return;
        }
        CraftingMaterials materials = HoloPanel.playerMaterials();
        List<SectionedTileGrid.Tile> craftingItemTiles = new ArrayList<>();
        for (CraftingMaterialFamily craftingItem : bench.support().craftingItems()) {
            craftingItemTiles.add(new SectionedTileGrid.Tile(craftingItemTile(craftingItem, materials), materials.count(craftingItem.itemId())));
        }
        List<SectionedTileGrid.Section> sections = new ArrayList<>();
        sections.add(new SectionedTileGrid.Section(Translation.text("ui.craftingBench.materials.craftingItems"), Misc.getBasePlayerColor(), craftingItemTiles));
        if (materialsPanel == null) {
            materialsPanel = BenchMaterialsPanel.open(bench.hostPanel, bench.geometry().embeddedLayout().materials(), sections,
                    () -> bench.queue(bench.hoverTooltip::hide));
        } else {
            materialsPanel.show(sections);
        }
    }

    void closeMaterials() {
        if (materialsPanel != null) {
            materialsPanel.close();
            materialsPanel = null;
        }
    }

    private TileInput.Handler craftingItemHandler(CraftingMaterialFamily craftingItem) {
        return bench.tileHandler(craftingItem, anchor -> showTooltip(craftingItem, anchor), skipConfirm -> bench.tileClicked(craftingItem, skipConfirm),
                skipConfirm -> bench.tileRightClicked(craftingItem, skipConfirm));
    }

    private void addSpot(TooltipMakerAPI element, CustomPanelAPI tilePanel, CraftingMaterialFamily craftingItem, TileLeft tileLeft, float tileTop,
                         float tileSize, CraftingMaterials materials, TileGroup group) {
        CraftingBenchGeometry geometry = bench.geometry();
        PositionAPI tile = element.addCustom(tilePanel, 0f).getPosition();
        PositionAPI count = addCount(element, craftingItem.itemId(), tileSize, materials, geometry.docked() ? Fonts.ORBITRON_20AA : Fonts.ORBITRON_12);
        tileSpots.add(new TileSpot(tile, count, tileLeft, tileTop, tileSize, group));
        float left = tileLeft.in(geometry.spread());
        tile.inTL(left, tileTop);
        placeCount(count, left, tileTop, tileSize);
    }

    private CraftingBenchTile craftingItemTile(CraftingMaterialFamily craftingItem, CraftingMaterials materials) {
        boolean owned = materials.count(craftingItem.itemId()) > 0;
        return CraftingBenchTile.usable(recipeIcons(craftingItem), recipeLook(craftingItem), () -> owned, craftingItemHandler(craftingItem));
    }

    private static PositionAPI addCount(TooltipMakerAPI element, String itemId, float tileSize, CraftingMaterials materials, String font) {
        int ownedCount = materials.count(itemId);
        Color countColor = ownedCount > 0 ? Misc.getBrightPlayerColor() : Misc.getGrayColor();
        element.setParaFont(font);
        LabelAPI countLabel = VanillaText.plainPara(element, String.valueOf(ownedCount), 0f, countColor);
        countLabel.setAlignment(Alignment.RMID);
        PositionAPI count = countLabel.autoSizeToWidth(tileSize - COUNT_INSET * 2f);
        element.setParaFontDefault();
        return count;
    }

    private static void placeCount(PositionAPI count, float tileLeft, float tileTop, float tileSize) {
        count.inTL(tileLeft + COUNT_INSET, tileTop + tileSize - count.getHeight() - COUNT_INSET);
    }

    private void addTile(TooltipMakerAPI element, CraftingMaterialFamily craftingItem, TileLeft tileLeft, float tileTop, float tileSize,
                         CraftingMaterials materials, TileGroup group) {
        CustomPanelAPI tilePanel = Global.getSettings().createCustom(tileSize, tileSize, craftingItemTile(craftingItem, materials));
        addSpot(element, tilePanel, craftingItem, tileLeft, tileTop, tileSize, materials, group);
    }

    private void showTooltip(CraftingMaterialFamily craftingItem, PositionAPI anchor) {
        bench.hoverTooltip.show(craftingItem, CraftingBenchPanel.itemTooltipWidth(), (element, expanded) -> writeTooltip(element, craftingItem), anchor,
                bench.tilePlacement(), HoloPanel.PAD);
    }

    void writeTooltip(TooltipMakerAPI element, CraftingMaterialFamily craftingItem) {
        BenchModeSupport support = bench.support();
        TooltipTextSize.applyNameFont(element);
        VanillaText.plainPara(element, CraftingBenchPanel.recipeName(craftingItem), 0f, Misc.getBrightPlayerColor());
        TooltipTextSize.applyBodyFont(element);
        VanillaText.addPara(element, support.craftingItemDescription(craftingItem), HoloPanel.GAP, Misc.getTextColor());
        VanillaText.addLines(element, support.craftingItemLines(craftingItem), HoloPanel.GAP, Misc.getTextColor());
        for (String line : tooltipHints(craftingItem)) {
            VanillaText.plainPara(element, line, HoloPanel.GAP, Misc.getGrayColor());
        }
    }

    private List<String> tooltipHints(CraftingMaterialFamily craftingItem) {
        List<String> hints = new ArrayList<>();
        int ownedCount = HoloPanel.playerMaterials().count(craftingItem.itemId());
        hints.add(Translation.msg("ui.craftingBench.tile.inStorage").arg("count", ownedCount).text());
        if (ownedCount == 0) {
            if (craftingItem.growable()) {
                hints.add(Translation.text("ui.craftingBench.tile.noneOwned"));
            }
        } else {
            BenchModeSupport support = bench.support();
            BenchModeSupport.Refusal refusal = support.refusal(craftingItem, bench.loaded(), support.store(), HoloPanel.playerMaterials(),
                    CraftingBenchPanel.allowedUniques(), bench.appliedInhibitors());
            hints.add(refusal.allowed()
                    ? Translation.msg(support.useHintKey()).arg("target", bench.loaded().name()).text() : bench.refusalText(craftingItem, refusal.verdict()));
        }
        hints.add(growHint(craftingItem));
        return hints;
    }

    static String growHint(GrowableMaterial material) {
        return material.growable()
                ? Translation.msg("ui.craftingBench.tile.grow").arg("cost", material.feedstockCost()).text()
                : Translation.text("ui.craftingBench.tile.notGrowable");
    }

    private static List<String> recipeIcons(CraftingMaterialFamily craftingItem) {
        String iconPath = MaterialItems.loadedIconPath(craftingItem.itemId());
        return List.of(iconPath == null ? FALLBACK_ICON : iconPath);
    }

    private static CargoIconLook recipeLook(CraftingMaterialFamily craftingItem) {
        return CargoIconLooks.forMaterial(craftingItem.itemId());
    }
}
