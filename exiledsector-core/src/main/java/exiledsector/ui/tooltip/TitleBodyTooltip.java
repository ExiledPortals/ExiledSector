package exiledsector.ui.tooltip;

import exiledsector.i18n.StyledText;
import exiledsector.ui.util.TextLabel;
import exiledsector.ui.SkillTreePanelStyle;

import java.util.List;

public final class TitleBodyTooltip {

    public static final float MAX_TEXT_HEIGHT = 800f;

    private final TooltipText tooltipText = SkillTreePanelStyle.tooltipText();
    private final TextLabel titleLabel = new TextLabel(tooltipText.title(), SkillTreePanelStyle.TOOLTIP_TITLE_COLOR);
    private final TextLabel bodyLabel = new TextLabel(tooltipText.body(), SkillTreePanelStyle.TOOLTIP_BODY_COLOR);

    public void write(String title, List<StyledText> bodyParagraphs) {
        titleLabel.setWrapped(title, tooltipText.maxTextWidth(), MAX_TEXT_HEIGHT);
        bodyLabel.setParagraphs(bodyParagraphs, tooltipText.maxTextWidth(), MAX_TEXT_HEIGHT, SkillTreePanelStyle::standardHighlightColor);
    }

    public void draw(SkillTreePanelStyle style, float mouseX, float mouseY, float alphaMult) {
        style.drawTitleBodyTooltip(titleLabel, bodyLabel, mouseX, mouseY, alphaMult);
    }
}
