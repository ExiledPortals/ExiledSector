package exiledsector.ui;

import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ui.util.ClickSwallow;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.Rects;

import java.util.List;
import java.util.function.BooleanSupplier;

public final class ShipCardClickTarget extends BaseCustomUIPanelPlugin {

    private static final float BORDER_WIDTH = 1.5f;
    private static final float HOVER_BORDER_WIDTH = 2f;
    private static final float GLOW_WIDTH = 14f;
    private static final float SELECTED_GLOW_ALPHA = 0.5f;
    private static final float HOVER_GLOW_ALPHA = 0.3f;
    private static final float HOVER_BORDER_ALPHA = 0.8f;

    private final Runnable clicked;
    private final BooleanSupplier live;
    private final boolean selected;
    private PositionAPI visibleArea;
    private PositionAPI targetPosition;
    private boolean hovered;
    private final ClickSwallow clickSwallow = new ClickSwallow();
    private ShipCardTooltip tooltip = ShipCardTooltip.NONE;
    private BooleanSupplier tooltipAllowed = () -> false;
    private boolean tooltipDismissed;

    /*
     * @sps ship-card-click-target.constructor
     * @what Configure a ship card's interaction and selection state.
     * @params clicked - Action to run on a live left-button press inside the card.
     * @params live - Predicate controlling whether the card responds to presses and shows hover feedback.
     * @params selected - Whether to draw the card with selection highlighting.
     * @sideEffects Stores the callbacks and selection flag without invoking either callback.
     */
    public ShipCardClickTarget(Runnable clicked, BooleanSupplier live, boolean selected) {
        this.clicked = clicked;
        this.live = live;
        this.selected = selected;
    }

    public void clipTo(PositionAPI visibleArea) {
        this.visibleArea = visibleArea;
    }

    void showTooltip(ShipCardTooltip tooltip, BooleanSupplier tooltipAllowed) {
        this.tooltip = tooltip;
        this.tooltipAllowed = tooltipAllowed;
    }

    void hideTooltip() {
        tooltip.hide();
    }

    @Override
    public void positionChanged(PositionAPI targetPosition) {
        this.targetPosition = targetPosition;
    }

    @Override
    public void render(float alphaMult) {
        if (targetPosition == null) {
            return;
        }
        float x = targetPosition.getX();
        float y = targetPosition.getY();
        float width = targetPosition.getWidth();
        float height = targetPosition.getHeight();
        boolean showHover = hovered && live.getAsBoolean();
        if (selected) {
            GLDraw.innerGlow(x, y, width, height, GLOW_WIDTH, Misc.getBrightPlayerColor(), SELECTED_GLOW_ALPHA * alphaMult);
            GLDraw.strokeQuad(x, y, width, height, Misc.getBrightPlayerColor(), BORDER_WIDTH, alphaMult);
        } else if (showHover) {
            GLDraw.innerGlow(x, y, width, height, GLOW_WIDTH, Misc.getBasePlayerColor(), HOVER_GLOW_ALPHA * alphaMult);
        }
        if (showHover) {
            GLDraw.strokeQuad(x, y, width, height, Misc.getBasePlayerColor(), HOVER_BORDER_WIDTH, HOVER_BORDER_ALPHA * alphaMult);
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        if (targetPosition == null) {
            return;
        }
        for (InputEventAPI event : events) {
            if (event.isMouseScrollEvent()) {
                leave();
            }
            if (event.isLMBUpEvent()) {
                clickSwallow.released(event);
                continue;
            }
            if (event.isConsumed()) {
                continue;
            }
            boolean inside = contains(event.getX(), event.getY());
            if (event.isMouseMoveEvent() && inside) {
                hovered = true;
            } else if (event.isMouseMoveEvent()) {
                leave();
            } else if (inside && event.isLMBDownEvent() && live.getAsBoolean()) {
                clickSwallow.swallowNextRelease();
                tooltipDismissed = true;
                event.consume();
                clicked.run();
            }
        }
        syncTooltip();
    }

    private void leave() {
        hovered = false;
        tooltipDismissed = false;
    }

    private void syncTooltip() {
        if (hovered && !tooltipDismissed && tooltipAllowed.getAsBoolean()) {
            tooltip.show(targetPosition);
        } else {
            tooltip.hide();
        }
    }

    private boolean contains(float x, float y) {
        return Rects.contains(targetPosition, x, y) && (visibleArea == null || Rects.contains(visibleArea, x, y));
    }
}
