package exiledsector.ui.infestation;

public final class InfestationHash {

    public static final float TWO_PI = (float) (Math.PI * 2);

    private InfestationHash() {
    }

    public static float between(float low, float high, float share) {
        return low + (high - low) * share;
    }

    public static float fraction(float value) {
        return value - (float) Math.floor(value);
    }

    public static float direction(float share) {
        return share < 0.5f ? -1f : 1f;
    }

    public static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    public static int scaledCount(float amount, int fewest, int most) {
        return Math.max(fewest, Math.min(most, Math.round(amount)));
    }
}
