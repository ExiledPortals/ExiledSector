package exiledsector.ui;

import com.fs.starfarer.api.ui.PositionAPI;
import exiledsector.ui.util.Rects;

public record ScreenRect(float left, float bottom, float width, float height) {

    public static final ScreenRect NONE = new ScreenRect(0f, 0f, 0f, 0f);

    public static ScreenRect of(PositionAPI position) {
        return new ScreenRect(position.getX(), position.getY(), position.getWidth(), position.getHeight());
    }

    public static ScreenRect centeredIn(PositionAPI hostPosition, float boxWidth, float boxHeight) {
        return centeredIn(hostPosition.getX(), hostPosition.getY(), hostPosition.getWidth(), hostPosition.getHeight(), boxWidth, boxHeight);
    }

    public static ScreenRect centeredIn(float hostLeft, float hostBottom, float hostWidth, float hostHeight, float boxWidth, float boxHeight) {
        return new ScreenRect(hostLeft + (hostWidth - boxWidth) / 2f, hostBottom + (hostHeight - boxHeight) / 2f, boxWidth, boxHeight);
    }

    public boolean contains(float x, float y) {
        return width > 0f && height > 0f && Rects.contains(left, bottom, width, height, x, y);
    }

    public boolean isEmpty() {
        return width <= 0f || height <= 0f;
    }

    public float right() {
        return left + width;
    }

    public float top() {
        return bottom + height;
    }

    public float centreX() {
        return left + width / 2f;
    }

    public float centreY() {
        return bottom + height / 2f;
    }

    public ScreenRect inflated(float margin) {
        return new ScreenRect(left - margin, bottom - margin, width + margin * 2f, height + margin * 2f);
    }

    public boolean overlaps(ScreenRect other) {
        return !isEmpty() && !other.isEmpty() && left < other.right() && other.left < right() && bottom < other.top() && other.bottom < top();
    }

    public ScreenRect union(ScreenRect other) {
        if (other == null || other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        float unionLeft = Math.min(left, other.left);
        float unionBottom = Math.min(bottom, other.bottom);
        return new ScreenRect(unionLeft, unionBottom, Math.max(right(), other.right()) - unionLeft, Math.max(top(), other.top()) - unionBottom);
    }
}
