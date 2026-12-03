package exiledsector.ui.decoration;

public record ShipPart(String slotId, String spritePath, float spriteWidth, float spriteHeight, float pivotX, float pivotY, float offsetX,
                       float offsetY, float angleDeg) {

    public static ShipPart core(String spritePath, float spriteWidth, float spriteHeight, float centerX, float centerY) {
        return new ShipPart(null, spritePath, spriteWidth, spriteHeight, pivotOr(centerX, spriteWidth), pivotOr(centerY, spriteHeight), 0f, 0f,
                0f);
    }

    public static ShipPart module(String slotId, String spritePath, float spriteWidth, float spriteHeight, float centerX, float centerY,
                                  float forwardOffset, float leftOffset, float angleDeg) {
        return new ShipPart(slotId, spritePath, spriteWidth, spriteHeight, pivotOr(centerX, spriteWidth), pivotOr(centerY, spriteHeight),
                -leftOffset, forwardOffset, angleDeg);
    }

    private static float pivotOr(float center, float spriteSize) {
        return Float.isNaN(center) ? spriteSize / 2f : center;
    }

    public boolean isCore() {
        return slotId == null;
    }
}
