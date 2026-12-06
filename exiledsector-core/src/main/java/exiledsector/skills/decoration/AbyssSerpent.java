package exiledsector.skills.decoration;

import exiledsector.skills.layout.TreeTags;

public class AbyssSerpent extends Decoration {

    private final Orbit orbit;
    private final Wobble wobble;

    public record Wobble(float share, int waves, float phaseDegrees) {
    }

    public AbyssSerpent(String id, float x, float y, Orbit orbit, Wobble wobble, TreeTags tags) {
        super(id, x, y, tags);
        this.orbit = orbit;
        this.wobble = wobble;
    }

    public Orbit getOrbit() {
        return orbit;
    }

    public Wobble getWobble() {
        return wobble;
    }
}
