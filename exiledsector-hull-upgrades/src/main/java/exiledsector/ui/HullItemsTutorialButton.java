package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.ui.refit.RefitScreenLayout;
import exiledsector.ui.socket.ItemHoverTooltip;

final class HullItemsTutorialButton {

    private static final float FRAME_MARGIN = 10f;
    private static final float TOOLTIP_WIDTH = 340f;
    private static final float TOOLTIP_PAD = 10f;
    private static final float TOOLTIP_GAP = 4f;

    private final CanvasButton button = new CanvasButton(Translation.text("ui.tutorial.replayButton"));
    private final CustomPanelAPI hostPanel;
    private final ItemHoverTooltip tooltip;
    private CustomPanelAPI tooltipAnchor;

    HullItemsTutorialButton(CustomPanelAPI hostPanel) {
        this.hostPanel = hostPanel;
        this.tooltip = new ItemHoverTooltip(hostPanel);
    }

    void advance(RefitScreenLayout layout, boolean shown, boolean enabled, float mouseX, float mouseY) {
        if (!shown) {
            button.hide();
            hideTooltip();
            return;
        }
        float buttonSize = ChromeMetrics.CONTROL_HEIGHT;
        button.place(layout.frameX() + layout.frameWidth() - FRAME_MARGIN - buttonSize, layout.frameTop() - FRAME_MARGIN - buttonSize, buttonSize,
                buttonSize);
        button.setEnabled(enabled);
        if (enabled && button.contains(mouseX, mouseY)) {
            showTooltip();
        } else {
            hideTooltip();
        }
    }

    boolean isClickable(float x, float y) {
        return button.isClickable(x, y);
    }

    ScreenRect bounds() {
        return button.bounds();
    }

    void render(float mouseX, float mouseY, float alphaMult) {
        button.render(mouseX, mouseY, alphaMult);
    }

    void dispose() {
        hideTooltip();
    }

    private void showTooltip() {
        if (tooltip.isShowing(this)) {
            return;
        }
        ScreenRect bounds = button.bounds();
        PositionAPI hostPosition = hostPanel.getPosition();
        tooltipAnchor = Global.getSettings().createCustom(bounds.width(), bounds.height(), null);
        hostPanel.addComponent(tooltipAnchor).inTL(bounds.left() - hostPosition.getX(),
                hostPosition.getY() + hostPosition.getHeight() - bounds.bottom() - bounds.height());
        tooltip.show(this, TOOLTIP_WIDTH, (element, expanded) -> {
            TooltipTextSize.applyNameFont(element);
            VanillaText.plainPara(element, Translation.text("ui.tutorial.replayTitle"), 0f, Misc.getBasePlayerColor());
            TooltipTextSize.applyBodyFont(element);
            VanillaText.plainPara(element, Translation.text("ui.tutorial.hullItems.replayBody"), TOOLTIP_GAP, Misc.getGrayColor());
        }, tooltipAnchor.getPosition(), ItemHoverTooltip.Placement.BELOW, TOOLTIP_PAD);
    }

    private void hideTooltip() {
        tooltip.hideIfShowing(this);
        if (tooltipAnchor != null) {
            hostPanel.removeComponent(tooltipAnchor);
            tooltipAnchor = null;
        }
    }
}
