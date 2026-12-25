package exiledsector.ui.inspect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.ui.ShipCardClickTarget;
import exiledsector.ui.VanillaText;
import exiledsector.ui.codex.ShipTreeCodex;

import java.awt.Color;
import java.util.List;

final class NpcShipGrid {

    static final float ICON_SIZE = 64f;
    static final float LABEL_HEIGHT = 16f;
    static final float GAP = 8f;

    record Cell(FleetMemberAPI member, int level) {
    }

    private NpcShipGrid() {
    }

    static CustomPanelAPI create(List<Cell> cells, float gridWidth, Color frameColor, List<ShipCardClickTarget> clickTargets) {
        int cellsPerRow = cellsPerRow(gridWidth);
        CustomPanelAPI gridPanel = Global.getSettings().createCustom(gridWidth, height(cells.size(), cellsPerRow), null);
        for (int i = 0; i < cells.size(); i++) {
            CustomPanelAPI cellPanel = cellPanel(cells.get(i), frameColor, clickTargets);
            gridPanel.addComponent(cellPanel).inTL((i % cellsPerRow) * (ICON_SIZE + GAP), (i / cellsPerRow) * (cellHeight() + GAP));
        }
        return gridPanel;
    }

    static int cellsPerRow(float gridWidth) {
        return Math.max(1, (int) ((gridWidth + GAP) / (ICON_SIZE + GAP)));
    }

    static float height(int cellCount, int cellsPerRow) {
        int rows = Math.max(1, (cellCount + cellsPerRow - 1) / cellsPerRow);
        return rows * cellHeight() + (rows - 1) * GAP;
    }

    private static float cellHeight() {
        return ICON_SIZE + LABEL_HEIGHT;
    }

    private static CustomPanelAPI cellPanel(Cell cell, Color frameColor, List<ShipCardClickTarget> clickTargets) {
        CustomPanelAPI cellPanel = Global.getSettings().createCustom(ICON_SIZE, cellHeight(), null);
        TooltipMakerAPI cellElement = cellPanel.createUIElement(ICON_SIZE, cellHeight(), false);
        cellElement.addShipList(1, 1, ICON_SIZE, frameColor, List.of(cell.member()), 0f);
        LabelAPI levelLabel = VanillaText.plainPara(cellElement, Translation.msg("inspect.shipLevel").arg("level", cell.level()).text(), 0f,
                Misc.getGrayColor());
        levelLabel.setAlignment(Alignment.MID);
        cellPanel.addUIElement(cellElement).inTL(0f, 0f);
        ShipCardClickTarget clickTarget = new ShipCardClickTarget(() -> ShipTreeCodex.openTree(cell.member()), () -> true, false);
        clickTargets.add(clickTarget);
        cellPanel.addComponent(Global.getSettings().createCustom(ICON_SIZE, ICON_SIZE, clickTarget)).inTL(0f, 0f);
        return cellPanel;
    }
}
