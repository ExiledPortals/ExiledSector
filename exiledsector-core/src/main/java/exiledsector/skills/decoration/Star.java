package exiledsector.skills.decoration;

import exiledsector.skills.layout.TreeTags;

public class Star extends Decoration {

    private final float radius;
    private final String starType;
    private final String color;
    private final Overlay overlay;
    private final boolean aurora;

    public record Overlay(String path, float size, float alpha, String color) {
    }

    public Star(String id, float x, float y, float radius, String starType, String color, TreeTags tags) {
        this(id, x, y, radius, starType, color, null, tags);
    }

    public Star(String id, float x, float y, float radius, String starType, String color, Overlay overlay, TreeTags tags) {
        this(id, x, y, radius, starType, color, overlay, true, tags);
    }

    public Star(String id, float x, float y, float radius, String starType, String color, Overlay overlay, boolean aurora, TreeTags tags) {
        super(id, x, y, tags);
        this.radius = radius;
        this.starType = starType;
        this.color = color;
        this.overlay = overlay;
        this.aurora = aurora;
    }

    @Override
    public DecorationKind kind() {
        return DecorationKind.STAR;
    }

    public Overlay getOverlay() {
        return overlay;
    }

    public boolean hasAurora() {
        return aurora;
    }

    public float getRadius() {
        return radius;
    }

    public String getStarType() {
        return starType;
    }

    public String getColor() {
        return color;
    }
}
