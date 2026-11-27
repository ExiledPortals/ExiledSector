package exiledsector.ui.slipstream;

@FunctionalInterface
public interface SlipstreamShade {

    SlipstreamShade NONE = (x, y) -> 1f;

    float visibilityAt(float x, float y);

    default boolean hides(float x, float y) {
        return visibilityAt(x, y) <= 0f;
    }
}
