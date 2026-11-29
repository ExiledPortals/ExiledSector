package exiledsector.ui.hyperspace;

import exiledsector.ui.ScreenRect;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.UiFonts;
import exiledsector.ui.util.BorderedPanel;
import exiledsector.ui.util.TextFont;
import exiledsector.ui.util.TextLabel;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class HyperspaceLabels {

    private static final TextFont FONT = UiFonts.TITLE;
    public static final float FONT_SIZE = FONT.size();
    private static final float PADDING_X = 16f;
    private static final float PADDING_Y = 8f;
    private static final float GAP = 6f;
    private static final float MIN_ANCHOR_HIT_RADIUS = 18f;
    public static final float LABEL_SPACE = FONT_SIZE + PADDING_Y * 2f + GAP;
    private static final Color TEXT_COLOR = SkillTreePanelStyle.TOOLTIP_TITLE_COLOR;
    private static final Color HOVER_COLOR = SkillTreePanelStyle.GLOW_COLOR;

    private final Map<String, TextLabel> volumeTexts = new HashMap<>();
    private final Function<String, String> volumeLabel;

    public HyperspaceLabels(Function<String, String> volumeLabel) {
        this.volumeLabel = volumeLabel;
    }

    public void render(TreeViewport viewport, List<HyperspaceAnchor> anchors, float mapStarRadius, float mapAmount, HyperspaceAnchor hovered,
                float alphaMult) {
        if (alphaMult <= 0f) {
            return;
        }
        for (HyperspaceAnchor anchor : anchors) {
            TextLabel labelText = text(anchor);
            ScreenRect labelBox = box(viewport, anchor, mapStarRadius, mapAmount, labelText.width());
            BorderedPanel.draw(labelBox, alphaMult);
            labelText.setColor(anchor.equals(hovered) ? HOVER_COLOR : TEXT_COLOR).setAlpha(alphaMult);
            labelText.draw(labelBox.left() + PADDING_X, labelBox.bottom() + labelBox.height() - PADDING_Y);
        }
    }

    public HyperspaceAnchor anchorAt(TreeViewport viewport, List<HyperspaceAnchor> anchors, float mapStarRadius, float mapAmount, float x, float y) {
        for (int i = anchors.size() - 1; i >= 0; i--) {
            HyperspaceAnchor anchor = anchors.get(i);
            if (box(viewport, anchor, mapStarRadius, mapAmount, text(anchor).width()).contains(x, y)) {
                return anchor;
            }
            float dx = x - viewport.screenX(anchor.x());
            float dy = y - viewport.screenY(anchor.y());
            float hitRadius = Math.max(MIN_ANCHOR_HIT_RADIUS, anchor.displayRadius(mapStarRadius, mapAmount) * viewport.zoom());
            if (dx * dx + dy * dy <= hitRadius * hitRadius) {
                return anchor;
            }
        }
        return null;
    }

    public ScreenRect anchorBounds(TreeViewport viewport, HyperspaceAnchor anchor, float mapStarRadius, float mapAmount) {
        float centreX = viewport.screenX(anchor.x());
        float centreY = viewport.screenY(anchor.y());
        float starRadius = Math.max(MIN_ANCHOR_HIT_RADIUS, anchor.displayRadius(mapStarRadius, mapAmount) * viewport.zoom());
        ScreenRect star = new ScreenRect(centreX - starRadius, centreY - starRadius, starRadius * 2f, starRadius * 2f);
        return star.union(box(viewport, anchor, mapStarRadius, mapAmount, text(anchor).width()));
    }

    private TextLabel text(HyperspaceAnchor anchor) {
        return volumeTexts.computeIfAbsent(anchor.volume(),
                volume -> new TextLabel(FONT, TEXT_COLOR).set(volumeLabel.apply(volume)));
    }

    private static ScreenRect box(TreeViewport viewport, HyperspaceAnchor anchor, float mapStarRadius, float mapAmount, float textWidth) {
        float labelWidth = textWidth + PADDING_X * 2f;
        float labelHeight = FONT_SIZE + PADDING_Y * 2f;
        float anchorTop = viewport.screenY(anchor.y()) + anchor.displayRadius(mapStarRadius, mapAmount) * HyperspaceCamera.ANCHOR_REACH * viewport.zoom();
        return new ScreenRect(viewport.screenX(anchor.x()) - labelWidth / 2f, anchorTop + GAP, labelWidth, labelHeight);
    }
}
