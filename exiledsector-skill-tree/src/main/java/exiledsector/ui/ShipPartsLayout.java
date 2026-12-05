package exiledsector.ui;

import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.ui.decoration.ShipPart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ShipPartsLayout {

    record Boxes(ScreenRect collapsed, ScreenRect expanded) {

        static final Boxes NONE = new Boxes(ScreenRect.NONE, ScreenRect.NONE);
    }

    static final int NO_PART = -1;
    static final float EXPLODE_GAP = 24f;
    static final float COLLAPSED_MAX_SCALE = 1f;
    static final float EXPANDED_MAX_SCALE = 1.25f;
    static final float COLLAPSED_MAX_WIDTH = 200f;
    static final float COLLAPSED_MAX_HEIGHT = 120f;
    static final float EXPANDED_MAX_WIDTH = 820f;
    static final float EXPANDED_MAX_HEIGHT = 560f;
    static final float EXPANDED_HEIGHT_SHARE = 0.55f;
    static final float MIN_GAP_WIDTH = 64f;
    private static final float MIN_DIRECTION_LENGTH = 1f;
    private static final float AXIS_EPSILON = 1e-4f;
    private static final int MAX_PUSHES = 32;

    private final List<ShipPart> parts;
    private final int coreIndex;
    private final float[] boxLeft;
    private final float[] boxRight;
    private final float[] boxBottom;
    private final float[] boxTop;
    private final float[] angleCos;
    private final float[] angleSin;
    private final float[] explodeX;
    private final float[] explodeY;
    private final float[] pivotScreenX;
    private final float[] pivotScreenY;
    private float placedScale;
    private float placedShare;
    private float originX;
    private float originY;
    private ScreenRect placedBounds = ScreenRect.NONE;

    ShipPartsLayout(List<ShipPart> parts) {
        this.parts = List.copyOf(parts);
        int partCount = this.parts.size();
        boxLeft = new float[partCount];
        boxRight = new float[partCount];
        boxBottom = new float[partCount];
        boxTop = new float[partCount];
        angleCos = new float[partCount];
        angleSin = new float[partCount];
        explodeX = new float[partCount];
        explodeY = new float[partCount];
        pivotScreenX = new float[partCount];
        pivotScreenY = new float[partCount];
        int core = NO_PART;
        for (int index = 0; index < partCount; index++) {
            measure(index);
            if (core == NO_PART && this.parts.get(index).isCore()) {
                core = index;
            }
        }
        coreIndex = core;
        explode();
    }

    static Boxes boxes(ScreenRect canvas, float gapLeft, float gapRight) {
        float canvasCentre = canvas.centreX();
        float halfSpan = Math.min(canvasCentre - gapLeft, gapRight - canvasCentre);
        float centreX = canvasCentre;
        float span = halfSpan * 2f;
        if (span < MIN_GAP_WIDTH) {
            centreX = (gapLeft + gapRight) / 2f;
            span = gapRight - gapLeft;
        }
        if (span < MIN_GAP_WIDTH) {
            return Boxes.NONE;
        }
        float bottom = canvas.bottom() + ChromeMetrics.EDGE_MARGIN;
        float collapsedWidth = Math.min(COLLAPSED_MAX_WIDTH, span);
        float expandedWidth = Math.min(EXPANDED_MAX_WIDTH, span);
        float expandedHeight = Math.max(COLLAPSED_MAX_HEIGHT, Math.min(EXPANDED_MAX_HEIGHT, canvas.height() * EXPANDED_HEIGHT_SHARE));
        return new Boxes(new ScreenRect(centreX - collapsedWidth / 2f, bottom, collapsedWidth, COLLAPSED_MAX_HEIGHT),
                new ScreenRect(centreX - expandedWidth / 2f, bottom, expandedWidth, expandedHeight));
    }

    List<ShipPart> parts() {
        return parts;
    }

    int coreIndex() {
        return coreIndex;
    }

    int indexOfSlot(String slotId) {
        if (slotId == null) {
            return coreIndex;
        }
        for (int index = 0; index < parts.size(); index++) {
            if (slotId.equals(parts.get(index).slotId())) {
                return index;
            }
        }
        return NO_PART;
    }

    float explodeX(int part) {
        return explodeX[part];
    }

    float explodeY(int part) {
        return explodeY[part];
    }

    private void measure(int index) {
        ShipPart part = parts.get(index);
        double angleRad = Math.toRadians(part.angleDeg());
        float cos = (float) Math.cos(angleRad);
        float sin = (float) Math.sin(angleRad);
        angleCos[index] = cos;
        angleSin[index] = sin;
        float left = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = Float.MAX_VALUE;
        float top = -Float.MAX_VALUE;
        for (float imageX : new float[]{0f, part.spriteWidth()}) {
            for (float imageY : new float[]{0f, part.spriteHeight()}) {
                float localX = imageX - part.pivotX();
                float localY = imageY - part.pivotY();
                float x = part.offsetX() + localX * cos - localY * sin;
                float y = part.offsetY() + localX * sin + localY * cos;
                left = Math.min(left, x);
                right = Math.max(right, x);
                bottom = Math.min(bottom, y);
                top = Math.max(top, y);
            }
        }
        boxLeft[index] = left;
        boxRight[index] = right;
        boxBottom[index] = bottom;
        boxTop[index] = top;
    }

    private void explode() {
        if (coreIndex == NO_PART) {
            return;
        }
        List<Integer> modules = new ArrayList<>();
        for (int index = 0; index < parts.size(); index++) {
            if (index != coreIndex) {
                modules.add(index);
            }
        }
        modules.sort(Comparator.comparingDouble(index -> Math.hypot(parts.get(index).offsetX(), parts.get(index).offsetY())));
        List<Integer> placed = new ArrayList<>();
        placed.add(coreIndex);
        for (int module : modules) {
            float[] direction = direction(module);
            float push = 0f;
            for (int attempt = 0; attempt < MAX_PUSHES; attempt++) {
                float needed = push;
                for (int obstacle : placed) {
                    if (overlaps(module, direction[0] * push, direction[1] * push, obstacle)) {
                        needed = Math.max(needed, separation(module, direction, obstacle));
                    }
                }
                if (needed <= push) {
                    break;
                }
                push = needed;
            }
            explodeX[module] = direction[0] * push;
            explodeY[module] = direction[1] * push;
            placed.add(module);
        }
    }

    private float[] direction(int module) {
        ShipPart part = parts.get(module);
        float directionX = part.offsetX();
        float directionY = part.offsetY();
        float length = (float) Math.hypot(directionX, directionY);
        if (length < MIN_DIRECTION_LENGTH) {
            directionX = (boxLeft[module] + boxRight[module] - boxLeft[coreIndex] - boxRight[coreIndex]) / 2f;
            directionY = (boxBottom[module] + boxTop[module] - boxBottom[coreIndex] - boxTop[coreIndex]) / 2f;
            length = (float) Math.hypot(directionX, directionY);
        }
        if (length < MIN_DIRECTION_LENGTH) {
            directionX = -angleSin[module];
            directionY = angleCos[module];
            length = 1f;
        }
        return new float[]{directionX / length, directionY / length};
    }

    private boolean overlaps(int module, float shiftX, float shiftY, int obstacle) {
        return boxLeft[module] + shiftX < boxRight[obstacle] + explodeX[obstacle] + EXPLODE_GAP
                && boxRight[module] + shiftX > boxLeft[obstacle] + explodeX[obstacle] - EXPLODE_GAP
                && boxBottom[module] + shiftY < boxTop[obstacle] + explodeY[obstacle] + EXPLODE_GAP
                && boxTop[module] + shiftY > boxBottom[obstacle] + explodeY[obstacle] - EXPLODE_GAP;
    }

    private float separation(int module, float[] direction, int obstacle) {
        float alongX = axisSeparation(direction[0], boxLeft[module], boxRight[module], boxLeft[obstacle] + explodeX[obstacle],
                boxRight[obstacle] + explodeX[obstacle]);
        float alongY = axisSeparation(direction[1], boxBottom[module], boxTop[module], boxBottom[obstacle] + explodeY[obstacle],
                boxTop[obstacle] + explodeY[obstacle]);
        return Math.min(alongX, alongY);
    }

    private static float axisSeparation(float direction, float moduleMin, float moduleMax, float obstacleMin, float obstacleMax) {
        if (direction > AXIS_EPSILON) {
            return (obstacleMax + EXPLODE_GAP - moduleMin) / direction;
        }
        if (direction < -AXIS_EPSILON) {
            return (obstacleMin - EXPLODE_GAP - moduleMax) / direction;
        }
        return Float.MAX_VALUE;
    }

    void place(Boxes boxes, float explodeShare) {
        if (parts.isEmpty() || boxes.collapsed().isEmpty()) {
            placedScale = 0f;
            placedBounds = ScreenRect.NONE;
            return;
        }
        float collapsedScale = fitScale(boxes.collapsed(), 0f, COLLAPSED_MAX_SCALE);
        float expandedScale = Math.max(collapsedScale, fitScale(boxes.expanded(), 1f, EXPANDED_MAX_SCALE));
        float scale = Fade.lerp(collapsedScale, expandedScale, explodeShare);
        float left = boundsLeft(explodeShare);
        float right = boundsRight(explodeShare);
        float bottom = boundsBottom(explodeShare);
        float top = boundsTop(explodeShare);
        float centreX = Fade.lerp(boxes.collapsed().centreX(), boxes.expanded().centreX(), explodeShare);
        float floor = Fade.lerp(boxes.collapsed().bottom(), boxes.expanded().bottom(), explodeShare);
        placedScale = scale;
        placedShare = explodeShare;
        originX = centreX - (left + right) / 2f * scale;
        originY = floor - bottom * scale;
        for (int index = 0; index < parts.size(); index++) {
            ShipPart part = parts.get(index);
            pivotScreenX[index] = originX + (part.offsetX() + explodeX[index] * explodeShare) * scale;
            pivotScreenY[index] = originY + (part.offsetY() + explodeY[index] * explodeShare) * scale;
        }
        placedBounds = new ScreenRect(originX + left * scale, originY + bottom * scale, (right - left) * scale, (top - bottom) * scale);
    }

    private float fitScale(ScreenRect box, float explodeShare, float maxScale) {
        float width = boundsRight(explodeShare) - boundsLeft(explodeShare);
        float height = boundsTop(explodeShare) - boundsBottom(explodeShare);
        if (box.isEmpty() || width <= 0f || height <= 0f) {
            return 0f;
        }
        return Math.min(maxScale, Math.min(box.width() / width, box.height() / height));
    }

    private float boundsLeft(float explodeShare) {
        float left = Float.MAX_VALUE;
        for (int index = 0; index < parts.size(); index++) {
            left = Math.min(left, boxLeft[index] + explodeX[index] * explodeShare);
        }
        return left;
    }

    private float boundsRight(float explodeShare) {
        float right = -Float.MAX_VALUE;
        for (int index = 0; index < parts.size(); index++) {
            right = Math.max(right, boxRight[index] + explodeX[index] * explodeShare);
        }
        return right;
    }

    private float boundsBottom(float explodeShare) {
        float bottom = Float.MAX_VALUE;
        for (int index = 0; index < parts.size(); index++) {
            bottom = Math.min(bottom, boxBottom[index] + explodeY[index] * explodeShare);
        }
        return bottom;
    }

    private float boundsTop(float explodeShare) {
        float top = -Float.MAX_VALUE;
        for (int index = 0; index < parts.size(); index++) {
            top = Math.max(top, boxTop[index] + explodeY[index] * explodeShare);
        }
        return top;
    }

    ScreenRect bounds() {
        return placedBounds;
    }

    float scale() {
        return placedScale;
    }

    float pivotScreenX(int part) {
        return pivotScreenX[part];
    }

    float pivotScreenY(int part) {
        return pivotScreenY[part];
    }

    float partTop(int part) {
        return originY + (boxTop[part] + explodeY[part] * placedShare) * placedScale;
    }

    float partCentreX(int part) {
        return originX + ((boxLeft[part] + boxRight[part]) / 2f + explodeX[part] * placedShare) * placedScale;
    }

    int partAt(float x, float y) {
        if (placedScale <= 0f) {
            return NO_PART;
        }
        for (int index = parts.size() - 1; index >= 0; index--) {
            if (partContains(index, x, y)) {
                return index;
            }
        }
        return NO_PART;
    }

    private boolean partContains(int index, float x, float y) {
        ShipPart part = parts.get(index);
        float offsetX = x - pivotScreenX[index];
        float offsetY = y - pivotScreenY[index];
        float imageX = (offsetX * angleCos[index] + offsetY * angleSin[index]) / placedScale + part.pivotX();
        float imageY = (-offsetX * angleSin[index] + offsetY * angleCos[index]) / placedScale + part.pivotY();
        return imageX >= 0f && imageX <= part.spriteWidth() && imageY >= 0f && imageY <= part.spriteHeight();
    }
}
