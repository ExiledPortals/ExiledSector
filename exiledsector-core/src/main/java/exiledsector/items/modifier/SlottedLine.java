package exiledsector.items.modifier;

import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;

import java.util.List;

public record SlottedLine(StyledText text, boolean caption, StyledText captionTags, String detailTitle,
                          List<StyledText> details) {

    public SlottedLine(StyledText text) {
        this(text, null, List.of());
    }

    public SlottedLine(StyledText text, String detailTitle, List<StyledText> details) {
        this(text, false, null, detailTitle, details);
    }

    public static SlottedLine caption(StyledText labels, StyledText tags) {
        return new SlottedLine(labels, true, tags, null, List.of());
    }

    public boolean hasDetails() {
        return !details.isEmpty();
    }

    public StyledText inlineText() {
        if (captionTags == null) {
            return text;
        }
        if (text.isEmpty()) {
            return captionTags;
        }
        return Translation.msg("item.tooltip.captionLine").arg("labels", text).arg("tags", captionTags).styled();
    }
}
