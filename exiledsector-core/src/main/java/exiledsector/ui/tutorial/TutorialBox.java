package exiledsector.ui.tutorial;

import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.ui.CanvasButton;
import exiledsector.ui.ChromeMetrics;
import exiledsector.ui.ScreenRect;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.UiFonts;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.HoloFrame;
import exiledsector.ui.util.TextLabel;
import org.lazywizard.lazylib.ui.LazyFont;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.List;

final class TutorialBox {

    enum Press {
        NONE,
        NEXT,
        SKIP
    }

    static final float BOX_WIDTH = 460f;
    static final float PADDING = 16f;
    static final float WINDOW_GAP = 28f;
    static final float MAX_ARROW_LENGTH = 90f;
    private static final float TITLE_GAP = 10f;
    private static final float BUTTON_GAP = 16f;
    private static final float MAX_BODY_HEIGHT = 520f;
    private static final float ARROW_HEAD = 10f;
    private static final float ARROW_LINE_WIDTH = 2f;

    private final HoloFrame frame = new HoloFrame(HoloFrame.Look.PANEL);
    private final TextLabel titleLabel = new TextLabel(SkillTreePanelStyle.tooltipText().title(), SkillTreePanelStyle.TOOLTIP_TITLE_COLOR);
    private final TextLabel bodyLabel = new TextLabel(SkillTreePanelStyle.tooltipText().body(), SkillTreePanelStyle.TOOLTIP_BODY_COLOR);
    private final TextLabel counterLabel = new TextLabel(UiFonts.HINT, SkillTreePanelStyle.TOOLTIP_BODY_COLOR, LazyFont.TextAnchor.TOP_RIGHT);
    private final CanvasButton skipButton = new CanvasButton("");
    private final CanvasButton nextButton = new CanvasButton("");
    private ScreenRect boxBounds = ScreenRect.NONE;
    private ScreenRect pointedWindow = ScreenRect.NONE;

    void show(TutorialStep step, int stepNumber, int stepCount) {
        String title = I18n.forGameText(() -> step.title().get());
        List<StyledText> paragraphs = I18n.forGameText(() -> step.paragraphs().get());
        titleLabel.set(title);
        bodyLabel.setParagraphs(paragraphs, BOX_WIDTH - PADDING * 2f, MAX_BODY_HEIGHT, SkillTreePanelStyle::standardHighlightColor);
        counterLabel.set(I18n.forGameText(() -> Translation.msg("ui.tutorial.counter").arg("current", stepNumber).arg("total", stepCount).text()));
        skipButton.setLabel(Translation.gameText("ui.tutorial.skip"));
        nextButton.setLabel(Translation.gameText(stepNumber == stepCount ? "ui.tutorial.finish" : "ui.tutorial.next"));
        frame.open();
        boxBounds = ScreenRect.NONE;
    }

    void hide() {
        frame.close();
        skipButton.hide();
        nextButton.hide();
        boxBounds = ScreenRect.NONE;
    }

    boolean advance(float amount) {
        return frame.advance(amount);
    }

    boolean isPlaced() {
        return !boxBounds.isEmpty();
    }

    void place(ScreenRect host, ScreenRect window) {
        float boxHeight = boxHeight();
        boxBounds = placement(host, window, BOX_WIDTH, boxHeight);
        pointedWindow = window == null ? ScreenRect.NONE : window;
        float buttonBottom = boxBounds.bottom() + PADDING;
        float skipWidth = Math.max(ChromeMetrics.MIN_BUTTON_WIDTH, skipButton.preferredWidth());
        float nextWidth = Math.max(ChromeMetrics.MIN_BUTTON_WIDTH, nextButton.preferredWidth());
        skipButton.place(boxBounds.left() + PADDING, buttonBottom, skipWidth, ChromeMetrics.CONTROL_HEIGHT);
        nextButton.place(boxBounds.right() - PADDING - nextWidth, buttonBottom, nextWidth, ChromeMetrics.CONTROL_HEIGHT);
    }

    private float boxHeight() {
        return PADDING + titleLabel.height() + TITLE_GAP + bodyLabel.height() + BUTTON_GAP + ChromeMetrics.CONTROL_HEIGHT + PADDING;
    }

    static ScreenRect placement(ScreenRect host, ScreenRect window, float boxWidth, float boxHeight) {
        ScreenRect centred = ScreenRect.centeredIn(host.left(), host.bottom(), host.width(), host.height(), boxWidth, boxHeight);
        if (window == null || window.isEmpty()) {
            return centred;
        }
        float besideBottom = clamp(window.centreY() - boxHeight / 2f, host.bottom() + ChromeMetrics.EDGE_MARGIN,
                host.top() - ChromeMetrics.EDGE_MARGIN - boxHeight);
        float stackedLeft = clamp(window.centreX() - boxWidth / 2f, host.left() + ChromeMetrics.EDGE_MARGIN,
                host.right() - ChromeMetrics.EDGE_MARGIN - boxWidth);
        ScreenRect[] candidates = {
                new ScreenRect(window.right() + WINDOW_GAP, besideBottom, boxWidth, boxHeight),
                new ScreenRect(window.left() - WINDOW_GAP - boxWidth, besideBottom, boxWidth, boxHeight),
                new ScreenRect(stackedLeft, window.bottom() - WINDOW_GAP - boxHeight, boxWidth, boxHeight),
                new ScreenRect(stackedLeft, window.top() + WINDOW_GAP, boxWidth, boxHeight)
        };
        ScreenRect inner = host.inflated(-ChromeMetrics.EDGE_MARGIN);
        for (ScreenRect candidate : candidates) {
            if (fitsInside(inner, candidate) && !candidate.overlaps(window)) {
                return candidate;
            }
        }
        return centred;
    }

