package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.Rects;

import java.util.ArrayList;
import java.util.List;

abstract class ShipPopupList extends BaseCustomUIPanelPlugin {

    static final float ROW_GAP = 6f;
    static final float SCROLLBAR_ROOM = 14f;

    record Layout(float innerHeight, boolean scrolls, float scrollOffset) {
    }

    protected final CustomPanelAPI hostPanel;
    protected final List<ShipCardClickTarget> clickTargets = new ArrayList<>();
    private CustomPanelAPI listPanel;
    private PositionAPI listPosition;

    ShipPopupList(CustomPanelAPI hostPanel) {
        this.hostPanel = hostPanel;
    }

    static Layout layout(int rowCount, int selectedRow, float rowHeight, float maxInnerHeight) {
        float rowsHeight = rowCount * rowHeight + Math.max(0, rowCount - 1) * ROW_GAP;
        boolean scrolls = rowsHeight > maxInnerHeight;
        float innerHeight = Math.min(rowsHeight, maxInnerHeight);
        if (!scrolls || selectedRow < 0) {
            return new Layout(innerHeight, scrolls, 0f);
        }
        float selectedCentre = selectedRow * (rowHeight + ROW_GAP) + rowHeight / 2f;
        float scrollOffset = Math.max(0f, Math.min(selectedCentre - innerHeight / 2f, rowsHeight - innerHeight));
        return new Layout(innerHeight, true, scrollOffset);
    }

    boolean isOpen() {
        return listPanel != null;
    }

    boolean contains(float x, float y) {
        return listPosition != null && Rects.contains(listPosition, x, y);
    }

    CustomPanelAPI showListPanel(float panelWidth, float panelHeight, float left, float bottom) {
        listPanel = Global.getSettings().createCustom(panelWidth, panelHeight, this);
        hostPanel.addComponent(listPanel).inBL(left, bottom);
        return listPanel;
    }

    void clipClickTargetsTo(TooltipMakerAPI rows) {
        ScrollPanelAPI scroller = rows.getExternalScroller();
        PositionAPI visibleArea = scroller != null ? scroller.getPosition() : rows.getPosition();
        for (ShipCardClickTarget clickTarget : clickTargets) {
            clickTarget.clipTo(visibleArea);
        }
    }

    void close() {
        if (listPanel == null) {
            return;
        }
        for (ShipCardClickTarget clickTarget : clickTargets) {
            clickTarget.hideTooltip();
        }
        clickTargets.clear();
        hostPanel.removeComponent(listPanel);
        listPanel = null;
        listPosition = null;
    }

    @Override
    public void positionChanged(PositionAPI listPosition) {
        this.listPosition = listPosition;
    }

    @Override
    public void renderBelow(float alphaMult) {
        if (listPosition != null) {
            BorderedPanel.draw(listPosition, alphaMult);
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (listPosition == null) {
            return;
        }
        for (InputEventAPI event : events) {
            if (event.isConsumed()) {
                continue;
            }
            boolean inside = Rects.contains(listPosition, event.getX(), event.getY());
            if (event.isMouseDownEvent() && !inside) {
                event.consume();
                close();
                return;
            }
            if ((event.isMouseDownEvent() || event.isMouseScrollEvent()) && inside) {
                event.consume();
            }
        }
    }
}
