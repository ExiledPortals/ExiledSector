package exiledsector.items.drop;

public record ItemQuantity(float increasedPercent, float share) {

    public static final float PERCENT = 100f;

    public ItemQuantity {
        share = Math.max(0f, share);
    }

    public float mult() {
        return share * Math.max(0f, 1f + increasedPercent / PERCENT);
    }
}