    private static boolean fitsInside(ScreenRect outer, ScreenRect candidate) {
        return candidate.left() >= outer.left() && candidate.right() <= outer.right() && candidate.bottom() >= outer.bottom()
                && candidate.top() <= outer.top();
    }

    private static float clamp(float value, float min, float max) {
        return max < min ? min : Math.max(min, Math.min(max, value));
    }

    boolean contains(float x, float y) {
        return frame.isVisible() && boxBounds.contains(x, y);
    }

    ScreenRect nextBounds() {
        return frame.isVisible() ? nextButton.bounds() : ScreenRect.NONE;
    }

    ScreenRect skipBounds() {
        return frame.isVisible() ? skipButton.bounds() : ScreenRect.NONE;
    }

    Press pressAt(float x, float y) {
        if (nextButton.isClickable(x, y)) {
            return Press.NEXT;
        }
        if (skipButton.isClickable(x, y)) {
            return Press.SKIP;
        }
        return Press.NONE;
    }

    void render(float mouseX, float mouseY, float alphaMult) {
        if (boxBounds.isEmpty() || !frame.isVisible()) {
            return;
        }
        Color accent = Misc.getBasePlayerColor();
        renderArrow(accent, alphaMult * frame.contentAlpha());
        frame.render(boxBounds.left(), boxBounds.bottom(), boxBounds.width(), boxBounds.height(), accent, alphaMult,
                (left, bottom, width, height, contentAlpha) -> renderContent(left, bottom + height, width, mouseX, mouseY, contentAlpha));
    }

    private void renderContent(float left, float top, float width, float mouseX, float mouseY, float contentAlpha) {
        float textTop = top - PADDING;
        SkillTreePanelStyle.drawTooltipTitle(titleLabel, left + PADDING, textTop, contentAlpha);
        counterLabel.setColor(Misc.getGrayColor()).setAlpha(contentAlpha).draw(left + width - PADDING, textTop);
        bodyLabel.setAlpha(contentAlpha).draw(left + PADDING, textTop - titleLabel.height() - TITLE_GAP);
        skipButton.render(mouseX, mouseY, contentAlpha);
        nextButton.render(mouseX, mouseY, contentAlpha);
    }

    private void renderArrow(Color accent, float alpha) {
        if (pointedWindow.isEmpty() || alpha <= 0f || boxBounds.overlaps(pointedWindow.inflated(SpotlightDim.FEATHER))) {
            return;
        }
        float startX = clamp(pointedWindow.centreX(), boxBounds.left(), boxBounds.right());
        float startY = clamp(pointedWindow.centreY(), boxBounds.bottom(), boxBounds.top());
        float endX = clamp(startX, pointedWindow.left(), pointedWindow.right());
        float endY = clamp(startY, pointedWindow.bottom(), pointedWindow.top());
        float deltaX = endX - startX;
        float deltaY = endY - startY;
        float length = (float) Math.hypot(deltaX, deltaY);
        if (length < ARROW_HEAD * 2f) {
            return;
        }
        float travel = Math.min(length - 4f, MAX_ARROW_LENGTH);
        float directionX = deltaX / length;
        float directionY = deltaY / length;
        float tipX = startX + directionX * travel;
        float tipY = startY + directionY * travel;
        try (GlScope scope = GlScope.flat().lineWidth(ARROW_LINE_WIDTH)) {
            GLDraw.color(accent, alpha);
            GL11.glBegin(GL11.GL_LINES);
            GL11.glVertex2f(startX, startY);
            GL11.glVertex2f(tipX, tipY);
            GL11.glEnd();
            GL11.glBegin(GL11.GL_TRIANGLES);
            GL11.glVertex2f(tipX, tipY);
            GL11.glVertex2f(tipX - directionX * ARROW_HEAD - directionY * ARROW_HEAD * 0.6f, tipY - directionY * ARROW_HEAD + directionX * ARROW_HEAD * 0.6f);
            GL11.glVertex2f(tipX - directionX * ARROW_HEAD + directionY * ARROW_HEAD * 0.6f, tipY - directionY * ARROW_HEAD - directionX * ARROW_HEAD * 0.6f);
            GL11.glEnd();
        }
    }

    ScreenRect bounds() {
        return boxBounds;
    }
}
