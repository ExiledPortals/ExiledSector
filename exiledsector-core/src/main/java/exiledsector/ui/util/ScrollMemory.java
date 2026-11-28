package exiledsector.ui.util;

import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;

public final class ScrollMemory {

    private ScrollMemory() {
    }

    public static float offsetOf(TooltipMakerAPI element) {
        if (element == null || element.getExternalScroller() == null) {
            return 0f;
        }
        return element.getExternalScroller().getYOffset();
    }

    public static void restore(TooltipMakerAPI element, float offset, float viewHeight) {
        ScrollPanelAPI scroller = offset > 0f ? element.getExternalScroller() : null;
        if (scroller != null) {
            scroller.setYOffset(clamped(element, offset, viewHeight));
        }
    }

    public static void restore(TooltipMakerAPI element, float offset) {
        ScrollPanelAPI scroller = offset > 0f ? element.getExternalScroller() : null;
        if (scroller != null) {
            scroller.setYOffset(clamped(element, offset, scroller.getPosition().getHeight()));
        }
    }

    private static float clamped(TooltipMakerAPI element, float offset, float viewHeight) {
        return Math.min(offset, Math.max(0f, element.getHeightSoFar() - viewHeight));
    }
}
