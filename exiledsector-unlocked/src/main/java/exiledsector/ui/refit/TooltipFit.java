package exiledsector.ui.refit;

final class TooltipFit {

    static final float EXPANDABLE_FOOTER_HEIGHT = 28f;

    private TooltipFit() {
    }

    static float scrollRange(float boxHeight, float footerHeight, float screenHeight) {
        return Math.max(0f, boxHeight + footerHeight - screenHeight);
    }

    static float clampScroll(float scrollOffset, float boxHeight, float footerHeight, float screenHeight) {
        return Math.max(0f, Math.min(scrollOffset, scrollRange(boxHeight, footerHeight, screenHeight)));
    }

    static float bottom(float vanillaBottom, float boxHeight, float footerHeight, float screenHeight, float scrollOffset) {
        if (scrollRange(boxHeight, footerHeight, screenHeight) > 0f) {
            return screenHeight - boxHeight + clampScroll(scrollOffset, boxHeight, footerHeight, screenHeight);
        }
        float bottom = vanillaBottom;
        if (bottom + boxHeight + footerHeight > screenHeight) {
            bottom = screenHeight - boxHeight - footerHeight;
        }
        return Math.max(bottom, footerHeight);
    }
}
