package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ui.VanillaText;
import exiledsector.ui.util.GLDraw;

import java.awt.Color;
import java.util.List;
import java.util.function.Function;

final class ItemGrid {

    static final float SCROLLBAR_ROOM = 14f;
    static final float MIN_CELL_SIZE = 72f;
    private static final float COLUMN_FIT_SLACK = 0.5f;
    private static final float BADGE_INSET = 5f;
    private static final float BADGE_HEIGHT = 18f;
    private static final float VANILLA_CELL_INSET = 6f;

    private ItemGrid() {
    }

    static int columnsFor(float panelWidth) {
        float gridWidth = panelWidth - HoloPanel.PAD * 2f - SCROLLBAR_ROOM;
        return Math.max(1, (int) ((gridWidth + HoloPanel.GAP + COLUMN_FIT_SLACK) / (MIN_CELL_SIZE + HoloPanel.GAP)));
    }

    static float cellSize(float gridWidth, int columns) {
        return (gridWidth - SCROLLBAR_ROOM - (columns - 1) * HoloPanel.GAP) / columns;
    }

    static <T> TooltipMakerAPI build(CustomPanelAPI root, float gridWidth, float gridHeight, int columns, List<T> items,
                                     Function<T, CustomUIPanelPlugin> cellFor, String emptyText) {
        return build(root, gridWidth, gridHeight, columns, items, cellFor, item -> null, emptyText);
    }

    static <T> TooltipMakerAPI build(CustomPanelAPI root, float gridWidth, float gridHeight, int columns, List<T> items,
                                     Function<T, CustomUIPanelPlugin> cellFor, Function<T, String> badgeFor, String emptyText) {
        float cellSize = cellSize(gridWidth, columns);
        TooltipMakerAPI element = root.createUIElement(gridWidth, gridHeight, true);
        if (items.isEmpty()) {
            VanillaText.plainPara(element, emptyText, 0f, Misc.getGrayColor());
        }
        for (int start = 0; start < items.size(); start += columns) {
            CustomPanelAPI rowPanel = Global.getSettings().createCustom(gridWidth - SCROLLBAR_ROOM, cellSize, null);
            for (int i = start; i < Math.min(items.size(), start + columns); i++) {
                float cellLeft = (i - start) * (cellSize + HoloPanel.GAP);
                CustomPanelAPI cellPanel = Global.getSettings().createCustom(cellSize, cellSize, cellFor.apply(items.get(i)));
                rowPanel.addComponent(cellPanel).inTL(cellLeft, 0f);
                String badge = badgeFor.apply(items.get(i));
                if (badge != null) {
                    addBadge(rowPanel, badge, cellLeft, cellSize);
                }
            }
            element.addCustom(rowPanel, start == 0 ? 0f : HoloPanel.GAP);
        }
        return element;
    }

    static int vanillaColumns(float gridWidth) {
        return Math.max(1, Math.round((gridWidth - SCROLLBAR_ROOM) / HoloPanel.VANILLA_CELL_SIZE));
    }

    static <T> TooltipMakerAPI buildVanillaCells(CustomPanelAPI root, float gridWidth, float gridHeight, List<T> items,
                                                 Function<T, CustomUIPanelPlugin> cellFor, Function<T, String> badgeFor, String emptyText,
                                                 Color lineColor) {
        float cellsWidth = gridWidth - SCROLLBAR_ROOM;
        int columns = vanillaColumns(gridWidth);
        float cellSize = cellsWidth / columns;
        int rows = Math.max((items.size() + columns - 1) / columns, (int) (gridHeight / cellSize));
        TooltipMakerAPI element = root.createUIElement(gridWidth, gridHeight, true);
        for (int row = 0; row < rows; row++) {
            CustomPanelAPI rowPanel = Global.getSettings().createCustom(cellsWidth, cellSize, new CellLines(columns, cellSize, lineColor));
            for (int column = 0; column < columns; column++) {
                int index = row * columns + column;
                if (index >= items.size()) {
                    break;
                }
                float cellLeft = column * cellSize;
                float iconSize = cellSize - VANILLA_CELL_INSET * 2f;
                CustomPanelAPI cellPanel = Global.getSettings().createCustom(iconSize, iconSize, cellFor.apply(items.get(index)));
                rowPanel.addComponent(cellPanel).inTL(cellLeft + VANILLA_CELL_INSET, VANILLA_CELL_INSET);
                String badge = badgeFor.apply(items.get(index));
                if (badge != null) {
                    addBadge(rowPanel, badge, cellLeft + VANILLA_CELL_INSET, iconSize);
                }
            }
            if (row == 0 && items.isEmpty()) {
                TooltipMakerAPI emptyElement = rowPanel.createUIElement(cellsWidth - VANILLA_CELL_INSET * 2f, cellSize, false);
                VanillaText.plainPara(emptyElement, emptyText, 0f, Misc.getGrayColor());
                rowPanel.addUIElement(emptyElement).inTL(VANILLA_CELL_INSET, VANILLA_CELL_INSET);
            }
            element.addCustom(rowPanel, 0f);
        }
        return element;
    }

    private static final class CellLines extends BaseCustomUIPanelPlugin {

        private final int columns;
        private final float cellSize;
        private final Color lineColor;
        private PositionAPI rowPosition;

        private CellLines(int columns, float cellSize, Color lineColor) {
            this.columns = columns;
            this.cellSize = cellSize;
            this.lineColor = lineColor;
        }

        @Override
        public void positionChanged(PositionAPI position) {
            rowPosition = position;
        }

        @Override
        public void renderBelow(float alphaMult) {
            if (rowPosition == null) {
                return;
            }
            float left = rowPosition.getX();
            float bottom = rowPosition.getY();
            GLDraw.fillQuad(left, bottom + cellSize - 1f, rowPosition.getWidth(), 1f, lineColor, alphaMult);
            for (int column = 1; column <= columns; column++) {
                GLDraw.fillQuad(left + column * cellSize - 1f, bottom, 1f, cellSize, lineColor, alphaMult);
            }
        }
    }

    private static void addBadge(CustomPanelAPI rowPanel, String badge, float cellLeft, float cellSize) {
        float badgeWidth = cellSize - BADGE_INSET * 2f;
        TooltipMakerAPI badgeElement = rowPanel.createUIElement(badgeWidth, BADGE_HEIGHT, false);
        LabelAPI label = VanillaText.plainPara(badgeElement, badge, 0f, Misc.getHighlightColor());
        label.setAlignment(Alignment.RMID);
        label.getPosition().setSize(badgeWidth, BADGE_HEIGHT);
        rowPanel.addUIElement(badgeElement).inTL(cellLeft + BADGE_INSET, cellSize - BADGE_INSET - BADGE_HEIGHT);
    }
}
