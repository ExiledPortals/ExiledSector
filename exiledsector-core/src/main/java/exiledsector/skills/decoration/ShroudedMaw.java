package exiledsector.skills.decoration;

import exiledsector.skills.layout.TreeTags;

public class ShroudedMaw extends Decoration {

    private final float bodyLength;
    private final float rotationDegrees;

    public ShroudedMaw(String id, float x, float y, float bodyLength, float rotationDegrees, TreeTags tags) {
        super(id, x, y, tags);
        this.bodyLength = bodyLength;
        this.rotationDegrees = rotationDegrees;
    }

    public float getLength() {
        return bodyLength;
    }

    public float getRotation() {
        return rotationDegrees;
    }
}
