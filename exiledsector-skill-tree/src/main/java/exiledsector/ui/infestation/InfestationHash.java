package exiledsector.ui.infestation;

public final class InfestationHash {

    private InfestationHash() {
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
