package exiledsector.ui.atlas;

import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.ui.ChromeMetrics;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.TextLabel;
import exiledsector.ui.util.UiClip;

import java.awt.Color;

public final class AtlasOverlayFrame {

    private static final float PANEL_MARGIN = AtlasScreen.PANEL_MARGIN;
    private static final float BORDER_INSET = AtlasScreen.BORDER_INSET;
    private static final float CHROME_PAD = AtlasScreen.CHROME_PAD;
    private static final float BACKDROP_ALPHA = AtlasScreen.BACKDROP_ALPHA;

    private PositionAPI panelPosition;

    public static ButtonAPI addTopRightButton(CustomPanelAPI panel, String buttonText, Object buttonId, float buttonWidth) {
        return addTopRightButton(panel, buttonText, buttonId, buttonWidth, 0f);
    }

    public static ButtonAPI addTopRightButton(CustomPanelAPI panel, String buttonText, Object buttonId, float buttonWidth, float rightOffset) {
        TooltipMakerAPI element = panel.createUIElement(buttonWidth, ChromeMetrics.CONTROL_HEIGHT, false);
        ButtonAPI button = element.addButton(buttonText, buttonId, buttonWidth, ChromeMetrics.CONTROL_HEIGHT, 0f);
        panel.addUIElement(element).inTL(panel.getPosition().getWidth() - PANEL_MARGIN - CHROME_PAD - rightOffset - buttonWidth, PANEL_MARGIN + CHROME_PAD);
        return button;
    }

    public void place(PositionAPI position) {
        panelPosition = position;
    }

    public float innerLeft() {
        return panelPosition.getX() + PANEL_MARGIN;
    }

    float innerBottom() {
        return panelPosition.getY() + PANEL_MARGIN;
    }

    public float innerWidth() {
        return panelPosition.getWidth() - PANEL_MARGIN * 2f;
    }

    float innerHeight() {
        return panelPosition.getHeight() - PANEL_MARGIN * 2f;
    }

    float contentLeft() {
        return innerLeft() + BORDER_INSET;
    }

    float contentWidth() {
        return innerWidth() - BORDER_INSET * 2f;
    }

    public float chromeLeft() {
        return innerLeft() + CHROME_PAD;
    }

    public float chromeRight() {
        return innerLeft() + innerWidth() - CHROME_PAD;
    }

    public float chromeBottom() {
        return innerBottom() + CHROME_PAD;
    }

    public float chromeTop() {
        return innerBottom() + innerHeight() - CHROME_PAD;
    }

    public void drawBackdrop(float alpha, boolean withMargin) {
        if (withMargin) {
            GLDraw.fillQuad(panelPosition, Color.BLACK, BACKDROP_ALPHA * alpha);
        }
        fillInner(Color.BLACK, alpha);
        BorderedPanel.draw(innerLeft(), innerBottom(), innerWidth(), innerHeight(), alpha);
    }

    void fillInner(Color fillColour, float alpha) {
        GLDraw.fillQuad(innerLeft(), innerBottom(), innerWidth(), innerHeight(), fillColour, alpha);
    }

    public GlScope clipContent() {
        return UiClip.clipUi(contentLeft(), innerBottom(), contentWidth(), innerHeight());
    }
}
